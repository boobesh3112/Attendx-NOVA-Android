package com.attendx.nova.data

import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.DayAttendancePoint
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Student
import com.attendx.nova.model.StudentAttendanceStat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

object AttendanceAnalytics {

    fun filterSessionsByScope(
        sessions: List<AttendanceSession>,
        scope: ExportScope,
        today: LocalDate = LocalDate.now()
    ): List<AttendanceSession> {
        val valid = sessions.filter { it.markedCount > 0 }
        return when (scope) {
            ExportScope.TODAY -> valid.filter { parseDate(it.dateIso) == today }
            ExportScope.YESTERDAY -> valid.filter { parseDate(it.dateIso) == today.minusDays(1) }
            ExportScope.THIS_WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                valid.filter { val d = parseDate(it.dateIso); d != null && !d.isBefore(start) && !d.isAfter(today) }
            }
            ExportScope.LAST_7_DAYS -> {
                val start = today.minusDays(6)
                valid.filter { val d = parseDate(it.dateIso); d != null && !d.isBefore(start) && !d.isAfter(today) }
            }
            ExportScope.THIS_MONTH -> valid.filter {
                val d = parseDate(it.dateIso)
                d != null && d.year == today.year && d.month == today.month
            }
            ExportScope.LAST_30_DAYS -> {
                val start = today.minusDays(29)
                valid.filter { val d = parseDate(it.dateIso); d != null && !d.isBefore(start) && !d.isAfter(today) }
            }
            ExportScope.ALL_TIME -> valid
        }.sortedBy { it.dateIso }
    }

    fun computeStudentStats(
        students: List<Student>,
        sessions: List<AttendanceSession>
    ): List<StudentAttendanceStat> {
        val activeSessions = sessions.filter { it.markedCount > 0 }
        return students.map { student ->
            var p = 0
            var od = 0
            var a = 0
            var l = 0
            var o = 0
            activeSessions.forEach { session ->
                when (session.entries[student.id]) {
                    AttendanceStatus.PRESENT -> p++
                    AttendanceStatus.ON_DUTY -> od++
                    AttendanceStatus.ABSENT -> a++
                    AttendanceStatus.LEAVE -> l++
                    AttendanceStatus.OTHER -> o++
                    else -> Unit
                }
            }
            StudentAttendanceStat(
                student = student,
                presentSessions = p,
                onDutySessions = od,
                absentSessions = a,
                leaveSessions = l,
                otherSessions = o,
                totalMarked = p + od + a + l + o
            )
        }
    }

    fun computeDaySeries(sessions: List<AttendanceSession>): List<DayAttendancePoint> {
        val byDate = sessions
            .filter { it.markedCount > 0 }
            .groupBy { it.dateIso }
        return byDate.mapNotNull { (iso, daySessions) ->
            val date = parseDate(iso) ?: return@mapNotNull null
            var p = 0
            var od = 0
            var a = 0
            var l = 0
            var o = 0
            daySessions.forEach { s ->
                p += s.presentCount
                od += s.onDutyCount
                a += s.absentCount
                l += s.leaveCount
                o += s.otherCount
            }
            DayAttendancePoint(
                date = date,
                present = p,
                onDuty = od,
                absent = a,
                leave = l,
                other = o,
                totalMarked = p + od + a + l + o
            )
        }.sortedBy { it.date }
    }

    fun computeOverallPercentage(daySeries: List<DayAttendancePoint>): Float? {
        val total = daySeries.sumOf { it.totalMarked }
        if (total == 0) return null
        val attended = daySeries.sumOf { it.attended }
        return (attended.toFloat() / total.toFloat()) * 100f
    }

    fun computeLoggingStreak(sessions: List<AttendanceSession>, today: LocalDate = LocalDate.now()): Int {
        val loggedDates = sessions
            .filter { it.markedCount > 0 }
            .mapNotNull { parseDate(it.dateIso) }
            .toSet()
        if (loggedDates.isEmpty()) return 0
        var streak = 0
        var cursor = today
        // Skip Sunday when counting consecutive class days
        if (cursor !in loggedDates && cursor.dayOfWeek == DayOfWeek.SUNDAY) {
            cursor = cursor.minusDays(1)
        } else if (cursor !in loggedDates && loggedDates.contains(cursor.minusDays(1))) {
            cursor = cursor.minusDays(1)
        }
        while (true) {
            if (cursor.dayOfWeek == DayOfWeek.SUNDAY) {
                cursor = cursor.minusDays(1)
                continue
            }
            if (cursor in loggedDates) {
                streak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }

    fun parseDate(iso: String): LocalDate? = try {
        LocalDate.parse(iso)
    } catch (_: Exception) {
        null
    }
}
