package com.attendx.nova.data

import android.content.Context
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

class AttendXRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE)
    private val legacyPrefs = context.applicationContext.getSharedPreferences("attendx_native", Context.MODE_PRIVATE)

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

    /** Idempotent, non-destructive migration from the original AttendX Nova prototype store. */
    private fun migrateLegacyPrototypeIfNeeded(): Int {
        if (prefs.getBoolean("legacy_migrated_v1", false)) return 0
        val legacyStudentsRaw = legacyPrefs.getString("students", null)
        var migrated = 0

        if (!legacyStudentsRaw.isNullOrBlank()) {
            val existing = readStudents().associateBy { it.id }.toMutableMap()
            try {
                val arr = JSONArray(legacyStudentsRaw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    if (id !in existing) {
                        existing[id] = Student(
                            id = id,
                            name = obj.optString("name"),
                            rollNumber = obj.optString("rollNumber")
                        )
                        migrated++
                    }
                }
                saveStudents(existing.values.toList())
            } catch (_: Exception) {
                // Keep original untouched on malformed legacy JSON
            }
        }

        val existingSessions = readSessions().associateBy { it.sessionKey }.toMutableMap()
        legacyPrefs.all.forEach { (key, value) ->
            if (key.startsWith("attendance:") && value is String) {
                val dateIso = key.removePrefix("attendance:")
                val sessionKey = "$dateIso|daily"
                if (sessionKey !in existingSessions) {
                    try {
                        val obj = JSONObject(value)
                        val entries = mutableMapOf<String, AttendanceStatus>()
                        obj.keys().forEach { studentId ->
                            entries[studentId] = AttendanceStatus.fromLegacy(obj.optString(studentId))
                        }
                        if (entries.isNotEmpty()) {
                            existingSessions[sessionKey] = AttendanceSession(
                                dateIso = dateIso,
                                periodId = "daily",
                                entries = entries,
                                isLocked = false,
                                savedAt = System.currentTimeMillis()
                            )
                            migrated++
                        }
                    } catch (_: Exception) {
                        // Skip malformed day entry safely
                    }
                }
            }
        }
        saveSessions(existingSessions.values.toList())
        prefs.edit().putBoolean("legacy_migrated_v1", true).apply()
        return migrated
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
                onboardingCompleted = o.optBoolean("onboardingCompleted", false)
            )
        } catch (_: Exception) {
            AppPreferences()
        }
    }

    fun saveStudents(students: List<Student>) {
        val arr = JSONArray()
        students.forEach { s ->
            arr.put(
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
        prefs.edit().putString("students", arr.toString()).apply()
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
        val arr = JSONArray()
        list.forEach { s ->
            val entriesObj = JSONObject()
            s.entries.forEach { (stuId, status) ->
                if (status != AttendanceStatus.UNMARKED) {
                    entriesObj.put(stuId, status.name)
                }
            }
            arr.put(
                JSONObject()
                    .put("dateIso", s.dateIso)
                    .put("periodId", s.periodId)
                    .put("isLocked", s.isLocked)
                    .put("savedAt", s.savedAt)
                    .put("entries", entriesObj)
            )
        }
        prefs.edit().putString("sessions", arr.toString()).apply()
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
    fun buildBackupJson(data: PersistedData): String {
        val root = JSONObject()
            .put("schemaVersion", 2)
            .put("app", "AttendX Nova")
            .put("exportedAt", System.currentTimeMillis())
        root.put("profile", JSONObject().apply {
            put("repName", data.profile.repName)
            put("repEmail", data.profile.repEmail)
            put("repRoll", data.profile.repRoll)
            put("institution", data.profile.institution)
            put("department", data.profile.department)
            put("branch", data.profile.branch)
            put("semester", data.profile.semester)
            put("year", data.profile.year)
            put("section", data.profile.section)
            put("tutorName", data.profile.tutorName)
            put("phone", data.profile.phone)
        })
        root.put("studentsCount", data.students.size)
        root.put("sessionsCount", data.sessions.size)
        root.put("students", JSONArray().apply {
            data.students.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("rollNumber", s.rollNumber)
                    put("registerNumber", s.registerNumber); put("phone", s.phone)
                    put("email", s.email); put("gender", s.gender)
                    put("accommodation", s.accommodation); put("semester", s.semester)
                    put("isFavorite", s.isFavorite); put("createdAt", s.createdAt)
                })
            }
        })
        root.put("faculty", JSONArray().apply {
            data.faculty.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("name", f.name); put("title", f.title)
                    put("department", f.department); put("staffCode", f.staffCode)
                    put("phone", f.phone); put("email", f.email)
                    put("subjects", JSONArray().apply { f.subjects.forEach { put(it) } })
                    put("isActive", f.isActive); put("isFavorite", f.isFavorite)
                })
            }
        })
        root.put("periods", JSONArray().apply {
            data.periods.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("dayOfWeek", p.dayOfWeek); put("label", p.label)
                    put("subject", p.subject); put("code", p.code); put("facultyName", p.facultyName)
                    put("room", p.room); put("startMinutes", p.startMinutes)
                    put("endMinutes", p.endMinutes); put("isBreak", p.isBreak)
                })
            }
        })
        root.put("holidays", JSONArray().apply {
            data.holidays.forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id); put("dateIso", h.dateIso); put("name", h.name)
                    put("type", h.type.name); put("description", h.description); put("isCustom", h.isCustom)
                })
            }
        })
        root.put("sessions", JSONArray().apply {
            data.sessions.forEach { s ->
                put(JSONObject().apply {
                    put("dateIso", s.dateIso); put("periodId", s.periodId)
                    put("isLocked", s.isLocked); put("savedAt", s.savedAt)
                    put("entries", JSONObject().apply {
                        s.entries.forEach { (k, v) -> if (v != AttendanceStatus.UNMARKED) put(k, v.name) }
                    })
                })
            }
        })
        return root.toString(2)
    }

    /** Validates and parses a JSON backup before applying atomically. */
    fun parseBackupJson(raw: String): Result<PersistedData> = runCatching {
        require(raw.length <= 5_000_000) { "Backup file exceeds 5 MB safety limit." }
        val root = JSONObject(raw)
        val pObj = root.optJSONObject("profile")
        val profile = if (pObj != null) {
            ClassProfile(
                repName = pObj.optString("repName", "Class Representative"),
                repEmail = pObj.optString("repEmail"),
                repRoll = pObj.optString("repRoll"),
                institution = pObj.optString("institution"),
                department = pObj.optString("department"),
                branch = pObj.optString("branch"),
                semester = pObj.optString("semester", "Semester 1"),
                year = pObj.optString("year", "1st Year"),
                section = pObj.optString("section", "Section A"),
                tutorName = pObj.optString("tutorName"),
                phone = pObj.optString("phone")
            )
        } else readProfile()

        val studentsArr = root.optJSONArray("students") ?: JSONArray()
        val students = (0 until studentsArr.length()).mapNotNull { i ->
            val o = studentsArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            val roll = o.optString("rollNumber").trim()
            if (name.isBlank()) return@mapNotNull null
            Student(
                id = o.optString("id").ifBlank { "stu_$i" },
                name = name,
                rollNumber = roll,
                registerNumber = o.optString("registerNumber"),
                phone = o.optString("phone"),
                email = o.optString("email"),
                gender = o.optString("gender", "Unspecified"),
                accommodation = o.optString("accommodation", "Day Scholar"),
                semester = o.optString("semester"),
                isFavorite = o.optBoolean("isFavorite", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val facultyArr = root.optJSONArray("faculty") ?: JSONArray()
        val faculty = (0 until facultyArr.length()).mapNotNull { i ->
            val o = facultyArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            val subArr = o.optJSONArray("subjects") ?: JSONArray()
            Faculty(
                id = o.optString("id").ifBlank { "fac_$i" },
                name = name,
                title = o.optString("title", "Assistant Professor"),
                department = o.optString("department"),
                staffCode = o.optString("staffCode"),
                phone = o.optString("phone"),
                email = o.optString("email"),
                subjects = (0 until subArr.length()).mapNotNull { subArr.optString(it).takeIf(String::isNotBlank) },
                isActive = o.optBoolean("isActive", true),
                isFavorite = o.optBoolean("isFavorite", false)
            )
        }

        val periodsArr = root.optJSONArray("periods") ?: JSONArray()
        val periods = (0 until periodsArr.length()).mapNotNull { i ->
            val o = periodsArr.optJSONObject(i) ?: return@mapNotNull null
            Period(
                id = o.optString("id").ifBlank { "per_$i" },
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
        }

        val holidaysArr = root.optJSONArray("holidays") ?: JSONArray()
        val holidays = if (holidaysArr.length() == 0) AttendXDefaults.referenceHolidays2026() else {
            (0 until holidaysArr.length()).mapNotNull { i ->
                val o = holidaysArr.optJSONObject(i) ?: return@mapNotNull null
                val typeName = o.optString("type", HolidayType.CAMPUS.name)
                Holiday(
                    id = o.optString("id").ifBlank { "hol_$i" },
                    dateIso = o.optString("dateIso"),
                    name = o.optString("name"),
                    type = HolidayType.entries.firstOrNull { it.name == typeName } ?: HolidayType.CAMPUS,
                    description = o.optString("description"),
                    isCustom = o.optBoolean("isCustom", false)
                )
            }
        }

        val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
        val sessions = (0 until sessionsArr.length()).mapNotNull { i ->
            val o = sessionsArr.optJSONObject(i) ?: return@mapNotNull null
            val dateIso = o.optString("dateIso")
            if (dateIso.isBlank()) return@mapNotNull null
            val entriesObj = o.optJSONObject("entries") ?: JSONObject()
            val map = mutableMapOf<String, AttendanceStatus>()
            entriesObj.keys().forEach { k -> map[k] = AttendanceStatus.fromLegacy(entriesObj.optString(k)) }
            AttendanceSession(
                dateIso = dateIso,
                periodId = o.optString("periodId", "daily"),
                entries = map,
                isLocked = o.optBoolean("isLocked", false),
                savedAt = o.optLong("savedAt", 0L)
            )
        }

        PersistedData(
            profile = profile,
            preferences = readPreferences(),
            students = students,
            faculty = faculty,
            periods = periods,
            holidays = holidays,
            sessions = sessions,
            activities = readActivities()
        )
    }

    fun clearAllSessionData() {
        prefs.edit()
            .remove("sessions")
            .remove("activities")
            .apply()
    }
}
