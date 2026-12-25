package com.luxxcas.tickhub.repository
import androidx.datastore.preferences.core.edit

import com.luxxcas.tickhub.data.TriggerLog
import com.luxxcas.tickhub.data.TriggerStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Trigger-log persistence, atomic dispatch outcome commits and live execution state. */
class LogRepository(private val store: TickHubDataStore) {
    private val k = TickHubDataStore.Keys

    val logs = store.decodeFlow(k.LOGS, emptyList(), "logs") {
        store.json.decodeFromString<List<TriggerLog>>(it)
    }

    suspend fun getLogsOnce(): List<TriggerLog> = logs.first()

    /**
     * Atomicity: write the outcome log and apply the rule transition in ONE
     * dataStore.edit so a process kill can never leave a SUCCESS log with an
     * un-advanced rule (or vice versa).
     */
    suspend fun commitDispatchOutcome(
        log: TriggerLog,
        tracking: Boolean,
        ruleId: String,
        transition: DispatchTransition,
    ): com.luxxcas.tickhub.data.Rule? {
        var result: com.luxxcas.tickhub.data.Rule? = null
        store.dataStore.edit { prefs ->
            val now = System.currentTimeMillis()
            val logs = store.readLogs(prefs).toMutableList()
            logs.add(0, if (tracking) log.copy(tracking = true) else log)
            prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(logs, now))

            val rules = store.readRules(prefs).toMutableList()
            val idx = rules.indexOfFirst { it.id == ruleId }
            if (idx >= 0) {
                val updated = TransitionApplier.apply(rules[idx], transition, now)
                rules[idx] = updated
                result = updated
                prefs[k.RULES] = store.json.encodeToString(rules)
            }
        }
        return result
    }

    suspend fun addLog(log: TriggerLog, tracking: Boolean = false) {
        store.dataStore.edit { prefs ->
            val current = store.readLogs(prefs).toMutableList()
            current.add(0, if (tracking) log.copy(tracking = true) else log)
            prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(current, System.currentTimeMillis()))
        }
    }

    suspend fun updateLogTracking(logId: String, runIds: Map<String, Long>) {
        store.dataStore.edit { prefs ->
            val logs = store.readLogs(prefs).toMutableList()
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) {
                logs[idx] = logs[idx].copy(runIds = runIds, tracking = runIds.isNotEmpty())
                prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(logs, System.currentTimeMillis()))
            }
        }
    }

    suspend fun updateLogElapsed(logId: String, durationMs: Long) {
        store.dataStore.edit { prefs ->
            val logs = store.readLogs(prefs).toMutableList()
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) {
                logs[idx] = logs[idx].copy(durationMs = durationMs, tracking = true)
                prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(logs, System.currentTimeMillis()))
            }
        }
    }

    /** Stop tracking without flipping a successful dispatch to FAILED. */
    suspend fun finalizeUnconfirmed(logId: String, durationMs: Long) {
        store.dataStore.edit { prefs ->
            val logs = store.readLogs(prefs).toMutableList()
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) {
                logs[idx] = logs[idx].copy(durationMs = durationMs, tracking = false)
                prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(logs, System.currentTimeMillis()))
            }
        }
    }

    suspend fun finalizeLog(logId: String, durationMs: Long, success: Boolean, cancelled: Boolean = false) {
        store.dataStore.edit { prefs ->
            val logs = store.readLogs(prefs).toMutableList()
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) {
                val old = logs[idx]
                val newStatus = when {
                    cancelled -> TriggerStatus.SKIPPED
                    success -> if (old.isMakeup) TriggerStatus.MAKEUP else TriggerStatus.SUCCESS
                    else -> TriggerStatus.FAILED
                }
                logs[idx] = old.copy(
                    status = newStatus,
                    httpCode = null,
                    errorMessage = if (success || cancelled) null else "工作流执行失败（GitHub 结论）",
                    errorKey = if (success || cancelled) null else "工作流执行失败（GitHub 结论）",
                    errorArgs = emptyList(),
                    durationMs = durationMs,
                    tracking = false
                )
                prefs[k.LOGS] = store.json.encodeToString(RepositoryPure.trimLogs(logs, System.currentTimeMillis()))
            }
        }
    }

    suspend fun deleteLog(id: String) {
        store.dataStore.edit { prefs ->
            prefs[k.LOGS] = store.json.encodeToString(store.readLogs(prefs).filterNot { it.id == id })
        }
    }

    suspend fun markRunning(ruleId: String, startAt: Long) {
        store.dataStore.edit { prefs ->
            val current = store.runningOnce(prefs).toMutableMap()
            current[ruleId] = startAt
            prefs[k.RUNNING] = store.json.encodeToString(current)
        }
    }

    suspend fun markDone(ruleId: String) {
        store.dataStore.edit { prefs ->
            val current = store.runningOnce(prefs).toMutableMap()
            current.remove(ruleId)
            // 没有在途任务时直接移除临时运行态键，不在 DataStore 里留空壳缓存。
            if (current.isEmpty()) prefs.remove(k.RUNNING)
            else prefs[k.RUNNING] = store.json.encodeToString(current)
        }
    }

    private fun buildRunningExecutions(prefs: androidx.datastore.preferences.core.Preferences): Map<String, Long> {
        val result = store.runningOnce(prefs).toMutableMap()
        store.readLogs(prefs).filter { it.tracking }.forEach { log ->
            // Manual triggers share MANUAL_RULE_ID; key them by log id so
            // concurrent manual runs don't overwrite each other's start time.
            val key = if (log.isManual) log.id else log.ruleId
            val existing = result[key]
            val start = log.firedAt ?: 0L
            if (existing == null || start < existing) result[key] = start
        }
        return result
    }

    /**
     * 没有执行中任务时完全不启动定时器（进程常驻期间 0 次额外唤醒）；
     * 有任务时每 30s 重算 30min 运行态/24h tracking 过期，直到列表清空。
     * DataStore 任何新值都会取消并重启当前内部 flow，因此不会延迟感知状态变化。
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val runningExecutions: Flow<Map<String, Long>> = store.data
        .map { buildRunningExecutions(it) }
        .distinctUntilChanged()
        .flatMapLatest { base ->
            if (base.isEmpty()) {
                flowOf(base)
            } else {
                flow {
                    emit(base)
                    while (true) {
                        delay(30_000L)
                        emit(buildRunningExecutions(store.data.first()))
                    }
                }
            }
        }
        .distinctUntilChanged()
}
