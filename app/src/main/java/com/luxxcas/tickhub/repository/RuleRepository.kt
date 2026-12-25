package com.luxxcas.tickhub.repository
import androidx.datastore.preferences.core.edit

import android.content.Context
import com.luxxcas.tickhub.data.HolidayYearData
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.RuleType
import com.luxxcas.tickhub.domain.HolidayRules
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.util.AppLogger
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime

/** Rule persistence, next-fire computation and consistent dispatch snapshot reads. */
class RuleRepository(
    private val context: Context,
    private val store: TickHubDataStore,
) {
    private val k = TickHubDataStore.Keys

    val rules = store.decodeFlow(k.RULES, emptyList(), "rules") {
        store.json.decodeFromString<List<Rule>>(it)
    }

    suspend fun getRulesOnce(): List<Rule> = rules.first()
    suspend fun getRuleOnce(id: String): Rule? = getRulesOnce().firstOrNull { it.id == id }

    /** Atomic patch of the LATEST stored rule; prevents stale-object overwrites. */
    suspend fun updateRuleFields(id: String, patch: (Rule) -> Rule): Rule? {
        var result: Rule? = null
        store.dataStore.edit { prefs ->
            val current = store.readRules(prefs).toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx >= 0) {
                val updated = patch(current[idx])
                current[idx] = updated
                result = updated
                prefs[k.RULES] = store.json.encodeToString(current)
            }
        }
        return result
    }

    suspend fun saveRule(rule: Rule) {
        store.dataStore.edit { prefs ->
            val current = store.readRules(prefs).toMutableList()
            val idx = current.indexOfFirst { it.id == rule.id }
            if (idx >= 0) current[idx] = rule else current.add(rule)
            prefs[k.RULES] = store.json.encodeToString(current)
        }
    }

    suspend fun deleteRule(id: String) {
        store.dataStore.edit { prefs ->
            prefs[k.RULES] = store.json.encodeToString(store.readRules(prefs).filterNot { it.id == id })
        }
    }

    suspend fun setRuleEnabled(id: String, enabled: Boolean) {
        store.dataStore.edit { prefs ->
            val current = store.readRules(prefs).map { rule ->
                if (rule.id == id) {
                    if (enabled) rule.copy(status = RuleStatus.ENABLED)
                    else rule.copy(
                        status = RuleStatus.DISABLED,
                        retryAt = null, retryPlannedAt = null, retryFailedWfIds = emptyList()
                    )
                } else rule
            }
            prefs[k.RULES] = store.json.encodeToString(current)
        }
    }

    /** One consistent DataStore read for rules/logs/snapshot/runTracking/runningStart. */
    suspend fun readDispatchSnapshot(): DispatchSnapshot {
        val prefs = store.data.first()
        return DispatchSnapshot(
            rules = store.readRules(prefs),
            logs = store.readLogs(prefs),
            snapshot = store.readSnapshot(prefs),
            runTracking = prefs[k.RUN_TRACKING] ?: true,
            // Use the earliest start when multiple dispatches are in flight.
            runningStart = store.runningOnce(prefs).values.minOrNull()
        )
    }

    /** Compute next fire with holiday calendar + deterministic drift (current + next year). */
    suspend fun computeNextFire(rule: Rule, from: LocalDateTime): Pair<LocalDateTime?, Long?> {
        val year = from.year
        val years = HolidayCalendar.loadYears(context, year)
        val isWorkday: (LocalDate) -> Boolean = { d ->
            HolidayRules.isLegalWorkday(years[d.year] ?: HolidayYearData(d.year, emptyList()), d)
        }
        val isHoliday: (LocalDate) -> Boolean = { d ->
            HolidayRules.isLegalHoliday(years[d.year] ?: HolidayYearData(d.year, emptyList()), d)
        }

        val workdayDataMissing = RuleEngine.workdayNeedsProbe(
            rule.type, years.getValue(year).days.isNotEmpty()
        )
        if (workdayDataMissing) {
            AppLogger.w("Repo", "workday calendar missing — keep ENABLED, probe in 30d")
            val probe = from.plusDays(30)
            val base = RuleEngine.toEpochMillis(probe)
            return probe to RuleEngine.applyDrift(rule.id, base, rule.driftMinutes)
        }

        val next = RuleEngine.computeNextFire(rule, from, isWorkday, isHoliday)
        // A holiday rule whose 400-day scan finds no match means next-year data
        // is not published yet; keep ENABLED with a 30-day probe (C4).
        if (RuleEngine.holidayRuleNeedsProbe(rule.type, next)) {
            AppLogger.w("Repo", "holiday data missing — keep ENABLED, probe in 30d")
            val probe = from.plusDays(30)
            val base = RuleEngine.toEpochMillis(probe)
            return probe to RuleEngine.applyDrift(rule.id, base, rule.driftMinutes)
        }

        val base = next?.let { RuleEngine.toEpochMillis(it) }
        val effective = base?.let { baseMs ->
            var drifted = RuleEngine.applyDrift(rule.id, baseMs, rule.driftMinutes)
            // A drift window larger than the gap to the next base slot must not
            // swallow that slot (e.g. 08:00 drifting past 08:20).
            if (drifted > baseMs) {
                val following = RuleEngine.computeNextFire(
                    rule, RuleEngine.fromEpochMillis(baseMs).plusNanos(1_000_000), isWorkday, isHoliday
                )?.let { RuleEngine.toEpochMillis(it) }
                if (following != null && drifted >= following) drifted = following - 1
            }
            drifted
        }
        return next to effective
    }

    suspend fun isHolidaySlotValid(rule: Rule, atEpoch: Long): Boolean {
        if (rule.type != RuleType.LEGAL_HOLIDAY && rule.type != RuleType.LEGAL_WORKDAY) return true
        val date = java.time.Instant.ofEpochMilli(atEpoch)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val data = HolidayCalendar.load(context, date.year)
        val ordinaryMatches = if (rule.type == RuleType.LEGAL_HOLIDAY) {
            date.dayOfWeek.value > 5
        } else {
            date.dayOfWeek.value <= 5
        }
        val matches = if (rule.type == RuleType.LEGAL_HOLIDAY) {
            HolidayRules.isLegalHoliday(data, date)
        } else {
            HolidayRules.isLegalWorkday(data, date)
        }
        return RuleEngine.holidaySlotValid(rule.type, data.days.isNotEmpty(), matches, ordinaryMatches)
    }
}
