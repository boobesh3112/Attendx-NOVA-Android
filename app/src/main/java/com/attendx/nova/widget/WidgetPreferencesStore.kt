package com.attendx.nova.widget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Stores global widget preferences, independent per-appWidgetId overrides,
 * and the non-sensitive `is_session_unlocked` flag used to respect PIN lock on the launcher.
 * Excluded from Android cloud backup (`attendx_widget_prefs.xml`).
 */
class WidgetPreferencesStore(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun loadGlobalSettings(): WidgetGlobalSettings {
        val raw = prefs.getString(KEY_GLOBAL_SETTINGS, null) ?: return WidgetGlobalSettings()
        return parseGlobalSettings(raw)
    }

    fun saveGlobalSettings(settings: WidgetGlobalSettings) {
        val obj = JSONObject()
            .put("themeMode", settings.themeMode.name)
            .put("hideDetailsWhenLocked", settings.hideDetailsWhenLocked)
            .put("showPercentages", settings.showPercentages)
            .put("showClassDetails", settings.showClassDetails)
            .put("showFacultyNames", settings.showFacultyNames)
            .put("showLastUpdated", settings.showLastUpdated)
        prefs.edit().putString(KEY_GLOBAL_SETTINGS, obj.toString()).commit()
    }

    fun loadInstanceConfig(appWidgetId: Int): WidgetInstanceConfig {
        val raw = prefs.getString(instanceKey(appWidgetId), null)
            ?: return WidgetInstanceConfig(appWidgetId = appWidgetId)
        return parseInstanceConfig(appWidgetId, raw)
    }

    fun saveInstanceConfig(config: WidgetInstanceConfig) {
        val obj = JSONObject()
            .put("useCustomSettings", config.useCustomSettings)
            .put("themeMode", config.themeMode.name)
            .put("hideDetailsWhenLocked", config.hideDetailsWhenLocked)
            .put("showPercentages", config.showPercentages)
            .put("showClassDetails", config.showClassDetails)
            .put("showFacultyNames", config.showFacultyNames)
            .put("showLastUpdated", config.showLastUpdated)
        prefs.edit().putString(instanceKey(config.appWidgetId), obj.toString()).commit()
    }

    fun deleteInstanceConfig(appWidgetId: Int) {
        prefs.edit().remove(instanceKey(appWidgetId)).commit()
    }

    fun resolveEffectiveSettings(appWidgetId: Int): WidgetGlobalSettings {
        val global = loadGlobalSettings()
        return loadInstanceConfig(appWidgetId).resolveEffective(global)
    }

    fun isSessionUnlocked(): Boolean = prefs.getBoolean(KEY_SESSION_UNLOCKED, false)

    fun setSessionUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_SESSION_UNLOCKED, unlocked).commit()
    }

    fun getLastRefreshEpochMs(): Long = prefs.getLong(KEY_LAST_REFRESH_MS, 0L)

    fun setLastRefreshEpochMs(epochMs: Long) {
        prefs.edit().putLong(KEY_LAST_REFRESH_MS, epochMs).apply()
    }

    companion object {
        const val PREFS_NAME = "attendx_widget_prefs"
        private const val KEY_GLOBAL_SETTINGS = "global_settings_json"
        private const val KEY_SESSION_UNLOCKED = "is_session_unlocked"
        private const val KEY_LAST_REFRESH_MS = "last_refresh_epoch_ms"
        private fun instanceKey(appWidgetId: Int) = "instance_$appWidgetId"

        fun parseGlobalSettings(raw: String): WidgetGlobalSettings = try {
            val o = JSONObject(raw)
            WidgetGlobalSettings(
                themeMode = WidgetThemeMode.fromName(o.optString("themeMode")),
                hideDetailsWhenLocked = o.optBoolean("hideDetailsWhenLocked", true),
                showPercentages = o.optBoolean("showPercentages", true),
                showClassDetails = o.optBoolean("showClassDetails", true),
                showFacultyNames = o.optBoolean("showFacultyNames", false),
                showLastUpdated = o.optBoolean("showLastUpdated", true)
            )
        } catch (_: Exception) {
            WidgetGlobalSettings()
        }

        fun parseInstanceConfig(appWidgetId: Int, raw: String): WidgetInstanceConfig = try {
            val o = JSONObject(raw)
            WidgetInstanceConfig(
                appWidgetId = appWidgetId,
                useCustomSettings = o.optBoolean("useCustomSettings", false),
                themeMode = WidgetThemeMode.fromName(o.optString("themeMode")),
                hideDetailsWhenLocked = o.optBoolean("hideDetailsWhenLocked", true),
                showPercentages = o.optBoolean("showPercentages", true),
                showClassDetails = o.optBoolean("showClassDetails", true),
                showFacultyNames = o.optBoolean("showFacultyNames", false),
                showLastUpdated = o.optBoolean("showLastUpdated", true)
            )
        } catch (_: Exception) {
            WidgetInstanceConfig(appWidgetId = appWidgetId)
        }
    }
}
