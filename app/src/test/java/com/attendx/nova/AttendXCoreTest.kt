package com.attendx.nova

import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.ReportExporter
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AttendXCoreTest {

    private val s1 = Student(id = "s1", name = "Aarav Kumar", rollNumber = "24CS001")
    private val s2 = Student(id = "s2", name = "=SUM(1,2) Mal", rollNumber = "24CS002")

    @Test
    fun legacyStatusMapping_handlesKnownAndUnknownValues() {
        assertEquals(AttendanceStatus.PRESENT, AttendanceStatus.fromLegacy("P"))
        assertEquals(AttendanceStatus.PRESENT, AttendanceStatus.fromLegacy(" present "))
        assertEquals(AttendanceStatus.ABSENT, AttendanceStatus.fromLegacy("a"))
        assertEquals(AttendanceStatus.ON_DUTY, AttendanceStatus.fromLegacy("On Duty"))
        assertEquals(AttendanceStatus.ON_DUTY, AttendanceStatus.fromLegacy("on_duty"))
        assertEquals(AttendanceStatus.ON_DUTY, AttendanceStatus.fromLegacy("OD"))
        assertEquals(AttendanceStatus.LEAVE, AttendanceStatus.fromLegacy("leave"))
        assertEquals(AttendanceStatus.UNMARKED, AttendanceStatus.fromLegacy(null))
        assertEquals(AttendanceStatus.UNMARKED, AttendanceStatus.fromLegacy("   "))
        assertEquals(AttendanceStatus.OTHER, AttendanceStatus.fromLegacy("custom_status"))
    }

    @Test
    fun computeStudentStats_countsPresentAndOdAndExcludesUnmarked() {
        val sessions = listOf(
            AttendanceSession(
                dateIso = "2026-03-02",
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT)
            ),
            AttendanceSession(
                dateIso = "2026-03-03",
                entries = mapOf("s1" to AttendanceStatus.ON_DUTY, "s2" to AttendanceStatus.UNMARKED)
            ),
            AttendanceSession(
                dateIso = "2026-03-04",
                entries = mapOf("s1" to AttendanceStatus.ABSENT, "s2" to AttendanceStatus.PRESENT)
            ),
            AttendanceSession(
                dateIso = "2026-03-05",
                entries = mapOf("s1" to AttendanceStatus.LEAVE)
            ),
            // Empty session should be ignored
            AttendanceSession(dateIso = "2026-03-06", entries = emptyMap())
        )

        val stats = AttendanceAnalytics.computeStudentStats(listOf(s1, s2), sessions).associateBy { it.student.id }
        val stat1 = stats.getValue("s1")
        assertEquals(1, stat1.presentSessions)
        assertEquals(1, stat1.onDutySessions)
        assertEquals(1, stat1.absentSessions)
        assertEquals(1, stat1.leaveSessions)
        assertEquals(4, stat1.totalMarked)
        assertEquals(2, stat1.attended)
        assertEquals(50.0f, stat1.percentage!!, 0.01f)

        val stat2 = stats.getValue("s2")
        assertEquals(2, stat2.totalMarked) // unmarked excluded
        assertEquals(50.0f, stat2.percentage!!, 0.01f)
    }

    @Test
    fun classesNeededFor75_returnsExactConsecutiveCount() {
        val sessions = List(10) { i ->
            AttendanceSession(
                dateIso = LocalDate.of(2026, 1, 1).plusDays(i.toLong()).toString(),
                entries = mapOf("s1" to if (i < 6) AttendanceStatus.PRESENT else AttendanceStatus.ABSENT)
            )
        }
        val stat = AttendanceAnalytics.computeStudentStats(listOf(s1), sessions).single()
        // 6 / 10 = 60%. Need (6 + x) / (10 + x) >= 0.75 => x >= 6
        assertEquals(6, stat.classesNeededFor(75))

        // Already >= 75% => 0 needed
        assertEquals(0, stat.classesNeededFor(50))
        assertEquals(0, stat.classesNeededFor(60))
    }

    @Test
    fun computeOverallPercentage_returnsNullWhenNoData() {
        val daySeries = AttendanceAnalytics.computeDaySeries(emptyList())
        assertTrue(daySeries.isEmpty())
        assertNull(AttendanceAnalytics.computeOverallPercentage(daySeries))
    }

    @Test
    fun computeDaySeries_aggregatesMultiplePeriodSessionsOnSameDate() {
        val sessions = listOf(
            AttendanceSession(
                dateIso = "2026-04-10",
                periodId = "p1",
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT)
            ),
            AttendanceSession(
                dateIso = "2026-04-10",
                periodId = "p2",
                entries = mapOf("s1" to AttendanceStatus.ON_DUTY, "s2" to AttendanceStatus.PRESENT)
            )
        )
        val series = AttendanceAnalytics.computeDaySeries(sessions)
        assertEquals(1, series.size)
        val day = series.single()
        assertEquals(2, day.present)
        assertEquals(1, day.onDuty)
        assertEquals(1, day.absent)
        assertEquals(4, day.totalMarked)
        assertEquals(3, day.attended)
        assertEquals(75.0f, day.percentage!!, 0.01f)
        assertEquals(75.0f, AttendanceAnalytics.computeOverallPercentage(series)!!, 0.01f)
    }

    @Test
    fun computeLoggingStreak_skipsSundays() {
        // 2026-04-13 is Monday; 2026-04-12 is Sunday; 2026-04-11 is Saturday; 2026-04-10 is Friday
        val monday = LocalDate.of(2026, 4, 13)
        val sessions = listOf(
            AttendanceSession("2026-04-13", entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession("2026-04-11", entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession("2026-04-10", entries = mapOf("s1" to AttendanceStatus.PRESENT))
        )
        assertEquals(3, AttendanceAnalytics.computeLoggingStreak(sessions, today = monday))

        // On Sunday before Monday, streak should still see Sat + Fri = 2
        val sunday = LocalDate.of(2026, 4, 12)
        assertEquals(2, AttendanceAnalytics.computeLoggingStreak(sessions, today = sunday))
    }

    @Test
    fun filterSessionsByScope_respectsDateRangesAndIgnoresEmpty() {
        val today = LocalDate.of(2026, 4, 15)
        val sessions = listOf(
            AttendanceSession(today.toString(), entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession(today.minusDays(1).toString(), entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession(today.minusDays(6).toString(), entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession(today.minusDays(10).toString(), entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession(today.minusDays(40).toString(), entries = mapOf("s1" to AttendanceStatus.PRESENT)),
            AttendanceSession(today.toString(), periodId = "empty", entries = emptyMap())
        )
        assertEquals(1, AttendanceAnalytics.filterSessionsByScope(sessions, ExportScope.TODAY, today).size)
        assertEquals(1, AttendanceAnalytics.filterSessionsByScope(sessions, ExportScope.YESTERDAY, today).size)
        assertEquals(3, AttendanceAnalytics.filterSessionsByScope(sessions, ExportScope.LAST_7_DAYS, today).size)
        assertEquals(4, AttendanceAnalytics.filterSessionsByScope(sessions, ExportScope.LAST_30_DAYS, today).size)
        assertEquals(5, AttendanceAnalytics.filterSessionsByScope(sessions, ExportScope.ALL_TIME, today).size)
    }

    @Test
    fun periodTimingHelpers_calculateStateAndProgress() {
        val period = Period(
            label = "P1",
            subject = "Algorithms",
            startMinutes = 9 * 60, // 09:00
            endMinutes = 10 * 60   // 10:00
        )
        assertEquals("09:00", period.startTimeFormatted)
        assertEquals("10:00", period.endTimeFormatted)
        assertEquals(60, period.durationMinutes)

        val before = LocalTime.of(8, 30)
        assertFalse(period.isActiveNow(before))
        assertFalse(period.isCompleted(before))
        assertEquals(0f, period.progress(before), 0.001f)

        val midway = LocalTime.of(9, 30)
        assertTrue(period.isActiveNow(midway))
        assertFalse(period.isCompleted(midway))
        assertEquals(0.5f, period.progress(midway), 0.001f)
        assertEquals(30, period.remainingMinutes(midway))

        val after = LocalTime.of(10, 0)
        assertFalse(period.isActiveNow(after))
        assertTrue(period.isCompleted(after))
        assertEquals(1f, period.progress(after), 0.001f)
        assertEquals(0, period.remainingMinutes(after))

        assertEquals("00:00", Period.formatMinutes(-10))
        assertEquals("23:59", Period.formatMinutes(25 * 60))
    }

    @Test
    fun reportExporter_csvNeutralizesFormulaInjectionAndMatchesTotals() {
        val today = LocalDate.now().toString()
        val sessions = listOf(
            AttendanceSession(
                dateIso = today,
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT)
            )
        )
        val profile = ClassProfile(department = "CSE", section = "A")

        val csv = ReportExporter.buildTextContent(
            format = ExportFormat.CSV,
            scope = ExportScope.ALL_TIME,
            profile = profile,
            students = listOf(s1, s2),
            sessions = sessions
        )
        assertTrue("Formula must be prefixed with single quote", csv.contains("\"'=SUM(1,2) Mal\""))
        assertTrue(csv.contains("\"24CS001\",\"Aarav Kumar\",\"1\",\"0\",\"0\",\"0\",\"0\",\"1\",\"100.0%\""))
        assertTrue(csv.contains("\"24CS002\",\"'=SUM(1,2) Mal\",\"0\",\"0\",\"1\",\"0\",\"0\",\"1\",\"0.0%\""))

        val jsonText = ReportExporter.buildTextContent(
            format = ExportFormat.JSON,
            scope = ExportScope.ALL_TIME,
            profile = profile,
            students = listOf(s1, s2),
            sessions = sessions
        )
        val json = JSONObject(jsonText)
        assertEquals(1, json.getInt("daysLogged"))
        assertEquals(50.0, json.getDouble("averageAttendance"), 0.01)
        assertEquals(2, json.getJSONArray("students").length())

        val md = ReportExporter.buildTextContent(
            format = ExportFormat.MARKDOWN,
            scope = ExportScope.ALL_TIME,
            profile = profile,
            students = listOf(s1, s2),
            sessions = sessions
        )
        assertTrue(md.contains("# AttendX Nova Attendance Report"))
        assertTrue(md.contains("50.0%"))

        val txt = ReportExporter.buildTextContent(
            format = ExportFormat.TXT,
            scope = ExportScope.ALL_TIME,
            profile = profile,
            students = listOf(s1, s2),
            sessions = sessions
        )
        assertTrue(txt.contains("ATTENDX NOVA"))
        assertTrue(txt.contains("Present/OD: 1 | Absent: 1"))
    }
}
