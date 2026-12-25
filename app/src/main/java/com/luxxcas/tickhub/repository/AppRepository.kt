package com.luxxcas.tickhub.repository

import android.content.Context
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.TriggerLog
import com.luxxcas.tickhub.network.ApiResult
import com.luxxcas.tickhub.network.GitHubApi
import java.time.LocalDateTime

/** Cold-start preference snapshot read in a single DataStore transaction. */
data class InitialPrefs(
    val orders: Map<String, List<String>> = emptyMap(),
    val showExecution: Boolean = true,
    val runTracking: Boolean = true,
    val haptics: Boolean = true,
    val holiday: Boolean = false,
    val themeMode: Int = 2,
    val debugLog: Boolean = false
)

/**
 * Backward-compatible facade over the focused stores. All persistence flows
 * through one [TickHubDataStore] so cross-entity transactions stay atomic.
 * New code can depend on the individual stores directly.
 */
class AppRepository(context: Context, api: GitHubApi) {
    private val store = TickHubDataStore(context)
    private val settingsStore = SettingsStore(store)
    private val scanStore = ScanRepository(store, settingsStore, api)
    private val ruleStore = RuleRepository(context, store)
    private val logStore = LogRepository(store)

    init {
        HolidayCalendar.init(context)
    }

    companion object {
        /** Fixed 3-minute network wait cap. */
        const val NETWORK_WAIT_MINUTES = 3
    }

    // ---- observable flows ----
    val prefsReady get() = settingsStore.prefsReady
    val snapshot get() = scanStore.snapshot
    val rules get() = ruleStore.rules
    val logs get() = logStore.logs
    val runningExecutions get() = logStore.runningExecutions
    val loggedInUser get() = settingsStore.loggedInUser
    val avatarUrl get() = settingsStore.avatarUrl
    val showExecutionStatus get() = settingsStore.showExecutionStatus
    val themeMode get() = settingsStore.themeMode
    val runTrackingEnabled get() = settingsStore.runTrackingEnabled
    val debugLogEnabled get() = settingsStore.debugLogEnabled
    val hapticsEnabled get() = settingsStore.hapticsEnabled
    val holidayEnabled get() = settingsStore.holidayEnabled
    val orders get() = settingsStore.orders

    // ---- consistent reads ----
    suspend fun readDispatchSnapshot() = ruleStore.readDispatchSnapshot()
    suspend fun getSnapshotOnce() = scanStore.getSnapshotOnce()
    suspend fun getRulesOnce() = ruleStore.getRulesOnce()
    suspend fun getLogsOnce() = logStore.getLogsOnce()
    suspend fun getRuleOnce(id: String) = ruleStore.getRuleOnce(id)
    suspend fun loggedInUserOnce() = settingsStore.loggedInUserOnce()
    suspend fun isRunTrackingEnabledOnce() = settingsStore.isRunTrackingEnabledOnce()
    suspend fun holidayEnabledOnce() = settingsStore.holidayEnabledOnce()
    suspend fun holidayAnnualFetchYearOnce() = settingsStore.holidayAnnualFetchYearOnce()
    suspend fun holidayJanFallbackDoneOnce() = settingsStore.holidayJanFallbackDoneOnce()
    suspend fun getSavedTimezone() = settingsStore.getSavedTimezone()

    // ---- rules ----
    suspend fun computeNextFire(rule: Rule, from: LocalDateTime) = ruleStore.computeNextFire(rule, from)
    suspend fun isHolidaySlotValid(rule: Rule, atEpoch: Long) = ruleStore.isHolidaySlotValid(rule, atEpoch)
    suspend fun updateRuleFields(id: String, patch: (Rule) -> Rule) = ruleStore.updateRuleFields(id, patch)
    suspend fun saveRule(rule: Rule) = ruleStore.saveRule(rule)
    suspend fun deleteRule(id: String) = ruleStore.deleteRule(id)
    suspend fun setRuleEnabled(id: String, enabled: Boolean) = ruleStore.setRuleEnabled(id, enabled)

    // ---- logs & execution state ----
    suspend fun commitDispatchOutcome(
        log: TriggerLog, tracking: Boolean, ruleId: String, transition: DispatchTransition
    ) = logStore.commitDispatchOutcome(log, tracking, ruleId, transition)
    suspend fun addLog(log: TriggerLog, tracking: Boolean = false) = logStore.addLog(log, tracking)
    suspend fun updateLogTracking(logId: String, runIds: Map<String, Long>) = logStore.updateLogTracking(logId, runIds)
    suspend fun updateLogElapsed(logId: String, durationMs: Long) = logStore.updateLogElapsed(logId, durationMs)
    suspend fun finalizeUnconfirmed(logId: String, durationMs: Long) = logStore.finalizeUnconfirmed(logId, durationMs)
    suspend fun finalizeLog(logId: String, durationMs: Long, success: Boolean, cancelled: Boolean = false) =
        logStore.finalizeLog(logId, durationMs, success, cancelled)
    suspend fun deleteLog(id: String) = logStore.deleteLog(id)
    suspend fun markRunning(ruleId: String, startAt: Long) = logStore.markRunning(ruleId, startAt)
    suspend fun markDone(ruleId: String) = logStore.markDone(ruleId)

    // ---- preferences ----
    suspend fun setThemeMode(mode: Int) = settingsStore.setThemeMode(mode)
    suspend fun setShowExecutionStatus(enabled: Boolean) = settingsStore.setShowExecutionStatus(enabled)
    suspend fun setRunTrackingEnabled(enabled: Boolean) = settingsStore.setRunTrackingEnabled(enabled)
    suspend fun setDebugLogEnabled(enabled: Boolean) = settingsStore.setDebugLogEnabled(enabled)
    suspend fun setHapticsEnabled(enabled: Boolean) = settingsStore.setHapticsEnabled(enabled)
    suspend fun setHolidayEnabled(enabled: Boolean) = settingsStore.setHolidayEnabled(enabled)
    suspend fun setSavedTimezone(tz: String) = settingsStore.setSavedTimezone(tz)
    suspend fun setHolidayAnnualFetchYear(year: Int) = settingsStore.setHolidayAnnualFetchYear(year)
    suspend fun markHolidayJanFallbackDone() = settingsStore.setHolidayJanFallbackDone(true)
    suspend fun setHolidayJanFallbackDone(done: Boolean) = settingsStore.setHolidayJanFallbackDone(done)
    suspend fun saveOrder(kind: String, ids: List<String>) = settingsStore.saveOrder(kind, ids)
    fun <T> applyOrder(list: List<T>, order: List<String>, idOf: (T) -> String): List<T> =
        RepositoryPure.applyOrder(list, order, idOf)
    suspend fun saveUser(login: String, avatarUrl: String? = null) = settingsStore.saveUser(login, avatarUrl)
    suspend fun clearAllUserData() = settingsStore.clearAllUserData()

    // ---- scanning & selection ----
    suspend fun setSelected(workflowId: Long, selected: Boolean) = scanStore.setSelected(workflowId, selected)
    suspend fun setManaged(repoId: Long, managed: Boolean) = scanStore.setManaged(repoId, managed)
    suspend fun refreshManaged(token: String): ApiResult<Int> = scanStore.refreshManaged(token)
    suspend fun scan(token: String): ApiResult<Int> = scanStore.scan(token)
    suspend fun removeRepo(repoId: Long) = scanStore.removeRepo(repoId)
}
