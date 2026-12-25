package com.luxxcas.tickhub.repository
import androidx.datastore.preferences.core.edit

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** User preferences, card ordering, timezone and account-scoped preference cleanup. */
class SettingsStore(private val store: TickHubDataStore) {
    private val k = TickHubDataStore.Keys

    /** 首次 DataStore 读盘完成信号：Eagerly 订阅的偏好/排序流此时已持有持久化值。 */
    val prefsReady: Flow<Boolean> = store.data.map { true }.distinctUntilChanged()

    val showExecutionStatus: Flow<Boolean> = store.data.map { it[k.SHOW_EXECUTION] ?: true }
    suspend fun setShowExecutionStatus(enabled: Boolean) = store.dataStore.edit { it[k.SHOW_EXECUTION] = enabled }

    val runTrackingEnabled: Flow<Boolean> = store.data.map { it[k.RUN_TRACKING] ?: true }
    suspend fun setRunTrackingEnabled(enabled: Boolean) = store.dataStore.edit { it[k.RUN_TRACKING] = enabled }
    suspend fun isRunTrackingEnabledOnce(): Boolean =
        runCatching { store.data.first()[k.RUN_TRACKING] ?: true }.getOrDefault(true)

    val hapticsEnabled: Flow<Boolean> = store.data.map { it[k.HAPTICS] ?: true }
    suspend fun setHapticsEnabled(enabled: Boolean) = store.dataStore.edit { it[k.HAPTICS] = enabled }

    /** Theme mode: 0=light, 1=dark, 2=system. Defaults to system (2). */
    val themeMode: Flow<Int> = store.data.map { it[k.THEME_MODE] ?: 2 }
    suspend fun setThemeMode(mode: Int) = store.dataStore.edit { it[k.THEME_MODE] = mode.coerceIn(0, 2) }

    val debugLogEnabled: Flow<Boolean> = store.data.map { it[k.DEBUG_LOG] ?: false }
    suspend fun setDebugLogEnabled(enabled: Boolean) = store.dataStore.edit { it[k.DEBUG_LOG] = enabled }

    val holidayEnabled: Flow<Boolean> = store.data.map { it[k.HOLIDAY_ENABLED] ?: false }
    suspend fun holidayEnabledOnce(): Boolean =
        runCatching { store.data.first()[k.HOLIDAY_ENABLED] ?: false }.getOrDefault(false)
    suspend fun setHolidayEnabled(enabled: Boolean) = store.dataStore.edit { it[k.HOLIDAY_ENABLED] = enabled }

    suspend fun getSavedTimezone(): String? = store.data.first()[k.TIMEZONE]
    suspend fun setSavedTimezone(tz: String) = store.dataStore.edit { it[k.TIMEZONE] = tz }

    suspend fun holidayAnnualFetchYearOnce(): Int = store.data.first()[k.HOLIDAY_ANNUAL_FETCH_YEAR] ?: 0
    suspend fun setHolidayAnnualFetchYear(year: Int) =
        store.dataStore.edit { it[k.HOLIDAY_ANNUAL_FETCH_YEAR] = year }

    suspend fun holidayJanFallbackDoneOnce(): Boolean =
        store.data.first()[k.HOLIDAY_JAN_FALLBACK_YEAR] == LocalDate.now().year
    suspend fun setHolidayJanFallbackDone(done: Boolean) = store.dataStore.edit { p ->
        if (done) p[k.HOLIDAY_JAN_FALLBACK_YEAR] = LocalDate.now().year
        else p.remove(k.HOLIDAY_JAN_FALLBACK_YEAR)
    }

    /**
     * 单文件 DataStore 中任意键写入都会发射新 Preferences；先按三份排序 JSON
     * 的原始字符串去重，避免执行中每 3 轮写实时耗时都触发无谓解码。
     */
    val orders: Flow<Map<String, List<String>>> = store.data
        .map { p -> ORDER_KINDS.map { p[k.order(it)] } }
        .distinctUntilChanged()
        .map { raws ->
            ORDER_KINDS.zip(raws).associate { (kind, raw) ->
                kind to (raw?.let { r ->
                    runCatching { store.json.decodeFromString<List<String>>(r) }.getOrNull()
                } ?: emptyList())
            }
        }

    suspend fun saveOrder(kind: String, ids: List<String>) =
        store.dataStore.edit { it[k.order(kind)] = store.json.encodeToString(ids) }

    val loggedInUser: Flow<String?> = store.data.map { it[k.TOKEN_USER] }
    suspend fun loggedInUserOnce(): String? = loggedInUser.first()
    val avatarUrl: Flow<String?> = store.data.map { it[k.AVATAR_URL] }

    suspend fun saveUser(login: String, avatarUrl: String? = null) = store.dataStore.edit { p ->
        p[k.TOKEN_USER] = login
        if (avatarUrl != null) p[k.AVATAR_URL] = avatarUrl
    }

    /** Remove every account-scoped datum on logout; preferences are kept. */
    suspend fun clearAllUserData() = store.dataStore.edit { p ->
        listOf(
            k.TOKEN_USER, k.AVATAR_URL, k.SNAPSHOT, k.RULES, k.LOGS,
            k.SNAPSHOT_BACKUP, k.RULES_BACKUP, k.LOGS_BACKUP, k.LAST_SCAN_AT, k.RUNNING
        ).forEach { p.remove(it) }
        ORDER_KINDS.forEach { p.remove(k.order(it)) }
    }

    private companion object {
        val ORDER_KINDS = listOf("repos", "rules", "logs")
    }
}
