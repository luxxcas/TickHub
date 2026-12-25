package com.luxxcas.tickhub.scheduler
/**
 * Boot-time hook. Triggers startup maintenance so alarms and missed dispatches are restored after reboot.
 */

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-registers all enabled rule alarms after device boot (including direct boot
 * to lock screen) and recovers slots missed while the device was off.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val services = com.luxxcas.tickhub.di.AppServices.get(context.applicationContext as android.app.Application)
                val repository = services.repository
                val scheduler = services.alarmScheduler
                val engine = services.dispatchEngine
                val rules = repository.getRulesOnce()
                AppLogger.i("Boot", "device rebooted, re-scheduling ${rules.count { it.status == RuleStatus.ENABLED }} enabled rules")
                // 先补跑关机期间错过的槽，再恢复剩余闹钟（与 StartupMaintenance 同序），
                // 避免用旧快照挂闹钟后又补跑造成同一槽状态不一致。
                val madeUp = engine.catchUpMissed()
                AppLogger.i("Boot", "catchUp after reboot: $madeUp makeup dispatched")
                scheduler.restoreEnabledAlarms(repository.getRulesOnce())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("Boot", "re-schedule failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
