package com.attendx.nova.widget

import android.content.Context
import com.attendx.nova.data.AttendXDefaults
import com.attendx.nova.data.LocalSecurityManager
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Lightweight, PII-free data provider for AttendX Nova home-screen widgets.
 * - Reads ONLY roster count (never instantiates or caches student names, phones, or emails).
 * - Reads timetable, holidays, attendance sessions, and non-sensitive appearance preferences
 *   directly from `attendx_nova_v2` so widgets work even when the app process is cold.
 * - Caches the last snapshot in memory for the current minute to avoid redundant JSON parsing
 *   across multiple widgets updating together.
 */
object WidgetDataProvider {

    private const val APP_PREFS_NAME = "attendx_nova_v2"
    private const val CACHE_PREFS_NAME = "attendx_widget_cache"
    private const val KEY_CACHE_SUMMARY = "summary_json"
    private const val KEY_PIN_SALT = "pin_salt_enc"
    private const val KEY_PIN_HASH = "pin_hash_enc"

    @Volatile
    private var memoryCache: Pair<String, WidgetDataSnapshot>? = null

    fun invalidateCache(context: Context? = null) {
        memoryCache = null
        context?.applicationContext
            ?.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_CACHE_SUMMARY)
            ?.apply()
    }

    fun loadSnapshot(
        context: Context,
        forceRefresh: Boolean = false,
        date: LocalDate = LocalDate.now(),
        time: LocalTime = LocalTime.now()
    ): WidgetDataSnapshot {
        val appContext = context.applicationContext
        val cacheKey = "${date}_${time.hour}_${time.minute}"
        if (!forceRefresh) {
            val cached = memoryCache
            if (cached != null && cached.first == cacheKey) {
                return cached.second
            }
        }

        val prefs = appContext.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
        val securityPrefs = appContext.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        val widgetPrefs = WidgetPreferencesStore(appContext)

        val rosterCount = readJsonArrayLength(prefs.getString("students", null))
        val preferences = readPreferences(prefs.getString("preferences", null))
        val periods = readPeriods(prefs.getString("periods", null))
        val holidays = readHolidays(prefs.getString("holidays", null))
        val sessions = readSessions(prefs.getString("sessions", null))

        val isPinConfigured = !securityPrefs.getString(KEY_PIN_SALT, null).isNullOrBlank() &&
            !securityPrefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        val isSessionUnlocked = widgetPrefs.isSessionUnlocked()

        val nowMs = System.currentTimeMillis()
        val snapshot = WidgetSnapshotBuilder.build(
            rosterCount = rosterCount,
            periods = periods,
            holidays = holidays,
            sessions = sessions,
            preferences = preferences,
            isPinConfigured = isPinConfigured,
            isSessionUnlocked = isSessionUnlocked,
            date = date,
            time = time,
            zoneId = ZoneId.systemDefault(),
            updatedAtEpochMs = nowMs
        )

        memoryCache = cacheKey to snapshot
        persistLightweightCache(appContext, snapshot)
        widgetPrefs.setLastRefreshEpochMs(nowMs)
        return snapshot
    }

    private fun persistLightweightCache(context: Context, snapshot: WidgetDataSnapshot) {
        runCatching {
            val summary = JSONObject()
                .put("dateIso", snapshot.dateIso)
                .put("updatedAtEpochMs", snapshot.updatedAtEpochMs)
                .put("liveTotalMarked", snapshot.liveTotalMarked)
                .put("scheduleStatus", snapshot.scheduleStatus.name)
                .put("currentStreak", snapshot.currentStreak)
                .put("weeklyTotalMarked", snapshot.weeklyTotalMarked)
                .put("monthlyTotalMarked", snapshot.monthlyTotalMarked)
                .toString()
            context.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHE_SUMMARY, summary)
                .apply()
        }
    }

    private fun readJsonArrayLength(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        return runCatching { JSONArray(raw).length() }.getOrDefault(0)
    }

    private fun readPreferences(raw: String?): AppPreferences {
        if (raw.isNullOrBlank()) return AppPreferences()
        return runCatching {
            val o = JSONObject(raw)
            AppPreferences(
                themeModeName = o.optString("themeModeName", "DARK"),
                accentName = o.optString("accentName", "PURPLE"),
                lowAttendanceThreshold = o.optInt("lowAttendanceThreshold", 75)
            )
        }.getOrDefault(AppPreferences())
    }

    private fun readPeriods(raw: String?): List<Period> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        Period(
                            id = o.optString("id"),
                            dayOfWeek = o.optInt("dayOfWeek", 1),
                            label = o.optString("label"),
                            subject = o.optString("subject"),
                            code = o.optString("code"),
                            facultyName = o.optString("facultyName"),
                            facultyId = o.optString("facultyId"),
                            room = o.optString("room"),
                            colorHex = PeriodPalette.normalizeHex(o.optString("colorHex", "")),
                            startMinutes = o.optInt("startMinutes", 540),
                            endMinutes = o.optInt("endMinutes", 590),
                            isBreak = o.optBoolean("isBreak", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readHolidays(raw: String?): List<Holiday> {
        if (raw.isNullOrBlank()) return AttendXDefaults.referenceHolidays2026()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val typeName = o.optString("type", HolidayType.CAMPUS.name)
                    val type = HolidayType.entries.firstOrNull { it.name == typeName } ?: HolidayType.CAMPUS
                    add(
                        Holiday(
                            id = o.optString("id"),
                            dateIso = o.optString("dateIso"),
                            name = o.optString("name"),
                            type = type,
                            description = o.optString("description"),
                            isCustom = o.optBoolean("isCustom", false)
                        )
                    )
                }
            }
        }.getOrDefault(AttendXDefaults.referenceHolidays2026())
    }

    private fun readSessions(raw: String?): List<AttendanceSession> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val entriesObj = o.optJSONObject("entries") ?: JSONObject()
                    val map = mutableMapOf<String, AttendanceStatus>()
                    entriesObj.keys().forEach { key ->
                        map[key] = AttendanceStatus.fromLegacy(entriesObj.optString(key))
                    }
                    add(
                        AttendanceSession(
                            dateIso = o.optString("dateIso"),
                            periodId = o.optString("periodId", "daily"),
                            entries = map,
                            isLocked = o.optBoolean("isLocked", false),
                            savedAt = o.optLong("savedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
