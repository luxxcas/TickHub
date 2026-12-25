package com.luxxcas.tickhub.di

import com.luxxcas.tickhub.session.AppUseCases
import com.luxxcas.tickhub.session.AuthState
import com.luxxcas.tickhub.session.SettingsState
import com.luxxcas.tickhub.session.SessionReason
import com.luxxcas.tickhub.session.LoginUiState
import com.luxxcas.tickhub.session.RepoUiState
/**
 * Manual dependency graph. Single source of truth for repositories, schedulers and view-model services; deliberately lightweight, no DI framework.
 */

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/**
 * Process-wide dependency graph (composition root). Infrastructure is created
 * once in [AppServices]; UI state and business actions live in dedicated
 * holders/use cases (AuthState, SettingsState, AppUseCases).
 *
 * 这里只暴露必要对象和跨切面业务门面，不再做纯 setter 转发。
 */
class AppGraph private constructor(val app: Application) {

    private val services = AppServices.get(app)
    val api get() = services.api
    val tokenStore get() = services.tokenStore
    val repository get() = services.repository
    val alarmScheduler get() = services.alarmScheduler
    val dispatchEngine get() = services.dispatchEngine
    val appScope get() = services.appScope

    // 必要对象：ViewModel / StartupMaintenance 直接持有，避免逐方法转发。
    val authState = AuthState(tokenStore)
    val settings = SettingsState(repository, appScope)
    // 先创建统一业务门面，再注册 401 监听，监听器才能复用 invalidateSession。
    private val useCases = AppUseCases(app, repository, tokenStore, alarmScheduler, appScope, authState)

    // Register UI-state sync on the shared engine: a 401 from ANY dispatch
    // (UI or background Worker) reflects immediately, with no reverse dependency.
    init { services.authExpiredListener = { useCases.invalidateSession(SessionReason.TOKEN_REVOKED) } }

    // Ephemeral UI state
    val login: StateFlow<LoginUiState> get() = authState.login
    val repo: StateFlow<RepoUiState> get() = authState.repo
    val refreshing: StateFlow<Boolean> get() = authState.refreshing

    // Settings state (DataStore single source of truth via stateIn)
    val themeMode: StateFlow<Int> get() = settings.themeMode
    val orders: StateFlow<Map<String, List<String>>> get() = settings.orders
    val showExecutionStatusFlow: StateFlow<Boolean> get() = settings.showExecutionStatus
    val runTrackingFlow: StateFlow<Boolean> get() = settings.runTracking
    val hapticsFlow: StateFlow<Boolean> get() = settings.hapticsEnabled
    val holidayEnabledFlow: StateFlow<Boolean> get() = settings.holidayEnabled
    val debugLogFlow: StateFlow<Boolean> get() = settings.debugLogEnabled

    // Cross-cutting business actions（不是纯 setter，保留薄门面）
    /** 统一会话失效入口：两者都停调度并清 token；USER_LOGOUT 额外清数据。 */
    fun invalidateSession(reason: SessionReason) = useCases.invalidateSession(reason)
    fun logout() = useCases.logout()
    fun setLanguage(lang: com.luxxcas.tickhub.util.L10n.Lang) = useCases.setLanguage(lang)

    // Repository-backed observable data. Eagerly subscribed on the application
    // scope so the StateFlow always holds the latest committed DataStore value.
    // WhileSubscribed(5_000) dropped the upstream after leaving a tab for >5s,
    // causing a one-frame empty state (empty hints) on re-entering 任务/记录.
    private fun <T> kotlinx.coroutines.flow.Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(appScope, SharingStarted.Eagerly, initial)

    val snapshot: StateFlow<com.luxxcas.tickhub.data.ScanSnapshot> =
        repository.snapshot.asState(com.luxxcas.tickhub.data.ScanSnapshot())
    val rules: StateFlow<List<com.luxxcas.tickhub.data.Rule>> = repository.rules.asState(emptyList())
    val logs: StateFlow<List<com.luxxcas.tickhub.data.TriggerLog>> = repository.logs.asState(emptyList())
    // 全部 UI 状态流统一为 Eagerly StateFlow：切页首帧即持有最新已提交值，
    // 不再出现 collectAsState(initial=...) 的空态闪烁帧。
    val loggedInUser: StateFlow<String?> = repository.loggedInUser.asState(null)
    val avatarUrl: StateFlow<String?> = repository.avatarUrl.asState(null)
    val runningExecutions: StateFlow<Map<String, Long>> =
        repository.runningExecutions.asState(emptyMap())

    // 所有上方 Eagerly 订阅（含 orders / snapshot / rules / logs）已注册到
    // 同一份 Preferences 之后才开始等待首次读盘完成，保证 prefsReady=true 时
    // 自定义排序与业务数据均已持有持久化值，页面首帧直接渲染最终顺序。
    private val _prefsReady = MutableStateFlow(false)
    val prefsReady: StateFlow<Boolean> = _prefsReady.asStateFlow()

    init {
        appScope.launch {
            repository.prefsReady.collect { _prefsReady.value = true }
        }
    }

    companion object {
        const val MANUAL_RULE_ID = "manual" // pseudo rule id for Repos-tab triggers

        @Volatile
        private var instance: AppGraph? = null

        fun get(app: Application): AppGraph = instance ?: synchronized(this) {
            instance ?: AppGraph(app).also { instance = it }
        }
    }
}
