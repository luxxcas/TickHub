package com.luxxcas.tickhub.ui
/**
 * Startup/maintenance entry point: reconciles alarms, repairs stranded schedules and refreshes annual holiday data.
 */

import android.app.Application
import android.os.SystemClock
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.RuleType
import com.luxxcas.tickhub.di.AppGraph
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.repository.HolidayCalendar
import com.luxxcas.tickhub.util.AppLogger
import com.luxxcas.tickhub.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 启动与设置里的业务编排（原 SettingsViewModel 的内部实现）。
 *
 * ViewModel 只负责 UI 状态与薄转发；规则/闹钟/通知/假期的编排集中在这里，
 * 便于冷启动、开机广播等入口复用，也避免多个入口各自拼一份同样的逻辑。
 */
class StartupMaintenance(app: Application) {
    private val c = AppGraph.get(app)
    private val appContext = app

    /** 单次串行启动维护：时区重算 -> 闹钟注册 -> 补跑。 */
    suspend fun onAppReady() {
        // 时区变更时 checkTimezoneAndResync 内部已用旧槽跑过 catchUp；
        // 但逾期 retry 不能被时区重算覆盖，这里再跑一次幂等补跑兜底
        // （catchUpInProgress + 同槽日志去重，正常情况下不会重复 dispatch）。
        // 最后再用最新已提交规则恢复闹钟，与 BootReceiver 的顺序一致。
        checkTimezoneAndResync()
        c.dispatchEngine.catchUpMissed()
        syncAlarms()
        AppLogger.i("App", "startup maintenance done")
    }

    /** China-only 法定假日开关：开则拉数据，关则停用全部 LEGAL_* 规则并撤闹钟。 */
    suspend fun setHolidayEnabled(enabled: Boolean): List<Int> {
        c.settings.setHolidayEnabled(enabled)
        if (enabled) {
            // 打开开关只拉数据，不自动恢复规则：是否启用由用户手动决定。
            return refreshHolidays()
        } else {
            // 关闭后 LEGAL_* 规则仍会按缓存假日数据执行，必须一并停用并撤闹钟。
            val legalRules = c.repository.getRulesOnce().filter {
                it.status == RuleStatus.ENABLED &&
                    (it.type == RuleType.LEGAL_HOLIDAY || it.type == RuleType.LEGAL_WORKDAY)
            }
            for (rule in legalRules) {
                // 原子补丁：只改当前仍 ENABLED 的 LEGAL_* 规则，不覆盖并发改动。
                val updated = c.repository.updateRuleFields(rule.id) { cur ->
                    if (cur.status == RuleStatus.ENABLED &&
                        (cur.type == RuleType.LEGAL_HOLIDAY || cur.type == RuleType.LEGAL_WORKDAY)
                    ) cur.copy(
                        status = RuleStatus.DISABLED,
                        retryAt = null,
                        retryPlannedAt = null,
                        retryFailedWfIds = emptyList()
                    ) else cur
                }
                if (updated != null) c.alarmScheduler.cancel(rule.id)
            }
        }
        return emptyList()
    }

    /**
     * After holiday data arrives, recompute LEGAL_HOLIDAY/LEGAL_WORKDAY rules
     * that may still be parked on a 30-day probe slot. Field-level patch keeps
     * any concurrent retry state intact. No-op for other rule types.
     */
    suspend fun resyncHolidayRules() {
        val now = LocalDateTime.now()
        val holidayRules = c.repository.getRulesOnce().filter {
            // 逾期 retry 交给 catchUpMissed 补跑；此处只重算完全没有 retry 的规则。
            RuleEngine.shouldResyncHolidayRule(
                it.type, it.status == RuleStatus.ENABLED, it.retryAt
            )
        }
        if (holidayRules.isEmpty()) return
        AppLogger.i("Holiday", "resync ${holidayRules.size} holiday rule(s) after data refresh")
        for (rule in holidayRules) {
            val (next, effective) = c.repository.computeNextFire(rule, now)
            if (next == null || effective == null) {
                c.alarmScheduler.cancel(rule.id)
                continue
            }
            val computedBase = RuleEngine.toEpochMillis(next)
            val updated = c.repository.updateRuleFields(rule.id) { cur ->
                // 读快照到写回之间可能有 Worker 挂上新的 retry 或推进了槽：
                // 此时保留最新调度态，绝不能用普通槽闹钟覆盖 pending retry。
                if (!RuleEngine.canApplyRecomputedSlot(cur, rule.nextFireAt, computedBase)) {
                    return@updateRuleFields cur
                }
                cur.copy(nextFireAt = computedBase, effectiveFireAt = effective)
            } ?: continue
            if (updated.status == RuleStatus.ENABLED && updated.nextFireAt == computedBase) {
                c.alarmScheduler.scheduleWithSlot(updated, effective, updated.nextFireAt)
            }
        }
    }

    /** Force-refresh holiday data from GitHub (settings toggle = explicit update). */
    suspend fun refreshHolidays(): List<Int> {
        val result = HolidayCalendar.refresh(appContext, force = true)
        AppLogger.i("Holiday", "manual refresh result=${result.ok} years=${result.years}")
        // Only mark the year as fetched when NEXT year's data actually arrived;
        // otherwise the Dec-17 auto pull would be suppressed forever.
        val nextYear = LocalDate.now().year + 1
        if (result.years.contains(nextYear)) c.settings.setHolidayAnnualFetchYear(LocalDate.now().year)
        // Any year arriving is useful; resync rules parked on a probe slot.
        if (result.years.isNotEmpty()) resyncHolidayRules()
        // force=true always hits the network: outcome is fetched (0) or failed (2).
        val outcome = if (result.years.isNotEmpty()) 0 else 2
        NotificationHelper.notifyHolidayRefresh(appContext, outcome, manual = true, years = result.years)
        return result.years
    }

    /** Auto-pull next-year holiday data on/after Dec-17 only; posts a result notification. */
    suspend fun maybeAnnualHolidayRefresh() {
        if (!c.repository.holidayEnabledOnce()) return
        val today = LocalDate.now()
        val nextYear = today.year + 1
        val nextData = HolidayCalendar.load(appContext, nextYear)
        val alreadyFetched = c.repository.holidayAnnualFetchYearOnce() >= today.year
        val inWindow = today.monthValue == 12 && today.dayOfMonth >= 17
        // Primary window: Dec-17 onward. Keep the bounded Jan catch-up fallback
        // (if we never got next-year data) — users may not open the app in late
        // December. Outside these windows, no auto pull; the settings toggle
        // still works manually and posts its own notification.
        val janFallback = today.monthValue == 1 && !alreadyFetched && nextData.days.isEmpty() &&
            !c.repository.holidayJanFallbackDoneOnce()
        if (!inWindow && !janFallback) return
        if (alreadyFetched && nextData.days.isNotEmpty()) return
        AppLogger.i(
            "Holiday",
            "annual refresh for $nextYear (inWindow=$inWindow, dataReady=${nextData.days.isNotEmpty()}, fetched=$alreadyFetched)"
        )
        val result = HolidayCalendar.refresh(appContext)
        if (janFallback) c.settings.markHolidayJanFallbackDone() // one attempt per January
        val nextFetched = result.years.contains(nextYear)
        if (nextFetched) {
            c.settings.setHolidayAnnualFetchYear(today.year)
            resyncHolidayRules()
        }
        AppLogger.i("Holiday", "annual refresh result=${result.ok} nextFetched=$nextFetched years=${result.years}")
        NotificationHelper.notifyHolidayRefresh(
            appContext, if (nextFetched) 0 else 2, manual = false, years = result.years
        )
    }

    /** Returns true when a timezone change was detected and catch-up has
     *  already been performed for the old slots. */
    suspend fun checkTimezoneAndResync(): Boolean {
        val zone = java.time.ZoneId.systemDefault()
        // Include the current UTC offset so DST shifts within the same ZoneId
        // (e.g. America/New_York) are detected too — id alone misses them.
        val offset = zone.rules.getOffset(java.time.Instant.now()).totalSeconds
        val current = "${zone.id}|$offset"
        val saved = c.repository.getSavedTimezone()
        if (saved == null) { c.settings.setSavedTimezone(current); return false }
        if (saved == current) return false
        AppLogger.i("App", "timezone $saved -> $current, catching up old slots BEFORE recomputing")

        // C2: catch up slots missed under the OLD timezone before recomputing,
        // otherwise the old slot is silently overwritten and never made up.
        c.dispatchEngine.catchUpMissed()
        c.settings.setSavedTimezone(current)

        val now = LocalDateTime.now()
        val enabled = c.repository.getRulesOnce().filter { it.status == RuleStatus.ENABLED }
        for (rule in enabled) {
            // 任何待处理 retry（未来或逾期）都占用同一 PendingIntent 身份：
            // 重算普通槽会覆盖它；逾期 retry 交给 onAppReady 末尾的 catchUpMissed 补跑。
            if (rule.retryAt != null) continue
            val (next, effective) = c.repository.computeNextFire(rule, now)
            if (next == null || effective == null) {
                c.alarmScheduler.cancel(rule.id)
                continue
            }
            // Field-level patch (C3): don't overwrite concurrent retry state or slot.
            val computedBase = RuleEngine.toEpochMillis(next)
            val updated = c.repository.updateRuleFields(rule.id) { cur ->
                if (!RuleEngine.canApplyRecomputedSlot(cur, rule.nextFireAt, computedBase)) {
                    return@updateRuleFields cur
                }
                cur.copy(nextFireAt = computedBase, effectiveFireAt = effective)
            } ?: continue
            if (updated.status == RuleStatus.ENABLED && updated.nextFireAt == computedBase) {
                c.alarmScheduler.scheduleWithSlot(updated, triggerAt = effective, plannedAt = updated.nextFireAt)
            }
        }
        return true
    }

    suspend fun syncAlarms() {
        val rules = c.repository.getRulesOnce()
        AppLogger.i("App", "syncAlarms: ${rules.count { it.status == RuleStatus.ENABLED }} enabled rules")
        c.alarmScheduler.restoreEnabledAlarms(rules)
    }

    /**
     * 进程级串行启动维护 + 60s 节流。冷启动来自 LaunchedEffect 与 ON_RESUME
     * 两个入口，Activity 配置变更还会重建 ViewModel；节流状态放在进程级，
     * 避免重建后重复跑一次完整时区重算/闹钟恢复/补跑。
     */
    fun onAppReadyThrottled(scope: CoroutineScope) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastAppReadyAt < APP_READY_THROTTLE_MS) return
        if (!appReadyInFlight.compareAndSet(false, true)) return
        lastAppReadyAt = now
        scope.launch {
            try {
                onAppReady()
            } finally {
                appReadyInFlight.set(false)
            }
        }
    }

    companion object {
        private const val APP_READY_THROTTLE_MS = 60_000L
        private val appReadyInFlight = AtomicBoolean(false)
        @Volatile private var lastAppReadyAt = 0L
    }
}
