package com.attendx.nova.data

import android.content.Context
import android.content.SharedPreferences
import com.attendx.nova.model.ActivityEntry
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import org.json.JSONArray
import org.json.JSONObject

data class PersistedData(
    val profile: ClassProfile = ClassProfile(),
    val preferences: AppPreferences = AppPreferences(),
    val students: List<Student> = emptyList(),
    val faculty: List<Faculty> = emptyList(),
    val periods: List<Period> = emptyList(),
    val holidays: List<Holiday> = AttendXDefaults.referenceHolidays2026(),
    val sessions: List<AttendanceSession> = emptyList(),
    val activities: List<ActivityEntry> = emptyList()
)

class AttendXRepository(
    context: Context,
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE),
    private val legacyPrefs: SharedPreferences = context.applicationContext.getSharedPreferences("attendx_native", Context.MODE_PRIVATE)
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
        if (migratedCount > 0) {
            activities = listOf(
                ActivityEntry(
                    title = "Migrated prototype records",
                    subtitle = "Imported $migratedCount record(s) from attendx_native"
                )
            ) + activities
            saveActivities(activities)
        }
        return PersistedData(profile, preferences, students, faculty, periods, holidays, sessions, activities)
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
        val obj = JSONObject()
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
        prefs.edit().putString("profile", obj.toString()).apply()
    }

    private fun readProfile(): ClassProfile {
        val raw = prefs.getString("profile", null) ?: return ClassProfile()
        return try {
            val o = JSONObject(raw)
            ClassProfile(
                repName = o.optString("repName", "Class Representative"),
                repEmail = o.optString("repEmail"),
                repRoll = o.optString("repRoll"),
                institution = o.optString("institution"),
                department = o.optString("department"),
                branch = o.optString("branch"),
                semester = o.optString("semester", "Semester 1"),
                year = o.optString("year", "1st Year"),
                section = o.optString("section", "Section A"),
                tutorName = o.optString("tutorName"),
                phone = o.optString("phone")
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
            .put("termsAccepted", p.termsAccepted)
            .put("lastBackupAtMs", p.lastBackupAtMs)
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
                termsAccepted = o.optBoolean("termsAccepted", false),
                lastBackupAtMs = o.optLong("lastBackupAtMs", 0L)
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
                    .put("room", p.room)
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
                            room = o.optString("room"),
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
        val profileJson = JSONObject()
            .put("repName", data.profile.repName)
            .put("repEmail", data.profile.repEmail)
            .put("repRoll", data.profile.repRoll)
            .put("institution", data.profile.institution)
            .put("department", data.profile.department)
            .put("branch", data.profile.branch)
            .put("semester", data.profile.semester)
            .put("year", data.profile.year)
            .put("section", data.profile.section)
            .put("tutorName", data.profile.tutorName)
            .put("phone", data.profile.phone)
            .toString()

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
                    .put("room", p.room).put("startMinutes", p.startMinutes)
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
}
