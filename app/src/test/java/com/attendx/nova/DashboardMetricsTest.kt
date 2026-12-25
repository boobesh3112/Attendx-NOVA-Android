package com.attendx.nova

import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class DashboardMetricsTest {

    private val monday = LocalDate.of(2026, 3, 2) // Monday

    private val samplePeriods = listOf(
        Period(id = "p2", dayOfWeek = 1, label = "P2", subject = "OS", facultyName = "Dr. B", startMinutes = 600, endMinutes = 650),
        Period(id = "b1", dayOfWeek = 1, label = "BRK", subject = "Short Break", startMinutes = 590, endMinutes = 600, isBreak = true),
        Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "DBMS", facultyName = "Dr. A", startMinutes = 540, endMinutes = 590)
    )

    @Test
    fun scheduleSnapshot_ordersChronologicallyWithBreaksAndStates() {
        val before = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday, LocalTime.of(8, 30))
        assertEquals(ScheduleDayStatus.BEFORE_CLASS, before.status)
        assertEquals(listOf("p1", "b1", "p2"), before.items.map { it.period.id })
        assertEquals("p1", before.nextClassItem?.period?.id)
        assertEquals(0, before.completedClassCount)
        assertEquals(2, before.totalClassCount)

        val duringClass = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday, LocalTime.of(9, 10))
        assertEquals(ScheduleDayStatus.IN_CLASS, duringClass.status)
        assertEquals("p1", duringClass.currentItem?.period?.id)
        assertEquals(40, duringClass.currentItem?.remainingMinutes)

        val duringBreak = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday, LocalTime.of(9, 55))
        assertEquals(ScheduleDayStatus.BREAK, duringBreak.status)
        assertEquals("b1", duringBreak.currentItem?.period?.id)
        assertEquals(1, duringBreak.completedClassCount)

        val after = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday, LocalTime.of(11, 30))
        assertEquals(ScheduleDayStatus.AFTER_CLASS, after.status)
        assertEquals(2, after.completedClassCount)
        assertEquals(0, after.remainingClassCount)
    }

    @Test
    fun scheduleSnapshot_neverShowsActiveClassOnHolidayAndHandlesEmpty() {
        val holiday = Holiday(id = "h1", dateIso = monday.toString(), name = "Campus Day", type = HolidayType.CAMPUS)
        val onHoliday = DashboardMetrics.computeScheduleSnapshot(samplePeriods, listOf(holiday), monday, LocalTime.of(9, 10))
        assertEquals(ScheduleDayStatus.HOLIDAY, onHoliday.status)
        assertNull(onHoliday.currentItem)
        assertTrue(onHoliday.items.none { it.isActive })

        val tuesdayEmpty = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday.plusDays(1), LocalTime.of(9, 10))
        assertEquals(ScheduleDayStatus.NO_TIMETABLE, tuesdayEmpty.status)
        assertTrue(tuesdayEmpty.items.isEmpty())
    }

    @Test
    fun scheduleSnapshot_rollsOverAcrossMidnight() {
        val lateMonday = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday, LocalTime.of(23, 59))
        assertEquals(ScheduleDayStatus.AFTER_CLASS, lateMonday.status)

        val earlyTuesday = DashboardMetrics.computeScheduleSnapshot(samplePeriods, emptyList(), monday.plusDays(1), LocalTime.of(0, 1))
        assertEquals(ScheduleDayStatus.NO_TIMETABLE, earlyTuesday.status)
    }

    @Test
    fun weeklySummary_distinguishesNoDataFromZeroPercent() {
        val empty = DashboardMetrics.computeWeeklySummary(emptyList(), monday)
        assertNull(empty.averagePercentage)
        assertEquals(0, empty.loggedDays)
        assertEquals(7, empty.days.size)
        assertTrue(empty.days.all { it.percentage == null })

        val allAbsent = listOf(
            AttendanceSession(
                dateIso = monday.toString(),
                periodId = "daily",
                entries = mapOf("s1" to AttendanceStatus.ABSENT, "s2" to AttendanceStatus.ABSENT)
            )
        )
        val zero = DashboardMetrics.computeWeeklySummary(allAbsent, monday, useCalendarWeek = true)
        assertNotNull(zero.averagePercentage)
        assertEquals(0f, zero.averagePercentage!!, 0.001f)
        assertEquals(1, zero.loggedDays)
        assertEquals(monday, zero.startDate)
        assertEquals(monday.plusDays(6), zero.endDate)
    }

    @Test
    fun monthlySummary_bucketsWeeksAndHandlesPartialData() {
        val sessions = listOf(
            AttendanceSession(
                dateIso = "2026-03-02",
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ON_DUTY)
            ),
            AttendanceSession(
                dateIso = "2026-03-16",
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT)
            )
        )
        val monthly = DashboardMetrics.computeMonthlySummary(sessions, LocalDate.of(2026, 3, 20))
        assertEquals(YearMonth.of(2026, 3), monthly.yearMonth)
        assertEquals(LocalDate.of(2026, 3, 1), monthly.startDate)
        assertEquals(LocalDate.of(2026, 3, 31), monthly.endDate)
        assertEquals(2, monthly.loggedDays)
        // Attended = 3 (P+OD+P), total = 4 => 75%
        assertEquals(75f, monthly.averagePercentage!!, 0.001f)
        assertTrue(monthly.weeks.size >= 5)
        assertTrue(monthly.weeks.any { it.percentage == null })
    }

    @Test
    fun liveAttendance_aggregatesMultiplePeriodsAndExcludesUnmarked() {
        val students = listOf(
            Student(id = "s1", name = "A", rollNumber = "R1"),
            Student(id = "s2", name = "B", rollNumber = "R2")
        )
        val sessions = listOf(
            AttendanceSession(
                dateIso = monday.toString(),
                periodId = "p1",
                entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.UNMARKED)
            ),
            AttendanceSession(
                dateIso = monday.toString(),
                periodId = "p2",
                entries = mapOf("s1" to AttendanceStatus.ON_DUTY, "s2" to AttendanceStatus.ABSENT)
            )
        )
        val live = DashboardMetrics.computeLiveAttendance(sessions, students, monday)
        assertEquals(2, live.sessionCount)
        assertEquals(2, live.attended)
        assertEquals(1, live.absent)
        assertEquals(3, live.totalMarked)
        assertEquals((2f / 3f) * 100f, live.percentage!!, 0.01f)
        assertEquals("2 sessions aggregated", live.sourceLabel)
    }

    @Test
    fun loggingStreak_skipsSundaysAndHolidaysAndTracksBest() {
        // Empty
        val empty = DashboardMetrics.computeLoggingStreakDetails(emptyList(), emptyList(), monday)
        assertEquals(0, empty.currentStreak)
        assertEquals(0, empty.bestStreak)
        assertEquals(7, empty.recentDays.size)

        // Historical 4-day streak (Feb 23..Feb 26), missed Feb 27, then Feb 28 (Sat) + skip Mar 1 (Sun) + Mar 2 (holiday) + Mar 3 (Tue)
        val holiday = Holiday(id = "h", dateIso = "2026-03-02", name = "Holiday")
        val sessions = listOf(
            "2026-02-23", "2026-02-24", "2026-02-25", "2026-02-26",
            "2026-02-28", "2026-03-03"
        ).map { iso ->
            AttendanceSession(dateIso = iso, entries = mapOf("s1" to AttendanceStatus.PRESENT))
        }
        val details = DashboardMetrics.computeLoggingStreakDetails(sessions, listOf(holiday), LocalDate.of(2026, 3, 3))
        assertEquals(2, details.currentStreak)
        assertEquals(4, details.bestStreak)
        assertEquals(6, details.totalLoggedDays)
        assertEquals(3, details.nextMilestone)
        assertTrue(details.recentDays.any { it.isHoliday && it.date == LocalDate.of(2026, 3, 2) })
        assertTrue(details.recentDays.any { it.isSunday && it.date == LocalDate.of(2026, 3, 1) })
        assertFalse(details.recentDays.first { it.date == LocalDate.of(2026, 3, 3) }.isHoliday)
    }
}
