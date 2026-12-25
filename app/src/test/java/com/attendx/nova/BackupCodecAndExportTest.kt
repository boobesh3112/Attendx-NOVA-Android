package com.attendx.nova

import com.attendx.nova.data.AttendXDefaults
import com.attendx.nova.data.BackupCodec
import com.attendx.nova.data.PersistedData
import com.attendx.nova.data.ReportExporter
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupCodecAndExportTest {

    private val defaultProfile = ClassProfile(repName = "Fallback Rep", department = "AI & DS", section = "A")
    private val defaultPrefs = AppPreferences(themeModeName = "DARK", lowAttendanceThreshold = 75)

    @Test
    fun backupRoundTrip_preservesAllEntitiesAndUnicode() {
        val original = PersistedData(
            profile = ClassProfile(
                repName = "கார்த்திக் K",
                repEmail = "karthik@campus.edu",
                repRoll = "25AD001",
                institution = "Tech Institute",
                department = "AI & DS",
                branch = "B.Tech",
                semester = "Semester 3",
                year = "2nd Year",
                section = "Section A",
                tutorName = "Dr. Kavitha R",
                phone = "+91 98400 00001"
            ),
            preferences = defaultPrefs,
            students = listOf(
                Student("s1", "தமிழ் செல்வன்", "25AD001", "REG001", "+91 90001", "t@campus.edu", "Male", "Day Scholar", "Sem 3", true, 1000L),
                Student("s2", "José María García", "25AD002", "REG002", "", "", "Unspecified", "Hosteller", "Sem 3", false, 2000L)
            ),
            faculty = listOf(
                Faculty("f1", "Dr. María José", "Professor", "AI & DS", "FAC1", "+91 99999", "m@campus.edu", listOf("ML", "தமிழ் NLP"), true, true)
            ),
            periods = listOf(
                Period("p1", 1, "P1", "Machine Learning — அடிப்படை", "AI301", "Dr. María José", "LH-1", 520, 570, false)
            ),
            holidays = listOf(
                Holiday("h1", "2026-01-14", "பொங்கல் / Pongal", HolidayType.FESTIVAL, "Harvest Festival", true)
            ),
            sessions = listOf(
                AttendanceSession(
                    dateIso = "2026-04-10",
                    periodId = "p1",
                    entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ON_DUTY),
                    isLocked = true,
                    savedAt = 123456L
                )
            ),
            activities = emptyList()
        )

        val json = BackupCodec.buildBackupJson(original, exportedAtMs = 9999L)
        val parsed = BackupCodec.parseBackupJson(json, defaultProfile, defaultPrefs, emptyList())
        assertTrue(parsed.isSuccess)
        val data = parsed.getOrThrow()

        assertEquals("கார்த்திக் K", data.profile.repName)
        assertEquals(2, data.students.size)
        assertEquals("தமிழ் செல்வன்", data.students[0].name)
        assertEquals("José María García", data.students[1].name)
        assertEquals(1, data.faculty.size)
        assertEquals(listOf("ML", "தமிழ் NLP"), data.faculty[0].subjects)
        assertEquals(1, data.periods.size)
        assertEquals("Machine Learning — அடிப்படை", data.periods[0].subject)
        assertEquals(1, data.holidays.size)
        assertEquals("பொங்கல் / Pongal", data.holidays[0].name)
        assertEquals(1, data.sessions.size)
        assertTrue(data.sessions[0].isLocked)
        assertEquals(AttendanceStatus.ON_DUTY, data.sessions[0].entries["s2"])
    }

    @Test
    fun parseBackupJson_rejectsEmptyBlankUnrelatedWrongAppBadSchemaAndOversized() {
        assertTrue(BackupCodec.parseBackupJson("", defaultProfile, defaultPrefs, emptyList()).isFailure)
        assertTrue(BackupCodec.parseBackupJson("   ", defaultProfile, defaultPrefs, emptyList()).isFailure)
        assertTrue(BackupCodec.parseBackupJson("not-json", defaultProfile, defaultPrefs, emptyList()).isFailure)
        assertTrue(BackupCodec.parseBackupJson("{}", defaultProfile, defaultPrefs, emptyList()).isFailure)
        assertTrue(BackupCodec.parseBackupJson("""{"foo":"bar","count":42}""", defaultProfile, defaultPrefs, emptyList()).isFailure)
        assertTrue(
            BackupCodec.parseBackupJson(
                """{"app":"Other App","schemaVersion":2,"students":[]}""",
                defaultProfile,
                defaultPrefs,
                emptyList()
            ).isFailure
        )
        assertTrue(
            BackupCodec.parseBackupJson(
                """{"app":"AttendX Nova","schemaVersion":99,"students":[]}""",
                defaultProfile,
                defaultPrefs,
                emptyList()
            ).isFailure
        )

        val oversized = "{\"app\":\"AttendX Nova\",\"pad\":\"" + "x".repeat(BackupCodec.MAX_BACKUP_BYTES + 10) + "\"}"
        assertTrue(BackupCodec.parseBackupJson(oversized, defaultProfile, defaultPrefs, emptyList()).isFailure)
    }

    @Test
    fun parseBackupJson_deduplicatesIdsKeepsLatestSessionAndIgnoresInvalidRows() {
        val raw = """
            {
              "app": "AttendX Nova",
              "schemaVersion": 2,
              "unknownFutureField": { "nested": true },
              "students": [
                { "id": "s1", "name": "First S1", "rollNumber": "R1" },
                { "id": "s1", "name": "Duplicate S1", "rollNumber": "R1B" },
                { "id": "s2", "name": "   ", "rollNumber": "R2" }
              ],
              "faculty": [
                { "id": "f1", "name": "Dr. A" },
                { "id": "f1", "name": "Dr. A Dup" }
              ],
              "periods": [
                { "id": "p1", "dayOfWeek": 1, "label": "P1", "subject": "Math", "startMinutes": 540, "endMinutes": 590 },
                { "id": "p1", "dayOfWeek": 1, "label": "P1", "subject": "Dup", "startMinutes": 540, "endMinutes": 590 },
                { "id": "p_bad", "dayOfWeek": 1, "label": "PX", "subject": "Bad", "startMinutes": 600, "endMinutes": 550 }
              ],
              "holidays": [
                { "id": "h1", "dateIso": "2026-08-15", "name": "Independence Day", "type": "NATIONAL" },
                { "id": "h1", "dateIso": "2026-08-15", "name": "Dup Day", "type": "NATIONAL" },
                { "id": "h_bad", "dateIso": "not-a-date", "name": "Invalid Date" }
              ],
              "sessions": [
                { "dateIso": "2026-04-10", "periodId": "daily", "savedAt": 100, "entries": { "s1": "ABSENT" } },
                { "dateIso": "2026-04-10", "periodId": "daily", "savedAt": 250, "entries": { "s1": "PRESENT", "s9": "UNMARKED" } },
                { "dateIso": "bad-date", "periodId": "daily", "savedAt": 300, "entries": { "s1": "PRESENT" } }
              ]
            }
        """.trimIndent()

        val result = BackupCodec.parseBackupJson(raw, defaultProfile, defaultPrefs, emptyList()).getOrThrow()
        assertEquals(1, result.students.size)
        assertEquals("First S1", result.students[0].name)
        assertEquals(1, result.faculty.size)
        assertEquals(1, result.periods.size)
        assertEquals(1, result.holidays.size)
        assertEquals(1, result.sessions.size)
        assertEquals(AttendanceStatus.PRESENT, result.sessions[0].entries["s1"])
        assertFalse(result.sessions[0].entries.containsKey("s9"))
    }

    @Test
    fun mergeLegacyPrototypeData_isIdempotentAndSkipsMalformedAndRollCollisions() {
        val existingStudents = listOf(Student("s_existing", "Existing", "25AD001"))
        val existingSessions = listOf(
            AttendanceSession("2026-04-01", "daily", mapOf("s_existing" to AttendanceStatus.PRESENT))
        )
        val legacyStudentsJson = """
            [
              { "id": "s_existing", "name": "Should Skip Same ID", "rollNumber": "25AD099" },
              { "id": "s_roll_dup", "name": "Should Skip Same Roll", "rollNumber": "25ad001" },
              { "id": "s_new", "name": "New Legacy Student", "rollNumber": "25AD002" },
              { "id": "", "name": "Missing ID" },
              "not-an-object"
            ]
        """.trimIndent()
        val legacyAttendance = mapOf(
            "2026-04-01" to """{"s_existing":"ABSENT"}""", // already exists -> must NOT overwrite
            "2026-04-02" to """{"s_new":"Present","s_existing":"UNMARKED"}""",
            "invalid-date" to """{"s_new":"P"}""",
            "2026-04-03" to """{malformed"""
        )

        val first = BackupCodec.mergeLegacyPrototypeData(existingStudents, existingSessions, legacyStudentsJson, legacyAttendance)
        assertEquals(2, first.students.size)
        assertEquals(1, first.migratedStudents)
        assertEquals(2, first.sessions.size)
        assertEquals(1, first.migratedSessions)
        assertEquals(4, first.skippedMalformed) // missing id + non-object + invalid date + malformed json
        // Original list untouched
        assertEquals(1, existingStudents.size)
        assertEquals(1, existingSessions.size)
        // Existing session not overwritten
        assertEquals(AttendanceStatus.PRESENT, first.sessions.first { it.dateIso == "2026-04-01" }.entries["s_existing"])

        // Second run with already-merged lists must migrate 0 new items
        val second = BackupCodec.mergeLegacyPrototypeData(first.students, first.sessions, legacyStudentsJson, legacyAttendance)
        assertEquals(0, second.migratedStudents)
        assertEquals(0, second.migratedSessions)
        assertEquals(2, second.students.size)
        assertEquals(2, second.sessions.size)
    }

    @Test
    fun reportExporter_handlesCsvInjectionEmptyRangesUnicodeAndDeterministicToday() {
        val fixedToday = LocalDate.of(2026, 4, 20)
        val profile = ClassProfile(department = "AI & DS", section = "A")
        val trickyStudents = listOf(
            Student("1", "=CMD()", "R1"),
            Student("2", "+1+1", "R2"),
            Student("3", "-2-2", "R3"),
            Student("4", "@SUM(A1)", "R4"),
            Student("5", "\tTabLead", "R5"),
            Student("6", "\rCrLead", "R6"),
            Student("7", "தமிழ் மாணவர்", "R7")
        )
        val sessions = listOf(
            AttendanceSession("2026-04-20", entries = mapOf("1" to AttendanceStatus.PRESENT, "7" to AttendanceStatus.ON_DUTY)),
            AttendanceSession("2026-04-05", entries = mapOf("7" to AttendanceStatus.ABSENT))
        )

        val csv = ReportExporter.buildTextContent(ExportFormat.CSV, ExportScope.ALL_TIME, profile, trickyStudents, sessions, today = fixedToday)
        assertTrue(csv.contains("\"'=CMD()\""))
        assertTrue(csv.contains("\"'+1+1\""))
        assertTrue(csv.contains("\"'-2-2\""))
        assertTrue(csv.contains("\"'@SUM(A1)\""))
        assertTrue(csv.contains("\"'\tTabLead\""))
        assertTrue(csv.contains("\"'\rCrLead\""))
        assertTrue(csv.contains("\"தமிழ் மாணவர்\""))

        // Deterministic JSON date + scope filtering
        val jsonToday = JSONObject(ReportExporter.buildTextContent(ExportFormat.JSON, ExportScope.TODAY, profile, trickyStudents, sessions, today = fixedToday))
        assertEquals("2026-04-20", jsonToday.getString("generatedOn"))
        assertEquals(1, jsonToday.getInt("daysLogged"))

        val jsonWeek = JSONObject(ReportExporter.buildTextContent(ExportFormat.JSON, ExportScope.LAST_7_DAYS, profile, trickyStudents, sessions, today = fixedToday))
        assertEquals(1, jsonWeek.getInt("daysLogged"))

        val jsonMonth = JSONObject(ReportExporter.buildTextContent(ExportFormat.JSON, ExportScope.THIS_MONTH, profile, trickyStudents, sessions, today = fixedToday))
        assertEquals(2, jsonMonth.getInt("daysLogged"))

        // Empty range
        val emptyTxt = ReportExporter.buildTextContent(ExportFormat.TXT, ExportScope.YESTERDAY, profile, emptyList(), emptyList(), today = fixedToday)
        assertTrue(emptyTxt.contains("Avg: No Data"))
        assertTrue(emptyTxt.contains("No student records found"))
    }

    @Test
    fun reportExporter_handlesLargeDatasetAccurately() {
        val today = LocalDate.of(2026, 6, 30)
        val students = (1..200).map { i -> Student("s$i", "Student $i", "25AD%03d".format(i)) }
        val sessions = (0 until 60).map { d ->
            val date = today.minusDays(d.toLong()).toString()
            val entries = students.associate { s ->
                val idx = s.id.removePrefix("s").toInt()
                s.id to if ((idx + d) % 4 == 0) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT
            }
            AttendanceSession(dateIso = date, periodId = "daily", entries = entries)
        }

        val jsonText = ReportExporter.buildTextContent(
            ExportFormat.JSON,
            ExportScope.ALL_TIME,
            ClassProfile(department = "CSE", section = "A"),
            students,
            sessions,
            today = today
        )
        val root = JSONObject(jsonText)
        assertEquals(60, root.getInt("daysLogged"))
        assertEquals(75.0, root.getDouble("averageAttendance"), 0.01)
        assertEquals(200, root.getJSONArray("students").length())
    }

    @Test
    fun defaultEightPeriodTimetable_spans0840To1640WithoutOverlaps() {
        val all = AttendXDefaults.defaultEightPeriodTimetable()
        assertEquals(6 * 11, all.size) // 6 days (Mon-Sat), 8 periods + 3 breaks
        for (day in 1..6) {
            val daySlots = all.filter { it.dayOfWeek == day }.sortedBy { it.startMinutes }
            assertEquals(8, daySlots.count { !it.isBreak })
            assertEquals(3, daySlots.count { it.isBreak })
            assertEquals("08:40", daySlots.first().startTimeFormatted)
            assertEquals("16:40", daySlots.last().endTimeFormatted)
            for (i in 0 until daySlots.lastIndex) {
                assertTrue(
                    "Slots must not overlap on day $day",
                    daySlots[i].endMinutes <= daySlots[i + 1].startMinutes
                )
            }
        }
    }
}
