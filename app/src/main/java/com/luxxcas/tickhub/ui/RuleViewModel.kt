package com.luxxcas.tickhub.ui
/**
 * Rule CRUD and ordering state; bridges rule UI to the scheduling engine.
 */
import com.luxxcas.tickhub.di.AppGraph

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.scheduler.DispatchWorker
import com.luxxcas.tickhub.util.AppLogger
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Rule CRUD, alarm registration, catch-up and rule-based manual trigger. */
class RuleViewModel(app: Application) : AndroidViewModel(app) {

    private val c = AppGraph.get(app)

    // 按 ruleId 去重：手动触发的 unique work 名含 plannedAt，双击会生成两个不同
    // 名字的 WorkRequest，WorkManager 的 KEEP 策略挡不住，用 CAS + 冷却窗口兜住。
    private val triggerBusy = ConcurrentHashMap<String, AtomicBoolean>()

    val rules get() = c.rules
    val snapshot get() = c.snapshot
    val runningExecutions get() = c.runningExecutions
    val showExecutionStatusFlow: StateFlow<Boolean> get() = c.showExecutionStatusFlow
    val orders get() = c.orders

    fun saveRule(rule: Rule) {
        AppLogger.i("Rule", "save id=${rule.id.take(8)} type=${rule.type} status=${rule.status}")
        viewModelScope.launch {
            val (next, effective) = c.repository.computeNextFire(rule, LocalDateTime.now())
            val base = next?.let { RuleEngine.toEpochMillis(it) }
            val createdAt = if (rule.createdAt == 0L) System.currentTimeMillis() else rule.createdAt
            // 从最新提交态 patch：只写新算出的调度字段。并发 Worker 挂上的
            // pending retry 仅在 workflow 集合未变时继承；集合变更时编辑器已
            // 显式清空 retry，绝不能用旧快照复活失效的 retryFailedWfIds。
            val committed = c.repository.updateRuleFields(rule.id) { cur ->
                val sameWorkflows = cur.resolvedWorkflowIds().toSet() == rule.resolvedWorkflowIds().toSet()
                // 编辑页打开期间若用户在列表禁用了规则，保存不能把它复活成 ENABLED；
                // lastFiredAt 也保留最新提交值，避免回退 Worker 刚写入的触发时间。
                val status = if (cur.status == RuleStatus.DISABLED && rule.status == RuleStatus.ENABLED)
                    RuleStatus.DISABLED else rule.status
                rule.copy(
                    status = status,
                    nextFireAt = base,
                    effectiveFireAt = effective,
                    createdAt = createdAt,
                    lastFiredAt = cur.lastFiredAt,
                    retryAt = if (sameWorkflows) cur.retryAt else rule.retryAt,
                    retryPlannedAt = if (sameWorkflows) cur.retryPlannedAt else rule.retryPlannedAt,
                    retryFailedWfIds = if (sameWorkflows) cur.retryFailedWfIds else rule.retryFailedWfIds
                )
            }
            val stored = if (committed != null) committed else {
                // 新规则尚未入库：整条写入，此时它的 retry 三元组本来就是空的。
                val finalRule = rule.copy(
                    nextFireAt = base, effectiveFireAt = effective, createdAt = createdAt
                )
                c.repository.saveRule(finalRule)
                finalRule
            }
            c.alarmScheduler.cancel(rule.id)
            if (stored.status == RuleStatus.ENABLED) {
                val now = System.currentTimeMillis()
                // 从最新提交态判断：未来 retry 已占用同一 PendingIntent，
                // 此时不能注册普通槽闹钟，否则会把 pending retry 覆盖掉。
                val retryAt = stored.retryAt
                val retryPlannedAt = stored.retryPlannedAt
                if (retryAt != null && retryPlannedAt != null && retryAt > now) {
                    c.alarmScheduler.scheduleRetry(stored.id, retryAt, retryPlannedAt)
                } else if (base != null && effective != null) {
                    c.alarmScheduler.scheduleWithSlot(stored, triggerAt = effective, plannedAt = base)
                }
            }
        }
    }

    fun deleteRule(id: String) {
        AppLogger.i("Rule", "delete id=${id.take(8)}")
        viewModelScope.launch {
            c.alarmScheduler.cancel(id)
            c.repository.deleteRule(id)
        }
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        AppLogger.i("Rule", "enabled=$enabled id=${id.take(8)}")
        viewModelScope.launch {
            c.repository.setRuleEnabled(id, enabled)
            var rule = c.repository.getRuleOnce(id) ?: return@launch
            if (!enabled) {
                c.alarmScheduler.cancel(id)
                return@launch
            }
            // If the stored slot is in the past (rule was disabled across its
            // fire time), recompute from now instead of registering a dead alarm.
            val stored = rule.effectiveFireAt ?: rule.nextFireAt ?: 0L
            if (stored <= System.currentTimeMillis()) {
                val (next, effective) = c.repository.computeNextFire(rule, LocalDateTime.now())
                if (next == null || effective == null) {
                    AppLogger.w("App", "rule=$id re-enable: no future slot, mark COMPLETED")
                    c.repository.updateRuleFields(id) { cur ->
                        cur.copy(status = RuleStatus.COMPLETED, nextFireAt = null, effectiveFireAt = null)
                    }
                    return@launch
                }
                // Field-level patch (M3): don't overwrite a concurrent retry state.
                rule = c.repository.updateRuleFields(id) { cur ->
                    if (cur.status != RuleStatus.ENABLED) return@updateRuleFields cur
                    cur.copy(nextFireAt = RuleEngine.toEpochMillis(next), effectiveFireAt = effective)
                } ?: return@launch
                if (rule.status != RuleStatus.ENABLED) return@launch
            }
            // A future persisted retry owns the same PendingIntent identity —
            // never overwrite it with the normal slot alarm (same guard as saveRule).
            val retryAt = rule.retryAt
            val retryPlannedAt = rule.retryPlannedAt
            if (retryAt != null && retryPlannedAt != null && retryAt > System.currentTimeMillis()) {
                c.alarmScheduler.scheduleRetry(rule.id, retryAt, retryPlannedAt)
                return@launch
            }
            val base = rule.nextFireAt ?: return@launch
            c.alarmScheduler.scheduleWithSlot(rule, triggerAt = rule.effectiveFireAt ?: base, plannedAt = base)
        }
    }

    /** Manually trigger a rule now: log + track, but do NOT advance/reschedule the
     *  user's planned slot (a manual test or extra check-in must not consume it). */
    fun triggerNow(rule: Rule) {
        AppLogger.i("Rule", "manual trigger id=${rule.id.take(8)}")
        val busy = triggerBusy.computeIfAbsent(rule.id) { AtomicBoolean(false) }
        if (!busy.compareAndSet(false, true)) return // 同一 rule 的重复点击直接丢弃
        DispatchWorker.enqueue(getApplication(), rule.id, System.currentTimeMillis(), isMakeup = false, advance = false)
        viewModelScope.launch {
            delay(800L) // 冷却窗口：窗口结束前同一 rule 不再接受触发
            busy.set(false)
        }
    }

    fun saveOrder(kind: String, ids: List<String>) {
        c.settings.saveOrder(kind, ids)
    }

    fun <T> applyOrder(list: List<T>, order: List<String>, idOf: (T) -> String): List<T> =
        c.repository.applyOrder(list, order, idOf)
}
