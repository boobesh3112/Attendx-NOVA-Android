package com.attendx.nova

import com.attendx.nova.data.AttendanceReportBuilder
import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.RosterFilter
import com.attendx.nova.data.RosterSortMode
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.data.SwipeGesturePolicy
import com.attendx.nova.data.SwipeStage
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import com.attendx.nova.model.StudentAttendanceStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Pure-JVM tests for Mark Attendance upgrades using strictly anonymized fixtures.
 */
class MarkAttendanceFeaturesTest {

    private val anonymizedRoster = listOf(
        Student(id = "s1", name = "Student Delta", rollNumber = "25XX010", registerNumber = "REG2026010"),
        Student(id = "s2", name = "Student Alpha", rollNumber = "25XX002", registerNumber = "REG2026002"),
        Student(id = "s3", name = "Student Charlie", rollNumber = "25XX008", registerNumber = "REG2026008"),
        Student(id = "s4", name = "Student Bravo", rollNumber = "25XX001", registerNumber = "REG2026001"),
        Student(id = "s5", name = "Student Echo", rollNumber = "25XX012", registerNumber = "REG2026012"),
        Student(id = "s6", name = "Student Foxtrot", rollNumber = "25XX015", registerNumber = "REG2026015")
    )

    @Test
    fun currentPeriodSnapshot_handlesLiveClassBreakHolidayAndMissingTimetable() {
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        val periods = listOf(
            Period(id = "p1", dayOfWeek = 1, label = "Period 1", subject = "Algorithms", code = "CS101", facultyName = "Faculty One", startMinutes = 9 * 60, endMinutes = 10 * 60),
            Period(id = "brk", dayOfWeek = 1, label = "Short Break", subject = "Tea Break", startMinutes = 10 * 60, endMinutes = 10 * 60 + 15, isBreak = true),
            Period(id = "p2", dayOfWeek = 1, label = "Period 2", subject = "Databases", code = "CS102", facultyName = "Faculty Two", startMinutes = 10 * 60 + 15, endMinutes = 11 * 60 + 15)
        )

        val liveSnap = DashboardMetrics.computeScheduleSnapshot(periods, emptyList(), monday, LocalTime.of(9, 30))
        assertEquals(ScheduleDayStatus.IN_CLASS, liveSnap.status)
        assertEquals("p1", liveSnap.currentItem?.period?.id)
        assertEquals(30, liveSnap.currentItem?.remainingMinutes)
        assertEquals(0.5f, liveSnap.currentItem?.progress ?: 0f, 0.01f)

        val breakSnap = DashboardMetrics.computeScheduleSnapshot(periods, emptyList(), monday, LocalTime.of(10, 5))
        assertEquals(ScheduleDayStatus.BREAK, breakSnap.status)
        assertEquals("brk", breakSnap.currentItem?.period?.id)
        assertEquals("p2", breakSnap.nextClassItem?.period?.id)

        val holidaySnap = DashboardMetrics.computeScheduleSnapshot(
            periods,
            listOf(Holiday(dateIso = monday.toString(), name = "Campus Day", type = HolidayType.CAMPUS)),
            monday,
            LocalTime.of(9, 30)
        )
        assertEquals(ScheduleDayStatus.HOLIDAY, holidaySnap.status)
        assertNull(holidaySnap.currentItem)

        val emptySnap = DashboardMetrics.computeScheduleSnapshot(periods, emptyList(), monday.plusDays(1), LocalTime.of(9, 30))
        assertEquals(ScheduleDayStatus.NO_TIMETABLE, emptySnap.status)
        assertNull(emptySnap.currentItem)
    }

    @Test
    fun searchFilterCounts_supportRegisterNumberAndPreserveEntries() {
        val entries = mapOf(
            "s1" to AttendanceStatus.PRESENT,
            "s2" to AttendanceStatus.ABSENT,
            "s3" to AttendanceStatus.ON_DUTY,
            "s4" to AttendanceStatus.LEAVE,
            "s5" to AttendanceStatus.OTHER
            // s6 intentionally UNMARKED
        )
        val snapshotBefore = entries.toMap()

        val regMatch = AttendanceReportBuilder.filterAndSortRoster(
            students = anonymizedRoster,
            entries = entries,
            statsMap = emptyMap(),
            query = " reg2026008 ",
            filter = RosterFilter.ALL,
            sortMode = RosterSortMode.ROLL_ASC
        )
        assertEquals(listOf("s3"), regMatch.students.map { it.id })
        assertEquals(6, regMatch.counts[RosterFilter.ALL])
        assertEquals(1, regMatch.counts[RosterFilter.PRESENT])
        assertEquals(1, regMatch.counts[RosterFilter.ABSENT])
        assertEquals(1, regMatch.counts[RosterFilter.ON_DUTY])
        assertEquals(1, regMatch.counts[RosterFilter.LEAVE])
        assertEquals(1, regMatch.counts[RosterFilter.OTHER])
        assertEquals(1, regMatch.counts[RosterFilter.UNMARKED])

        val noMatch = AttendanceReportBuilder.filterAndSortRoster(
            students = anonymizedRoster,
            entries = entries,
            statsMap = emptyMap(),
            query = "DOES-NOT-EXIST",
            filter = RosterFilter.PRESENT,
            sortMode = RosterSortMode.NAME_ASC
        )
        assertTrue(noMatch.students.isEmpty())
        assertEquals(snapshotBefore, entries)
    }

    @Test
    fun sortModes_areStableAndHandleNaturalRollNumbers() {
        val stats = mapOf(
            "s1" to StudentAttendanceStat(anonymizedRoster[0], 9, 0, 1, 0, 0, 10), // 90%
            "s2" to StudentAttendanceStat(anonymizedRoster[1], 5, 0, 5, 0, 0, 10), // 50%
            "s3" to StudentAttendanceStat(anonymizedRoster[2], 9, 0, 1, 0, 0, 10)  // 90% tie with s1
        )
        val rollAsc = AttendanceReportBuilder.filterAndSortRoster(
            anonymizedRoster, emptyMap(), stats, "", RosterFilter.ALL, RosterSortMode.ROLL_ASC
        ).students.map { it.rollNumber }
        assertEquals(listOf("25XX001", "25XX002", "25XX008", "25XX010", "25XX012", "25XX015"), rollAsc)

        val rollDesc = AttendanceReportBuilder.filterAndSortRoster(
            anonymizedRoster, emptyMap(), stats, "", RosterFilter.ALL, RosterSortMode.ROLL_DESC
        ).students.map { it.rollNumber }
        assertEquals(listOf("25XX015", "25XX012", "25XX010", "25XX008", "25XX002", "25XX001"), rollDesc)

        val nameAsc = AttendanceReportBuilder.filterAndSortRoster(
            anonymizedRoster, emptyMap(), stats, "", RosterFilter.ALL, RosterSortMode.NAME_ASC
        ).students.map { it.name }
        assertEquals(
            listOf("Student Alpha", "Student Bravo", "Student Charlie", "Student Delta", "Student Echo", "Student Foxtrot"),
            nameAsc
        )

        val nameDesc = AttendanceReportBuilder.filterAndSortRoster(
            anonymizedRoster, emptyMap(), stats, "", RosterFilter.ALL, RosterSortMode.NAME_DESC
        ).students.map { it.name }
        assertEquals(nameAsc.reversed(), nameDesc)

        // Rate DESC tie-breaks equal 90% students stably by natural roll order (s3 25XX008 before s1 25XX010)
        val rateDesc = AttendanceReportBuilder.filterAndSortRoster(
            anonymizedRoster, emptyMap(), stats, "", RosterFilter.ALL, RosterSortMode.RATE_DESC
        ).students.take(3).map { it.id }
        assertEquals(listOf("s3", "s1", "s2"), rateDesc)
    }

    @Test
    fun swipeGesturePolicy_enforcesThresholdsScrollCancellationAndLockGuard() {
        // Right -> Present
        val rightPreview = SwipeGesturePolicy.evaluate(32f, isLocked = false)
        assertEquals(SwipeStage.PREVIEW, rightPreview.stage)
        assertEquals(AttendanceStatus.PRESENT, rightPreview.targetStatus)
        assertNull(SwipeGesturePolicy.resolveCommit(32f, isLocked = false))

        val rightCommit = SwipeGesturePolicy.evaluate(72f, isLocked = false)
        assertEquals(SwipeStage.COMMIT, rightCommit.stage)
        assertEquals(AttendanceStatus.PRESENT, SwipeGesturePolicy.resolveCommit(72f, isLocked = false))

        // Left -> Absent
        val leftPreview = SwipeGesturePolicy.evaluate(-30f, isLocked = false)
        assertEquals(SwipeStage.PREVIEW, leftPreview.stage)
        assertEquals(AttendanceStatus.ABSENT, leftPreview.targetStatus)
        assertNull(SwipeGesturePolicy.resolveCommit(-30f, isLocked = false))

        assertEquals(AttendanceStatus.ABSENT, SwipeGesturePolicy.resolveCommit(-64f, isLocked = false))

        // Locked session always blocks swipe preview and commit
        val lockedEval = SwipeGesturePolicy.evaluate(90f, isLocked = true)
        assertEquals(SwipeStage.NONE, lockedEval.stage)
        assertNull(lockedEval.targetStatus)
        assertNull(SwipeGesturePolicy.resolveCommit(90f, isLocked = true))
        assertNull(SwipeGesturePolicy.resolveCommit(-90f, isLocked = true))

        // Vertical scroll cancels before horizontal lock; does not cancel after horizontal lock
        assertTrue(SwipeGesturePolicy.shouldCancelForVerticalScroll(totalDxDp = 4f, totalDyDp = 18f, alreadyLockedHorizontal = false))
        assertFalse(SwipeGesturePolicy.shouldCancelForVerticalScroll(totalDxDp = 4f, totalDyDp = 18f, alreadyLockedHorizontal = true))
        assertFalse(SwipeGesturePolicy.shouldCancelForVerticalScroll(totalDxDp = 24f, totalDyDp = 10f, alreadyLockedHorizontal = false))
    }

    @Test
    fun reportBuilder_matchesExactTemplateGreetingDatesAndExcludesUnmarked() {
        val today = LocalDate.of(2026, 12, 24)
        val students = listOf(
            Student(id = "a", name = "Student Alpha", rollNumber = "R002"),
            Student(id = "b", name = "Student Bravo", rollNumber = "R001"),
            Student(id = "c", name = "Student Charlie", rollNumber = "R003"),
            Student(id = "d", name = "Student Delta", rollNumber = "R004") // UNMARKED
        )
        val entries = mapOf(
            "a" to AttendanceStatus.ABSENT,
            "b" to AttendanceStatus.ABSENT,
            "c" to AttendanceStatus.ON_DUTY
        )

        val payload = AttendanceReportBuilder.buildAttendanceReportPayload(
            selectedDate = today,
            today = today,
            nowTime = LocalTime.of(14, 15),
            periodLabel = "Period 3 • Math",
            students = students,
            entries = entries,
            tutorName = "",
            hasUnsavedDraft = true,
            isLocked = false
        )
        val expected = """
            Good Afternoon Sir/Ma'am,

            Today's absentees:

            1. Student Bravo (R001)
            2. Student Alpha (R002)

            On Duty:

            1. Student Charlie (R003)

            Thank You
        """.trimIndent()
        assertEquals(expected, payload.message)
        assertTrue(payload.hasUnsavedDraft)
        assertFalse(payload.isLocked)
        assertEquals(2, payload.absentCount)
        assertEquals(1, payload.onDutyCount)
        assertEquals(1, payload.unmarkedCount)

        // Past date avoids "Today's absentees" and includes formatted date
        val past = today.minusDays(2)
        val pastPayload = AttendanceReportBuilder.buildAttendanceReportPayload(
            selectedDate = past,
            today = today,
            nowTime = LocalTime.of(9, 0),
            periodLabel = "Daily Roll Call",
            students = students,
            entries = emptyMap(),
            tutorName = "Dr. Nair",
            hasUnsavedDraft = false,
            isLocked = true
        )
        assertTrue(pastPayload.message.startsWith("Good Morning Dr. Nair,"))
        assertFalse(pastPayload.message.contains("Today's absentees"))
        assertTrue(pastPayload.message.contains("Absentees on Tue, Dec 22, 2026:"))
        assertTrue(pastPayload.message.contains("None"))
        assertEquals(0, pastPayload.absentCount)
        assertEquals(4, pastPayload.unmarkedCount)
        assertTrue(pastPayload.isLocked)

        // Evening greeting + blank roll fallback
        val eveningPayload = AttendanceReportBuilder.buildAttendanceReportPayload(
            selectedDate = today.plusDays(1),
            today = today,
            nowTime = LocalTime.of(19, 30),
            periodLabel = "Daily Roll Call",
            students = listOf(Student(id = "x", name = "", rollNumber = "")),
            entries = mapOf("x" to AttendanceStatus.ABSENT),
            tutorName = "Anita Ma'am",
            hasUnsavedDraft = false,
            isLocked = false
        )
        assertTrue(eveningPayload.message.startsWith("Good Evening Ma'am,"))
        assertTrue(eveningPayload.message.contains("1. Unnamed Student\n"))
        assertFalse(eveningPayload.message.contains("()"))
    }

    @Test
    fun deliveryTargets_validateContactsAndEncodeUrlsSafely() {
        val sampleBody = "Good Afternoon Sir/Ma'am,\n\nToday's absentees:\n\n1. Student A & B (R01) #1 100%"
        val validWa = AttendanceReportBuilder.buildWhatsAppTarget("+91 98765-43210", sampleBody)
        assertNull(validWa.error)
        assertNull(validWa.warning)
        assertEquals("919876543210", validWa.normalizedDigits)
        val waUri = requireNotNull(validWa.uriString)
        assertTrue(waUri.startsWith("https://wa.me/919876543210?text="))
        assertTrue(waUri.contains("%0A"))
        assertTrue(waUri.contains("%20"))
        assertTrue(waUri.contains("%26"))
        assertTrue(waUri.contains("%23"))
        assertTrue(waUri.contains("%25"))

        val missingPrefixWa = AttendanceReportBuilder.buildWhatsAppTarget("9876543210", sampleBody)
        assertNull(missingPrefixWa.error)
        assertNotNull(missingPrefixWa.warning)

        assertNotNull(AttendanceReportBuilder.buildWhatsAppTarget("", sampleBody).error)
        assertNotNull(AttendanceReportBuilder.buildWhatsAppTarget("abc123", sampleBody).error)

        val subject = AttendanceReportBuilder.buildEmailSubject(LocalDate.of(2026, 12, 24), "Period 2 • Physics")
        assertTrue(subject.contains("Thu, Dec 24, 2026"))
        assertTrue(subject.contains("Period 2 • Physics"))

        val validMail = AttendanceReportBuilder.buildMailtoTarget("tutor@example.edu", subject, sampleBody)
        assertNull(validMail.error)
        val mailUri = requireNotNull(validMail.uriString)
        assertTrue(mailUri.startsWith("mailto:tutor@example.edu?subject="))
        assertTrue(mailUri.contains("&body="))
        assertTrue(mailUri.contains("%0A"))

        assertNotNull(AttendanceReportBuilder.buildMailtoTarget("", subject, sampleBody).error)
        assertNotNull(AttendanceReportBuilder.buildMailtoTarget("not-an-email", subject, sampleBody).error)
    }
}
