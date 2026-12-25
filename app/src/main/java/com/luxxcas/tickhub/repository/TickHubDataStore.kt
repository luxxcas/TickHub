package com.luxxcas.tickhub.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.luxxcas.tickhub.data.ScanSnapshot
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.TriggerLog
import com.luxxcas.tickhub.util.AppLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.tickHubDataStore: DataStore<Preferences> by preferencesDataStore(name = "tickhub_data")

/**
 * Shared DataStore + JSON codec for all TickHub repositories.
 *
 * Every repository reads/writes through this single instance so multi-entity
 * transactions (e.g. log + rule commit, snapshot + rule cleanup) stay atomic
 * inside one `dataStore.edit` block. Decoding is pure and never suspends inside
 * a catch block, avoiding Flow exception transparency crashes.
 */
class TickHubDataStore(private val context: Context) {
    val json = Json { ignoreUnknownKeys = true }
    val dataStore: DataStore<Preferences> = context.tickHubDataStore
    val data: Flow<Preferences> = dataStore.data

    object Keys {
        val SNAPSHOT = stringPreferencesKey("scan_snapshot_json")
        val RULES = stringPreferencesKey("rules_json")
        val LOGS = stringPreferencesKey("trigger_logs_json")
        val SNAPSHOT_BACKUP = stringPreferencesKey("scan_snapshot_json_corrupt_backup")
        val RULES_BACKUP = stringPreferencesKey("rules_json_corrupt_backup")
        val LOGS_BACKUP = stringPreferencesKey("trigger_logs_json_corrupt_backup")
        val TOKEN_USER = stringPreferencesKey("logged_in_user")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
        val RUNNING = stringPreferencesKey("running_executions_json")
        val SHOW_EXECUTION = booleanPreferencesKey("show_execution_status")
        val RUN_TRACKING = booleanPreferencesKey("run_tracking_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val THEME_MODE = intPreferencesKey("theme_mode")
        val DEBUG_LOG = booleanPreferencesKey("debug_log_enabled")
        val HOLIDAY_ENABLED = booleanPreferencesKey("holiday_calendar_enabled")
        val TIMEZONE = stringPreferencesKey("app_timezone_id")
        val HOLIDAY_ANNUAL_FETCH_YEAR = intPreferencesKey("holiday_annual_fetch_year")
        val HOLIDAY_JAN_FALLBACK_YEAR = intPreferencesKey("holiday_jan_fallback_year")

        fun order(kind: String) = stringPreferencesKey("order_$kind")
    }

    fun <T> decodeFlow(
        key: Preferences.Key<String>,
        fallback: T,
        label: String,
        decoder: (String) -> T
    ): Flow<T> = data.map { it[key] }
        // 单文件 DataStore 的任意键写入都会发射新 Preferences。先按原始 JSON
        // 字符串去重，避免切换主题/排序/写入实时耗时都导致三份大 JSON 全量解码。
        .distinctUntilChanged()
        .map { raw ->
            if (raw.isNullOrBlank()) {
                fallback
            } else {
                try {
                    decoder(raw)
                } catch (e: Exception) {
                    AppLogger.e("DataIntegrity", "$label JSON 损坏，已降级")
                    fallback
                }
            }
        }

    /** Preserve corrupt payloads before a key is reset so user data stays recoverable. */
    private fun preserveCorrupt(prefs: Preferences, backupKey: Preferences.Key<String>, raw: String) {
        if (prefs is MutablePreferences && prefs[backupKey].isNullOrBlank()) {
            prefs[backupKey] = raw
        }
    }

    fun readSnapshot(prefs: Preferences): ScanSnapshot {
        val raw = prefs[Keys.SNAPSHOT] ?: return ScanSnapshot()
        return try {
            json.decodeFromString(raw)
        } catch (e: Exception) {
            preserveCorrupt(prefs, Keys.SNAPSHOT_BACKUP, raw)
            AppLogger.e("DataIntegrity", "snapshot JSON 损坏，已备份并降级")
            ScanSnapshot()
        }
    }

    fun readRules(prefs: Preferences): List<Rule> {
        val raw = prefs[Keys.RULES] ?: return emptyList()
        return try {
            json.decodeFromString(raw)
        } catch (e: Exception) {
            preserveCorrupt(prefs, Keys.RULES_BACKUP, raw)
            AppLogger.e("DataIntegrity", "rules JSON 损坏，已备份并降级")
            emptyList()
        }
    }

    fun readLogs(prefs: Preferences): List<TriggerLog> {
        val raw = prefs[Keys.LOGS] ?: return emptyList()
        return try {
            json.decodeFromString(raw)
        } catch (e: Exception) {
            preserveCorrupt(prefs, Keys.LOGS_BACKUP, raw)
            AppLogger.e("DataIntegrity", "logs JSON 损坏，已备份并降级")
            emptyList()
        }
    }

    fun runningOnce(prefs: Preferences): Map<String, Long> {
        val raw = prefs[Keys.RUNNING] ?: return emptyMap()
        // Drop entries older than 30 min; disk converges on the next write.
        val staleBefore = System.currentTimeMillis() - 30 * 60_000L
        return try {
            json.decodeFromString<Map<String, Long>>(raw).filterValues { it >= staleBefore }
        } catch (e: Exception) {
            emptyMap()
        }
    }
}
