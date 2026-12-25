package com.attendx.nova.data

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

data class LegacyMigrationResult(
    val students: List<Student>,
    val sessions: List<AttendanceSession>,
    val migratedStudents: Int,
    val migratedSessions: Int,
    val skippedMalformed: Int
)

/**
 * Pure-JVM codec for AttendX Nova JSON backup/restore and legacy prototype migration.
 * Validates schema shape, deduplicates IDs/session keys, skips malformed records safely,
 * and never mutates input collections in place.
 */
object BackupCodec {

    const val MAX_BACKUP_BYTES = 5_000_000

    fun buildBackupJson(data: PersistedData, exportedAtMs: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
            .put("schemaVersion", 2)
            .put("app", "AttendX Nova")
            .put("exportedAt", exportedAtMs)
        root.put("profilePhotoIncluded", false)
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
            put("className", data.profile.className)
            put("academicYearStart", data.profile.academicYearStart)
            put("academicYearEnd", data.profile.academicYearEnd)
            put("tutorPhone", data.profile.tutorPhone)
            put("tutorEmail", data.profile.tutorEmail)
            // Note: local profile photo image bytes are intentionally excluded from portable JSON backups.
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
                    put("facultyId", p.facultyId); put("room", p.room)
                    put("colorHex", PeriodPalette.normalizeHex(p.colorHex))
                    put("startMinutes", p.startMinutes)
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

    /**
     * Validates and parses a JSON backup.
     * Rejects empty/unrelated JSON objects, oversized payloads, and deduplicates IDs/keys.
     */
    fun parseBackupJson(
        raw: String,
        fallbackProfile: ClassProfile,
        fallbackPreferences: com.attendx.nova.model.AppPreferences,
        fallbackActivities: List<com.attendx.nova.model.ActivityEntry>
    ): Result<PersistedData> = runCatching {
        require(raw.isNotBlank()) { "Backup JSON is empty." }
        require(raw.length <= MAX_BACKUP_BYTES) { "Backup file exceeds 5 MB safety limit." }

        val root = JSONObject(raw)
        val hasRecognizedSection = listOf("app", "schemaVersion", "profile", "students", "faculty", "periods", "holidays", "sessions")
            .any { root.has(it) }
        require(hasRecognizedSection) {
            "Unrecognized JSON format. Expected an AttendX Nova backup file."
        }
        if (root.has("app")) {
            val appName = root.optString("app")
            require(appName.equals("AttendX Nova", ignoreCase = true) || appName.isBlank()) {
                "Backup belongs to a different app ($appName)."
            }
        }
        if (root.has("schemaVersion")) {
            val ver = root.optInt("schemaVersion", -1)
            require(ver in 1..2) { "Unsupported backup schema version: $ver" }
        }

        val pObj = root.optJSONObject("profile")
        val profile = if (pObj != null) {
            val rawStart = pObj.optInt("academicYearStart", 0)
            val rawEnd = pObj.optInt("academicYearEnd", 0)
            val (ayStart, ayEnd) = if (rawStart > 0 && rawEnd > rawStart && ProfileValidation.validateAcademicYearRange(rawStart, rawEnd) == null) {
                rawStart to rawEnd
            } else {
                ProfileValidation.parseAcademicYearPair(pObj.optString("academicYear", ""))
            }
            ClassProfile(
                repName = pObj.optString("repName", "Class Representative").ifBlank { "Class Representative" },
                repEmail = pObj.optString("repEmail"),
                repRoll = pObj.optString("repRoll"),
                institution = pObj.optString("institution"),
                department = pObj.optString("department"),
                branch = pObj.optString("branch"),
                semester = pObj.optString("semester", "Semester 1"),
                year = pObj.optString("year", "1st Year"),
                section = pObj.optString("section", "Section A"),
                tutorName = pObj.optString("tutorName"),
                phone = pObj.optString("phone"),
                // Preserve existing local device avatar path since JSON backups do not carry image files.
                photoPath = fallbackProfile.photoPath,
                className = pObj.optString("className"),
                academicYearStart = ayStart,
                academicYearEnd = ayEnd,
                tutorPhone = pObj.optString("tutorPhone"),
                tutorEmail = pObj.optString("tutorEmail")
            )
        } else fallbackProfile

        // Deduplicate students by ID (first-win preserves canonical entry; ignores blank names)
        val seenStudentIds = mutableSetOf<String>()
        val studentsArr = root.optJSONArray("students") ?: JSONArray()
        val students = (0 until studentsArr.length()).mapNotNull { i ->
            val o = studentsArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            val id = o.optString("id").trim().ifBlank { "stu_$i" }
            if (!seenStudentIds.add(id)) return@mapNotNull null
            Student(
                id = id,
                name = name,
                rollNumber = o.optString("rollNumber").trim(),
                registerNumber = o.optString("registerNumber").trim(),
                phone = o.optString("phone").trim(),
                email = o.optString("email").trim(),
                gender = o.optString("gender", "Unspecified"),
                accommodation = o.optString("accommodation", "Day Scholar"),
                semester = o.optString("semester"),
                isFavorite = o.optBoolean("isFavorite", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        // Deduplicate faculty by ID
        val seenFacultyIds = mutableSetOf<String>()
        val facultyArr = root.optJSONArray("faculty") ?: JSONArray()
        val faculty = (0 until facultyArr.length()).mapNotNull { i ->
            val o = facultyArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            val id = o.optString("id").trim().ifBlank { "fac_$i" }
            if (!seenFacultyIds.add(id)) return@mapNotNull null
            val subArr = o.optJSONArray("subjects") ?: JSONArray()
            Faculty(
                id = id,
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

        // Deduplicate periods by ID and ignore invalid time ranges
        val seenPeriodIds = mutableSetOf<String>()
        val periodsArr = root.optJSONArray("periods") ?: JSONArray()
        val periods = (0 until periodsArr.length()).mapNotNull { i ->
            val o = periodsArr.optJSONObject(i) ?: return@mapNotNull null
            val start = o.optInt("startMinutes", 540)
            val end = o.optInt("endMinutes", 590)
            if (end <= start || start < 0 || end > 24 * 60) return@mapNotNull null
            val day = o.optInt("dayOfWeek", 1).coerceIn(1, 7)
            val id = o.optString("id").trim().ifBlank { "per_$i" }
            if (!seenPeriodIds.add(id)) return@mapNotNull null
            Period(
                id = id,
                dayOfWeek = day,
                label = o.optString("label"),
                subject = o.optString("subject").trim(),
                code = o.optString("code"),
                facultyName = o.optString("facultyName"),
                facultyId = o.optString("facultyId"),
                room = o.optString("room"),
                colorHex = PeriodPalette.normalizeHex(o.optString("colorHex", "")),
                startMinutes = start,
                endMinutes = end,
                isBreak = o.optBoolean("isBreak", false)
            )
        }

        // Holidays: use 2026 reference list only when the key is missing or empty
        val holidaysArr = root.optJSONArray("holidays")
        val seenHolidayIds = mutableSetOf<String>()
        val holidays = if (holidaysArr == null || holidaysArr.length() == 0) {
            AttendXDefaults.referenceHolidays2026()
        } else {
            (0 until holidaysArr.length()).mapNotNull { i ->
                val o = holidaysArr.optJSONObject(i) ?: return@mapNotNull null
                val dateIso = o.optString("dateIso").trim()
                val name = o.optString("name").trim()
                if (name.isBlank() || AttendanceAnalytics.parseDate(dateIso) == null) return@mapNotNull null
                val id = o.optString("id").trim().ifBlank { "hol_$i" }
                if (!seenHolidayIds.add(id)) return@mapNotNull null
                val typeName = o.optString("type", HolidayType.CAMPUS.name)
                Holiday(
                    id = id,
                    dateIso = dateIso,
                    name = name,
                    type = HolidayType.entries.firstOrNull { it.name == typeName } ?: HolidayType.CAMPUS,
                    description = o.optString("description"),
                    isCustom = o.optBoolean("isCustom", false)
                )
            }
        }

        // Deduplicate sessions by dateIso|periodId (keep latest savedAt if duplicate)
        val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
        val sessionsMap = linkedMapOf<String, AttendanceSession>()
        for (i in 0 until sessionsArr.length()) {
            val o = sessionsArr.optJSONObject(i) ?: continue
            val dateIso = o.optString("dateIso").trim()
            if (AttendanceAnalytics.parseDate(dateIso) == null) continue
            val periodId = o.optString("periodId", "daily").ifBlank { "daily" }
            val entriesObj = o.optJSONObject("entries") ?: JSONObject()
            val map = mutableMapOf<String, AttendanceStatus>()
            entriesObj.keys().forEach { k ->
                val st = AttendanceStatus.fromLegacy(entriesObj.optString(k))
                if (st != AttendanceStatus.UNMARKED) map[k] = st
            }
            val candidate = AttendanceSession(
                dateIso = dateIso,
                periodId = periodId,
                entries = map,
                isLocked = o.optBoolean("isLocked", false),
                savedAt = o.optLong("savedAt", 0L)
            )
            val prev = sessionsMap[candidate.sessionKey]
            if (prev == null || candidate.savedAt >= prev.savedAt) {
                sessionsMap[candidate.sessionKey] = candidate
            }
        }

        PersistedData(
            profile = profile,
            preferences = fallbackPreferences,
            students = students,
            faculty = faculty,
            periods = periods,
            holidays = holidays,
            sessions = sessionsMap.values.toList(),
            activities = fallbackActivities
        )
    }

    /** Idempotent, non-destructive merger for legacy attendx_native prototype data. */
    fun mergeLegacyPrototypeData(
        existingStudents: List<Student>,
        existingSessions: List<AttendanceSession>,
        legacyStudentsRaw: String?,
        legacyAttendanceByDate: Map<String, String>
    ): LegacyMigrationResult {
        var skipped = 0
        val studentsById = existingStudents.associateBy { it.id }.toMutableMap()
        val existingRolls = existingStudents.map { it.rollNumber.trim().lowercase() }.filter { it.isNotBlank() }.toMutableSet()
        var migratedStudents = 0

        if (!legacyStudentsRaw.isNullOrBlank()) {
            try {
                val arr = JSONArray(legacyStudentsRaw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i)
                    if (o == null) {
                        skipped++
                        continue
                    }
                    val id = o.optString("id").trim()
                    val name = o.optString("name").trim()
                    val roll = o.optString("rollNumber").trim()
                    if (id.isBlank() || name.isBlank()) {
                        skipped++
                        continue
                    }
                    if (id in studentsById) continue
                    if (roll.isNotBlank() && roll.lowercase() in existingRolls) continue
                    studentsById[id] = Student(id = id, name = name, rollNumber = roll)
                    if (roll.isNotBlank()) existingRolls.add(roll.lowercase())
                    migratedStudents++
                }
            } catch (_: Exception) {
                skipped++
            }
        }

        val sessionsByKey = existingSessions.associateBy { it.sessionKey }.toMutableMap()
        var migratedSessions = 0
        legacyAttendanceByDate.forEach { (dateIso, rawJson) ->
            if (AttendanceAnalytics.parseDate(dateIso) == null) {
                skipped++
                return@forEach
            }
            val sessionKey = "$dateIso|daily"
            if (sessionKey in sessionsByKey) return@forEach
            try {
                val obj = JSONObject(rawJson)
                val entries = mutableMapOf<String, AttendanceStatus>()
                obj.keys().forEach { studentId ->
                    val status = AttendanceStatus.fromLegacy(obj.optString(studentId))
                    if (status != AttendanceStatus.UNMARKED) {
                        entries[studentId] = status
                    }
                }
                if (entries.isNotEmpty()) {
                    sessionsByKey[sessionKey] = AttendanceSession(
                        dateIso = dateIso,
                        periodId = "daily",
                        entries = entries,
                        isLocked = false,
                        savedAt = System.currentTimeMillis()
                    )
                    migratedSessions++
                }
            } catch (_: Exception) {
                skipped++
            }
        }

        return LegacyMigrationResult(
            students = studentsById.values.toList(),
            sessions = sessionsByKey.values.toList(),
            migratedStudents = migratedStudents,
            migratedSessions = migratedSessions,
            skippedMalformed = skipped
        )
    }
}
