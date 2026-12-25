package com.luxxcas.tickhub.ui
/**
 * Settings preferences and update-check state; persists user choices and applies language/theme changes.
 */

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luxxcas.tickhub.di.AppGraph
import com.luxxcas.tickhub.util.L10n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val prefsReady: StateFlow<Boolean> get() = c.prefsReady

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState
    /** 最近一次检查到的可更新版本，供设置页条目与主动查看更新日志使用。 */
    private val _latestRelease = MutableStateFlow<UpdateChecker.Release?>(null)
    val latestRelease: StateFlow<UpdateChecker.Release?> = _latestRelease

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
            if (state is UpdateState.Available) _latestRelease.value = state.release
            com.luxxcas.tickhub.util.AppLogger.i("Update", "check result=${state.javaClass.simpleName}")
            _updateState.value = state
        }
    }

    fun resetUpdateState() { _updateState.value = UpdateState.Idle }

    /** Consume the one-shot holiday result toast so tab switches never replay it. */
    fun consumeHolidayFeedback() { _holidayFeedback.value = null }

    fun setThemeMode(mode: Int) = c.settings.setThemeMode(mode)

    fun logout() = c.logout()

    // SettingsState owns the appScope launch; no extra viewModelScope wrapper.
    fun setShowExecutionStatus(enabled: Boolean) = c.settings.setShowExecutionStatus(enabled)
    fun setRunTrackingEnabled(enabled: Boolean) = c.settings.setRunTrackingEnabled(enabled)
    fun setDebugLogEnabled(enabled: Boolean) = c.settings.setDebugLogEnabled(enabled)
    fun setHapticsEnabled(enabled: Boolean) = c.settings.setHapticsEnabled(enabled)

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

    /** 进程级串行 + 60s 节流，见 [StartupMaintenance.onAppReadyThrottled]。 */
    fun onAppReady() = maintenance.onAppReadyThrottled(viewModelScope)
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val release: UpdateChecker.Release) : UpdateState
    data object UpToDate : UpdateState
    data object Failed : UpdateState
}
