package com.luxxcas.tickhub.ui
/**
 * Settings preferences and update-check state; persists user choices and applies language/theme changes.
 */

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luxxcas.tickhub.di.AppGraph
import com.luxxcas.tickhub.scheduler.StartupMaintenance
import com.luxxcas.tickhub.util.L10n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** App settings, startup maintenance (timezone/alarms/catch-up) and holidays. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val c = AppGraph.get(app)
    // 业务编排已下沉到 StartupMaintenance；这里只保留 UI 状态与薄转发。
    private val maintenance = StartupMaintenance(app)

    val showExecutionStatusFlow: StateFlow<Boolean> get() = c.showExecutionStatusFlow
    val runTrackingFlow: StateFlow<Boolean> get() = c.runTrackingFlow
    val hapticsFlow: StateFlow<Boolean> get() = c.hapticsFlow
    val holidayEnabledFlow: StateFlow<Boolean> get() = c.holidayEnabledFlow
    val debugLogFlow: StateFlow<Boolean> get() = c.debugLogFlow
    // SettingsScreen also shows theme switch and logout (shared state via container).
    val themeMode: StateFlow<Int> get() = c.themeMode

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState

    data class HolidayFeedback(val text: String, val id: Long = System.nanoTime())
    private val _holidayFeedback = MutableStateFlow<HolidayFeedback?>(null)
    val holidayFeedback: StateFlow<HolidayFeedback?> = _holidayFeedback

    fun checkUpdate() {
        com.luxxcas.tickhub.util.AppLogger.i("Update", "check start")
        if (_updateState.value == UpdateState.Checking) return
        _updateState.value = UpdateState.Checking
        viewModelScope.launch {
            val state = withContext(Dispatchers.IO) {
                val release = runCatching { UpdateChecker.latest() }.getOrNull()
                when {
                    release == null -> UpdateState.Failed
                    UpdateChecker.isNewer(release.version, com.luxxcas.tickhub.BuildConfig.VERSION_NAME) ->
                        UpdateState.Available(release)
                    else -> UpdateState.UpToDate
                }
            }
            com.luxxcas.tickhub.util.AppLogger.i("Update", "check result=${state.javaClass.simpleName}")
            _updateState.value = state
        }
    }

    fun resetUpdateState() { _updateState.value = UpdateState.Idle }

    /** Consume the one-shot holiday result toast so tab switches never replay it. */
    fun consumeHolidayFeedback() { _holidayFeedback.value = null }

    fun setThemeMode(mode: Int) = c.settings.setThemeMode(mode)

    fun cycleTheme() = c.settings.cycleTheme()

    fun logout() = c.logout()

    fun setShowExecutionStatus(enabled: Boolean) {
        viewModelScope.launch { c.settings.setShowExecutionStatus(enabled) }
    }

    fun setRunTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch { c.settings.setRunTrackingEnabled(enabled) }
    }

    fun setDebugLogEnabled(enabled: Boolean) {
        viewModelScope.launch { c.settings.setDebugLogEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { c.settings.setHapticsEnabled(enabled) }
    }

    fun setLanguage(lang: L10n.Lang) = c.setLanguage(lang)

    /** China-only statutory calendar opt-in: immediate in-app feedback + fast bounded fetch. */
    fun setHolidayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            com.luxxcas.tickhub.util.AppLogger.i("Holiday", "toggle enabled=$enabled")
            if (!enabled) {
                maintenance.setHolidayEnabled(false)
                return@launch
            }
            _holidayFeedback.value = HolidayFeedback(L10n.tNow("正在拉取节假日数据…"))
            val years = maintenance.setHolidayEnabled(true)
            val text = if (years.isNotEmpty()) {
                val yearText = years.sorted().joinToString(L10n.tNow("、")) { "${it}${L10n.tNow("年")}" }
                L10n.tFormat("已成功获取{0}法定节假日", listOf(yearText))
            } else {
                L10n.tNow("节假日数据拉取失败，请检查网络后重试")
            }
            _holidayFeedback.value = HolidayFeedback(text)
        }
    }

    fun refreshHolidays() {
        viewModelScope.launch { maintenance.refreshHolidays() }
    }

    fun maybeAnnualHolidayRefresh() {
        viewModelScope.launch { maintenance.maybeAnnualHolidayRefresh() }
    }

    /**
     * Serialized startup maintenance with a 60s throttle: cold start fires from
     * both LaunchedEffect and ON_RESUME, and WorkManager/alarm re-arms must not
     * trigger a full catch-up storm on every quick resume.
     * CAS gate keeps a single pass in flight; elapsedRealtime is monotonic.
     */
    private val appReadyInFlight = AtomicBoolean(false)
    private var lastAppReadyAt = 0L

    fun onAppReady() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastAppReadyAt < APP_READY_THROTTLE_MS) return
        // CAS 成功才推进窗口：在途调用（空转）不能延长冷却，否则快速 resume
        // 会把下一次真正需要维护的入口也一起吞掉。
        if (!appReadyInFlight.compareAndSet(false, true)) return
        lastAppReadyAt = now
        viewModelScope.launch {
            try {
                maintenance.onAppReady()
            } finally {
                appReadyInFlight.set(false)
            }
        }
    }

    companion object {
        private const val APP_READY_THROTTLE_MS = 60_000L
    }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val release: UpdateChecker.Release) : UpdateState
    data object UpToDate : UpdateState
    data object Failed : UpdateState
}
