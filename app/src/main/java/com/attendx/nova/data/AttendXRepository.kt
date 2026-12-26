package com.attendx.nova.data

import android.content.Context
import android.content.SharedPreferences
import com.attendx.nova.model.ActivityEntry
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.BackupHistoryEntry
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.LoginHistoryEntry
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PersistedData(
    val profile: ClassProfile = ClassProfile(),
    val preferences: AppPreferences = AppPreferences(),
    val students: List<Student> = emptyList(),
    val faculty: List<Faculty> = emptyList(),
    val periods: List<Period> = emptyList(),
    val holidays: List<Holiday> = AttendXDefaults.referenceHolidays2026(),
    val sessions: List<AttendanceSession> = emptyList(),
    val activities: List<ActivityEntry> = emptyList(),
    val backupHistory: List<BackupHistoryEntry> = emptyList(),
    val loginHistory: List<LoginHistoryEntry> = emptyList()
)

class AttendXRepository(
    context: Context,
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE),
    private val legacyPrefs: SharedPreferences = context.applicationContext.getSharedPreferences("attendx_native", Context.MODE_PRIVATE),
    private val authPrefs: SharedPreferences = context.applicationContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
) {

    fun loadAll(): PersistedData {
        val migratedCount = migrateLegacyPrototypeIfNeeded()
        val profile = readProfile()
        val preferences = readPreferences()
        val students = readStudents()
        val faculty = readFaculty()
        val periods = readPeriods()
        val holidays = readHolidays()
        val sessions = readSessions()
        var activities = readActivities()
        val backupHistory = readBackupHistory()
        val loginHistory = readLoginHistory()
        if (migratedCount > 0) {
            activities = listOf(
                ActivityEntry(
                    title = "Migrated prototype records",
                    subtitle = "Imported $migratedCount record(s) from attendx_native"
                )
            ) + activities
            saveActivities(activities)
        }
        return PersistedData(
            profile = profile,
            preferences = preferences,
            students = students,
            faculty = faculty,
            periods = periods,
            holidays = holidays,
            sessions = sessions,
            activities = activities,
            backupHistory = backupHistory,
            loginHistory = loginHistory
        )
    }

    /**
     * Idempotent, atomic, non-destructive migration from the original AttendX Nova prototype store.
     * - Leaves `attendx_native` completely untouched.
     * - Refuses to overwrite existing `students`/`sessions` if current JSON is corrupt/unparseable.
     * - Commits migrated records AND `legacy_migrated_v1 = true` in a single atomic commit();
     *   if commit() returns false, migration marker is NOT set so next launch can safely retry.
     */
    private fun migrateLegacyPrototypeIfNeeded(): Int {
        if (prefs.getBoolean("legacy_migrated_v1", false)) return 0

        val existingStudentsRaw = prefs.getString("students", null)
        val existingSessionsRaw = prefs.getString("sessions", null)
        if (!isJsonArrayReadableOrAbsent(existingStudentsRaw) || !isJsonArrayReadableOrAbsent(existingSessionsRaw)) {
            return 0
        }

        val legacyStudentsRaw = legacyPrefs.getString("students", null)
        val legacyAttendance = legacyPrefs.all
            .filter { (k, v) -> k.startsWith("attendance:") && v is String }
            .map { (k, v) -> k.removePrefix("attendance:") to (v as String) }
            .toMap()

        val result = BackupCodec.mergeLegacyPrototypeData(
            existingStudents = readStudents(),
            existingSessions = readSessions(),
            legacyStudentsRaw = legacyStudentsRaw,
            legacyAttendanceByDate = legacyAttendance
        )

        val editor = prefs.edit()
        if (result.migratedStudents > 0) {
            editor.putString("students", serializeStudents(result.students).toString())
        }
        if (result.migratedSessions > 0) {
            editor.putString("sessions", serializeSessions(result.sessions).toString())
        }
        editor.putBoolean("legacy_migrated_v1", true)
        editor.putInt("legacy_migrated_skipped_count", result.skippedMalformed)
        val committed = editor.commit()
        return if (committed) result.migratedStudents + result.migratedSessions else 0
    }

    private fun isJsonArrayReadableOrAbsent(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        return try {
            JSONArray(raw)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveProfile(profile: ClassProfile) {
        val obj = serializeProfile(profile)
        prefs.edit().putString("profile", obj.toString()).apply()
    }

    private fun serializeProfile(profile: ClassProfile): JSONObject = JSONObject()
        .put("repName", profile.repName)
        .put("repEmail", profile.repEmail)
        .put("repRoll", profile.repRoll)
        .put("institution", profile.institution)
        .put("department", profile.department)
        .put("branch", profile.branch)
        .put("semester", profile.semester)
        .put("year", profile.year)
        .put("section", profile.section)
        .put("tutorName", profile.tutorName)
        .put("phone", profile.phone)
        .put("photoPath", profile.photoPath)
        .put("className", profile.className)
        .put("academicYearStart", profile.academicYearStart)
        .put("academicYearEnd", profile.academicYearEnd)
        .put("tutorPhone", profile.tutorPhone)
        .put("tutorEmail", profile.tutorEmail)

    private fun readProfile(): ClassProfile {
        val raw = prefs.getString("profile", null) ?: return ClassProfile()
        return try {
            val o = JSONObject(raw)
            val rawStart = o.optInt("academicYearStart", 0)
            val rawEnd = o.optInt("academicYearEnd", 0)
            val (ayStart, ayEnd) = if (rawStart > 0 && rawEnd > rawStart) {
                rawStart to rawEnd
            } else {
                ProfileValidation.parseAcademicYearPair(o.optString("academicYear", ""))
            }
            ClassProfile(
                repName = o.optString("repName", "Class Representative").ifBlank { "Class Representative" },
                repEmail = o.optString("repEmail"),
                repRoll = o.optString("repRoll"),
                institution = o.optString("institution"),
                department = o.optString("department"),
                branch = o.optString("branch"),
                semester = o.optString("semester", "Semester 1"),
                year = o.optString("year", "1st Year"),
                section = o.optString("section", "Section A"),
                tutorName = o.optString("tutorName"),
                phone = o.optString("phone"),
                photoPath = o.optString("photoPath"),
                className = o.optString("className"),
                academicYearStart = ayStart,
                academicYearEnd = ayEnd,
                tutorPhone = o.optString("tutorPhone"),
                tutorEmail = o.optString("tutorEmail")
            )
        } catch (_: Exception) {
            ClassProfile()
        }
    }

    fun savePreferences(p: AppPreferences) {
        val obj = JSONObject()
            .put("themeModeName", p.themeModeName)
            .put("accentName", p.accentName)
            .put("animationModeName", p.animationModeName)
            .put("soundEnabled", p.soundEnabled)
            .put("hapticsEnabled", p.hapticsEnabled)
            .put("voiceAlertsEnabled", p.voiceAlertsEnabled)
            .put("lowAttendanceThreshold", p.lowAttendanceThreshold)
            .put("onboardingCompleted", p.onboardingCompleted)
            .put("postSetupIntroPending", p.postSetupIntroPending)
            .put("postSetupIntroCompleted", p.postSetupIntroCompleted)
            .put("termsAccepted", p.termsAccepted)
            .put("privacyAccepted", p.privacyAccepted)
            .put("onboardingStepIndex", p.onboardingStepIndex.coerceIn(0, 6))
            .put("lastBackupAtMs", p.lastBackupAtMs)
            .put("dynamicThemeEnabled", p.dynamicThemeEnabled)
            .put("animatedIconsEnabled", p.animatedIconsEnabled)
            .put("soundVolume", p.soundVolume.toDouble())
            .put("hapticIntensity", p.hapticIntensity.toDouble())
            .put("hapticPattern", p.hapticPattern)
            .put("ttsSpeed", p.ttsSpeed.toDouble())
            .put("ttsVolume", p.ttsVolume.toDouble())
            .put("ttsGreetingEnabled", p.ttsGreetingEnabled)
            .put("pushNotificationsEnabled", p.pushNotificationsEnabled)
            .put("lowAttendanceAlertEnabled", p.lowAttendanceAlertEnabled)
            .put("periodReminderEnabled", p.periodReminderEnabled)
            .put("shakeGestureEnabled", p.shakeGestureEnabled)
            .put("shakeSensitivity", p.shakeSensitivity.toDouble())
            .put("shakeAction", p.shakeAction)
            .put("shakeBaselineOffset", p.shakeBaselineOffset.toDouble())
            .put("aiCompanionId", p.aiCompanionId)
            .put("backupReminderFrequency", p.backupReminderFrequency)
            .put("autoLogoutTimeout", p.autoLogoutTimeout)
        prefs.edit().putString("preferences", obj.toString()).apply()
    }

    private fun readPreferences(): AppPreferences {
        val raw = prefs.getString("preferences", null) ?: return AppPreferences()
        return try {
            val o = JSONObject(raw)
            AppPreferences(
                themeModeName = o.optString("themeModeName", "DARK"),
                accentName = o.optString("accentName", "PURPLE"),
                animationModeName = o.optString("animationModeName", "BALANCED"),
                soundEnabled = o.optBoolean("soundEnabled", true),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                voiceAlertsEnabled = o.optBoolean("voiceAlertsEnabled", false),
                lowAttendanceThreshold = o.optInt("lowAttendanceThreshold", 75),
                onboardingCompleted = o.optBoolean("onboardingCompleted", false),
                postSetupIntroPending = o.optBoolean("postSetupIntroPending", false),
                postSetupIntroCompleted = o.optBoolean("postSetupIntroCompleted", false),
                termsAccepted = o.optBoolean("termsAccepted", false),
                privacyAccepted = o.optBoolean("privacyAccepted", false),
                onboardingStepIndex = o.optInt("onboardingStepIndex", 0).coerceIn(0, 6),
                lastBackupAtMs = o.optLong("lastBackupAtMs", 0L),
                dynamicThemeEnabled = o.optBoolean("dynamicThemeEnabled", false),
                animatedIconsEnabled = o.optBoolean("animatedIconsEnabled", true),
                soundVolume = o.optDouble("soundVolume", 0.8).toFloat().coerceIn(0f, 1f),
                hapticIntensity = o.optDouble("hapticIntensity", 0.7).toFloat().coerceIn(0.1f, 1f),
                hapticPattern = o.optString("hapticPattern", "SINGLE").ifBlank { "SINGLE" },
                ttsSpeed = o.optDouble("ttsSpeed", 1.0).toFloat().coerceIn(0.5f, 2f),
                ttsVolume = o.optDouble("ttsVolume", 0.8).toFloat().coerceIn(0f, 1f),
                ttsGreetingEnabled = o.optBoolean("ttsGreetingEnabled", false),
                pushNotificationsEnabled = o.optBoolean("pushNotificationsEnabled", false),
                lowAttendanceAlertEnabled = o.optBoolean("lowAttendanceAlertEnabled", true),
                periodReminderEnabled = o.optBoolean("periodReminderEnabled", false),
                shakeGestureEnabled = o.optBoolean("shakeGestureEnabled", false),
                shakeSensitivity = o.optDouble("shakeSensitivity", 0.65).toFloat().coerceIn(0f, 1f),
                shakeAction = o.optString("shakeAction", "OPEN_MARK").ifBlank { "OPEN_MARK" },
                shakeBaselineOffset = o.optDouble("shakeBaselineOffset", 0.0).toFloat().coerceIn(-1f, 1f),
                aiCompanionId = CompanionStyle.fromId(o.optString("aiCompanionId", "ALEX")).id,
                backupReminderFrequency = BackupReminderFrequency.fromId(o.optString("backupReminderFrequency", "NEVER")).id,
                autoLogoutTimeout = AutoLogoutOption.fromId(o.optString("autoLogoutTimeout", "NEVER")).id
            )
        } catch (_: Exception) {
            AppPreferences()
        }
    }

    fun saveStudents(students: List<Student>) {
        prefs.edit().putString("students", serializeStudents(students).toString()).apply()
    }

    private fun serializeStudents(students: List<Student>): JSONArray = JSONArray().apply {
        students.forEach { s ->
            put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("rollNumber", s.rollNumber)
                    .put("registerNumber", s.registerNumber)
                    .put("phone", s.phone)
                    .put("email", s.email)
                    .put("gender", s.gender)
                    .put("accommodation", s.accommodation)
                    .put("semester", s.semester)
                    .put("isFavorite", s.isFavorite)
                    .put("createdAt", s.createdAt)
            )
        }
    }

    private fun readStudents(): List<Student> {
        val raw = prefs.getString("students", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        Student(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            rollNumber = o.optString("rollNumber"),
                            registerNumber = o.optString("registerNumber"),
                            phone = o.optString("phone"),
                            email = o.optString("email"),
                            gender = o.optString("gender", "Unspecified"),
                            accommodation = o.optString("accommodation", "Day Scholar"),
                            semester = o.optString("semester"),
                            isFavorite = o.optBoolean("isFavorite", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFaculty(list: List<Faculty>) {
        val arr = JSONArray()
        list.forEach { f ->
            val subjectsArr = JSONArray().apply { f.subjects.forEach { put(it) } }
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("title", f.title)
                    .put("department", f.department)
                    .put("staffCode", f.staffCode)
                    .put("phone", f.phone)
                    .put("email", f.email)
                    .put("subjects", subjectsArr)
                    .put("isActive", f.isActive)
                    .put("isFavorite", f.isFavorite)
            )
        }
        prefs.edit().putString("faculty", arr.toString()).apply()
    }

    private fun readFaculty(): List<Faculty> {
        val raw = prefs.getString("faculty", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val subArr = o.optJSONArray("subjects") ?: JSONArray()
                    val subjects = (0 until subArr.length()).mapNotNull { subArr.optString(it).takeIf(String::isNotBlank) }
                    add(
                        Faculty(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            title = o.optString("title", "Assistant Professor"),
                            department = o.optString("department"),
                            staffCode = o.optString("staffCode"),
                            phone = o.optString("phone"),
                            email = o.optString("email"),
                            subjects = subjects,
                            isActive = o.optBoolean("isActive", true),
                            isFavorite = o.optBoolean("isFavorite", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePeriods(list: List<Period>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("dayOfWeek", p.dayOfWeek)
                    .put("label", p.label)
                    .put("subject", p.subject)
                    .put("code", p.code)
                    .put("facultyName", p.facultyName)
                    .put("facultyId", p.facultyId)
                    .put("room", p.room)
                    .put("colorHex", PeriodPalette.normalizeHex(p.colorHex))
                    .put("startMinutes", p.startMinutes)
                    .put("endMinutes", p.endMinutes)
                    .put("isBreak", p.isBreak)
            )
        }
        prefs.edit().putString("periods", arr.toString()).apply()
    }

    private fun readPeriods(): List<Period> {
        val raw = prefs.getString("periods", null) ?: return emptyList()
        return try {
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHolidays(list: List<Holiday>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("dateIso", h.dateIso)
                    .put("name", h.name)
                    .put("type", h.type.name)
                    .put("description", h.description)
                    .put("isCustom", h.isCustom)
            )
        }
        prefs.edit().putString("holidays", arr.toString()).apply()
    }

    private fun readHolidays(): List<Holiday> {
        val raw = prefs.getString("holidays", null) ?: return AttendXDefaults.referenceHolidays2026()
        return try {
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
        } catch (_: Exception) {
            AttendXDefaults.referenceHolidays2026()
        }
    }

    fun saveSessions(list: List<AttendanceSession>) {
        prefs.edit().putString("sessions", serializeSessions(list).toString()).apply()
    }

    private fun serializeSessions(list: List<AttendanceSession>): JSONArray = JSONArray().apply {
        list.forEach { s ->
            val entriesObj = JSONObject()
            s.entries.forEach { (stuId, status) ->
                if (status != AttendanceStatus.UNMARKED) {
                    entriesObj.put(stuId, status.name)
                }
            }
            put(
                JSONObject()
                    .put("dateIso", s.dateIso)
                    .put("periodId", s.periodId)
                    .put("isLocked", s.isLocked)
                    .put("savedAt", s.savedAt)
                    .put("entries", entriesObj)
            )
        }
    }

    private fun readSessions(): List<AttendanceSession> {
        val raw = prefs.getString("sessions", null) ?: return emptyList()
        return try {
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveActivities(list: List<ActivityEntry>) {
        val arr = JSONArray()
        list.take(40).forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("title", a.title)
                    .put("subtitle", a.subtitle)
                    .put("timestampMs", a.timestampMs)
            )
        }
        prefs.edit().putString("activities", arr.toString()).apply()
    }

    private fun readActivities(): List<ActivityEntry> {
        val raw = prefs.getString("activities", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ActivityEntry(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            subtitle = o.optString("subtitle"),
                            timestampMs = o.optLong("timestampMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Creates a portable JSON backup (no secrets, passwords, or device tokens included). */
    fun buildBackupJson(data: PersistedData): String = BackupCodec.buildBackupJson(data)

    /** Validates and parses a JSON backup before applying atomically. */
    fun parseBackupJson(raw: String): Result<PersistedData> = BackupCodec.parseBackupJson(
        raw = raw,
        fallbackProfile = readProfile(),
        fallbackPreferences = readPreferences(),
        fallbackActivities = readActivities()
    )

    /** Atomically commits all restored entities in a single SharedPreferences transaction. */
    fun saveAllForRestore(data: PersistedData): Boolean {
        val profileJson = serializeProfile(data.profile).toString()

        val studentsArr = JSONArray().apply {
            data.students.forEach { s ->
                put(JSONObject()
                    .put("id", s.id).put("name", s.name).put("rollNumber", s.rollNumber)
                    .put("registerNumber", s.registerNumber).put("phone", s.phone)
                    .put("email", s.email).put("gender", s.gender)
                    .put("accommodation", s.accommodation).put("semester", s.semester)
                    .put("isFavorite", s.isFavorite).put("createdAt", s.createdAt))
            }
        }
        val facultyArr = JSONArray().apply {
            data.faculty.forEach { f ->
                put(JSONObject()
                    .put("id", f.id).put("name", f.name).put("title", f.title)
                    .put("department", f.department).put("staffCode", f.staffCode)
                    .put("phone", f.phone).put("email", f.email)
                    .put("subjects", JSONArray().apply { f.subjects.forEach { put(it) } })
                    .put("isActive", f.isActive).put("isFavorite", f.isFavorite))
            }
        }
        val periodsArr = JSONArray().apply {
            data.periods.forEach { p ->
                put(JSONObject()
                    .put("id", p.id).put("dayOfWeek", p.dayOfWeek).put("label", p.label)
                    .put("subject", p.subject).put("code", p.code).put("facultyName", p.facultyName)
                    .put("facultyId", p.facultyId).put("room", p.room)
                    .put("colorHex", PeriodPalette.normalizeHex(p.colorHex))
                    .put("startMinutes", p.startMinutes)
                    .put("endMinutes", p.endMinutes).put("isBreak", p.isBreak))
            }
        }
        val holidaysArr = JSONArray().apply {
            data.holidays.forEach { h ->
                put(JSONObject()
                    .put("id", h.id).put("dateIso", h.dateIso).put("name", h.name)
                    .put("type", h.type.name).put("description", h.description).put("isCustom", h.isCustom))
            }
        }
        val sessionsArr = JSONArray().apply {
            data.sessions.forEach { s ->
                val entriesObj = JSONObject()
                s.entries.forEach { (stuId, status) ->
                    if (status != AttendanceStatus.UNMARKED) entriesObj.put(stuId, status.name)
                }
                put(JSONObject()
                    .put("dateIso", s.dateIso).put("periodId", s.periodId)
                    .put("isLocked", s.isLocked).put("savedAt", s.savedAt)
                    .put("entries", entriesObj))
            }
        }

        return prefs.edit()
            .putString("profile", profileJson)
            .putString("students", studentsArr.toString())
            .putString("faculty", facultyArr.toString())
            .putString("periods", periodsArr.toString())
            .putString("holidays", holidaysArr.toString())
            .putString("sessions", sessionsArr.toString())
            .commit()
    }

    fun clearAllSessionData() {
        prefs.edit()
            .remove("sessions")
            .remove("activities")
            .apply()
    }

    fun saveBackupHistory(list: List<BackupHistoryEntry>) {
        val arr = JSONArray()
        list.take(30).forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("action", e.action)
                    .put("format", e.format)
                    .put("studentsCount", e.studentsCount)
                    .put("sessionsCount", e.sessionsCount)
                    .put("sizeBytes", e.sizeBytes)
                    .put("timestampMs", e.timestampMs)
            )
        }
        prefs.edit().putString("backup_history", arr.toString()).apply()
    }

    private fun readBackupHistory(): List<BackupHistoryEntry> {
        val raw = prefs.getString("backup_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BackupHistoryEntry(
                            id = o.optString("id"),
                            action = o.optString("action", "BACKUP"),
                            format = o.optString("format", "JSON"),
                            studentsCount = o.optInt("studentsCount", 0),
                            sessionsCount = o.optInt("sessionsCount", 0),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            timestampMs = o.optLong("timestampMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readLoginHistory(): List<LoginHistoryEntry> {
        val raw = prefs.getString("login_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LoginHistoryEntry(
                            id = o.optString("id"),
                            method = o.optString("method"),
                            status = o.optString("status"),
                            detail = o.optString("detail"),
                            timestampMs = o.optLong("timestampMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun measureStorage(context: Context): StorageBreakdown {
        val avatarPath = readProfile().photoPath
        val avatarFile = if (avatarPath.isNotBlank()) File(avatarPath) else ProfilePhotoStorage.avatarFile(context)
        val exportCacheDir = File(context.applicationContext.cacheDir, "exports")
        return StorageCalculator.buildBreakdown(
            studentsJson = prefs.getString("students", null),
            sessionsJson = prefs.getString("sessions", null),
            profileJson = prefs.getString("profile", null),
            preferencesJson = prefs.getString("preferences", null),
            facultyJson = prefs.getString("faculty", null),
            periodsJson = prefs.getString("periods", null),
            holidaysJson = prefs.getString("holidays", null),
            activitiesJson = prefs.getString("activities", null),
            backupHistoryJson = prefs.getString("backup_history", null),
            loginHistoryJson = prefs.getString("login_history", null),
            avatarFile = avatarFile,
            exportCacheDir = exportCacheDir
        )
    }

    /** Clears ONLY temporary exported files inside cacheDir/exports/; never touches user records. */
    fun clearExportCache(context: Context): Long {
        val cacheRoot = context.applicationContext.cacheDir
        val exportCacheDir = File(cacheRoot, "exports")
        return StorageCalculator.clearExportCacheSafely(exportCacheDir, cacheRoot)
    }

    // --- Private Auth Session & Migration State (attendx_auth_private.xml, excluded from backups) ---

    fun loadAuthSession(): AuthSession {
        val isAuth = authPrefs.getBoolean("is_authenticated", false)
        if (!isAuth) return AuthSession()
        val modeName = authPrefs.getString("auth_mode", AuthMode.NONE.name)
        val mode = AuthMode.entries.firstOrNull { it.name == modeName } ?: AuthMode.NONE
        if (mode == AuthMode.NONE) return AuthSession()
        return AuthSession(
            isAuthenticated = true,
            mode = mode,
            userId = authPrefs.getString("user_id", "").orEmpty(),
            displayName = authPrefs.getString("display_name", "").orEmpty(),
            email = authPrefs.getString("email", "").orEmpty(),
            phoneNumber = authPrefs.getString("phone_number", "").orEmpty(),
            photoUrl = authPrefs.getString("photo_url", "").orEmpty(),
            rememberedDevice = authPrefs.getBoolean("remembered_device", false),
            signedInAtMs = authPrefs.getLong("signed_in_at_ms", 0L)
        )
    }

    fun saveAuthSession(session: AuthSession) {
        authPrefs.edit()
            .putBoolean("is_authenticated", session.isAuthenticated)
            .putString("auth_mode", session.mode.name)
            .putString("user_id", session.userId)
            .putString("display_name", session.displayName)
            .putString("email", session.email)
            .putString("phone_number", session.phoneNumber)
            .putString("photo_url", session.photoUrl)
            .putBoolean("remembered_device", session.rememberedDevice)
            .putLong("signed_in_at_ms", session.signedInAtMs)
            .commit()
    }

    fun clearAuthSession() {
        authPrefs.edit()
            .putBoolean("is_authenticated", false)
            .putString("auth_mode", AuthMode.NONE.name)
            .remove("user_id")
            .remove("display_name")
            .remove("email")
            .remove("photo_url")
            .remove("remembered_device")
            .remove("signed_in_at_ms")
            .commit()
    }

    fun loadRememberedEmail(): String = authPrefs.getString("remembered_email", "").orEmpty()

    fun saveRememberedEmail(email: String) {
        authPrefs.edit().putString("remembered_email", email.trim()).apply()
    }

    fun isMigrationConfirmed(): Boolean = authPrefs.getBoolean("migration_confirmed", false)

    fun setMigrationConfirmed(confirmed: Boolean) {
        authPrefs.edit().putBoolean("migration_confirmed", confirmed).commit()
    }

    /** Appends a non-sensitive login/unlock event (zero PINs, patterns, passwords, or salts). */
    fun appendLoginHistory(entry: LoginHistoryEntry): List<LoginHistoryEntry> {
        val current = readLoginHistory()
        val updated = (listOf(entry) + current).take(40)
        val arr = JSONArray()
        updated.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("method", e.method)
                    .put("status", e.status)
                    .put("detail", e.detail)
                    .put("timestampMs", e.timestampMs)
            )
        }
        prefs.edit().putString("login_history", arr.toString()).apply()
        return updated
    }

    companion object {
        const val AUTH_PREFS_NAME = "attendx_auth_private"
    }
}
