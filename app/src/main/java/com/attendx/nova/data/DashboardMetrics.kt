package com.attendx.nova.data

import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.DayAttendancePoint
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class ScheduleDayStatus {
    HOLIDAY,
    NO_TIMETABLE,
    BEFORE_CLASS,
    IN_CLASS,
    BREAK,
    BETWEEN_CLASSES,
    AFTER_CLASS
}

data class SchedulePeriodItem(
    val period: Period,
    val isActive: Boolean,
    val isCompleted: Boolean,
    val remainingMinutes: Int,
    val progress: Float
)

data class TodayScheduleSnapshot(
    val date: LocalDate,
    val status: ScheduleDayStatus,
    val holiday: Holiday?,
    val items: List<SchedulePeriodItem>,
    val currentItem: SchedulePeriodItem?,
    val nextClassItem: SchedulePeriodItem?,
    val completedClassCount: Int,
    val totalClassCount: Int
) {
    val remainingClassCount: Int get() = (totalClassCount - completedClassCount).coerceAtLeast(0)
}

data class DayBarBucket(
    val date: LocalDate,
    val label: String,
    val percentage: Float?, // null = no data (distinct from 0f!)
    val attended: Int,
    val totalMarked: Int
)

data class WeeklyAttendanceSummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val averagePercentage: Float?, // null = no data
    val attended: Int,
    val totalMarked: Int,
    val loggedDays: Int,
    val days: List<DayBarBucket>
) {
    val rangeLabel: String
        get() {
            val fmt = DateTimeFormatter.ofPattern("MMM d")
            return "${startDate.format(fmt)} – ${endDate.format(fmt)}"
        }
}

data class WeekBreakdownBucket(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val percentage: Float?,
    val attended: Int,
    val totalMarked: Int
)

data class MonthlyAttendanceSummary(
    val yearMonth: YearMonth,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val averagePercentage: Float?, // null = no data
    val attended: Int,
    val totalMarked: Int,
    val loggedDays: Int,
    val weeks: List<WeekBreakdownBucket>
) {
    val monthLabel: String
        get() = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    val rangeLabel: String
        get() {
            val fmt = DateTimeFormatter.ofPattern("MMM d")
            return "${startDate.format(fmt)} – ${endDate.format(fmt)}"
        }
}

data class LiveAttendanceSummary(
    val date: LocalDate,
    val percentage: Float?, // null = no attendance marked today
    val attended: Int,
    val absent: Int,
    val onDuty: Int,
    val leave: Int,
    val other: Int,
    val totalMarked: Int,
    val rosterSize: Int,
    val sessionCount: Int,
    val sourceLabel: String // e.g. "Daily session" or "2 period sessions" or "No records marked"
)

data class RecentDayIndicator(
    val date: LocalDate,
    val shortLabel: String,
    val isLogged: Boolean,
    val isHoliday: Boolean,
    val isSunday: Boolean,
    val isToday: Boolean
)

data class LoggingStreakDetails(
    val currentStreak: Int,
    val bestStreak: Int,
    val totalLoggedDays: Int,
    val nextMilestone: Int,
    val previousMilestone: Int,
    val recentDays: List<RecentDayIndicator>,
    val ruleSummary: String = "Class Logging Streak counts consecutive logged dates; Sundays and configured holidays are skipped without breaking the streak."
) {
    val milestoneProgress: Float
        get() {
            val span = (nextMilestone - previousMilestone).coerceAtLeast(1)
            return ((currentStreak - previousMilestone).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
}

/**
 * Pure-JVM dashboard metric calculations sharing AttendanceAnalytics formula:
 * attended = PRESENT + ON_DUTY; denominator = PRESENT + ABSENT + ON_DUTY + LEAVE + OTHER;
 * UNMARKED excluded. Accepts injectable LocalDate/LocalTime for deterministic testing.
 */
object DashboardMetrics {

    private val MILESTONES = listOf(3, 7, 14, 30, 60, 100, 180, 365)

    fun computeScheduleSnapshot(
        periods: List<Period>,
        holidays: List<Holiday>,
        date: LocalDate,
        time: LocalTime
    ): TodayScheduleSnapshot {
        val holiday = holidays.firstOrNull { it.dateIso == date.toString() }
        val sortedToday = periods
            .filter { it.dayOfWeek == date.dayOfWeek.value }
            .sortedWith(compareBy({ it.startMinutes }, { it.endMinutes }))

        val items = sortedToday.map { p ->
            SchedulePeriodItem(
                period = p,
                isActive = p.isActiveNow(time),
                isCompleted = p.isCompleted(time),
                remainingMinutes = p.remainingMinutes(time),
                progress = p.progress(time)
            )
        }

        val classItems = items.filter { !it.period.isBreak }
        val totalClasses = classItems.size
        val completedClasses = classItems.count { it.isCompleted }

        // Never surface an active class on a configured holiday.
        if (holiday != null) {
            return TodayScheduleSnapshot(
                date = date,
                status = ScheduleDayStatus.HOLIDAY,
                holiday = holiday,
                items = items.map { it.copy(isActive = false) },
                currentItem = null,
                nextClassItem = null,
                completedClassCount = 0,
                totalClassCount = totalClasses
            )
        }

        if (classItems.isEmpty()) {
            return TodayScheduleSnapshot(
                date = date,
                status = ScheduleDayStatus.NO_TIMETABLE,
                holiday = null,
                items = items.map { it.copy(isActive = false) },
                currentItem = null,
                nextClassItem = null,
                completedClassCount = 0,
                totalClassCount = 0
            )
        }

        val activeClassItem = classItems.firstOrNull { it.isActive }
        val activeBreakItem = items.firstOrNull { it.isActive && it.period.isBreak }
        val nowMinutes = time.hour * 60 + time.minute
        val nextClass = classItems.firstOrNull { it.period.startMinutes > nowMinutes }
        val firstClassStart = classItems.minOf { it.period.startMinutes }
        val lastClassEnd = classItems.maxOf { it.period.endMinutes }

        // Active class wins over any overlapping break; once the final scheduled class ends,
        // report AFTER_CLASS even if a trailing break block exists in the timetable.
        val (status, currentItem) = when {
            activeClassItem != null -> ScheduleDayStatus.IN_CLASS to activeClassItem
            nowMinutes >= lastClassEnd -> ScheduleDayStatus.AFTER_CLASS to null
            activeBreakItem != null -> ScheduleDayStatus.BREAK to activeBreakItem
            nowMinutes < firstClassStart -> ScheduleDayStatus.BEFORE_CLASS to null
            else -> ScheduleDayStatus.BETWEEN_CLASSES to null
        }

        return TodayScheduleSnapshot(
            date = date,
            status = status,
            holiday = null,
            items = items,
            currentItem = currentItem,
            nextClassItem = nextClass,
            completedClassCount = completedClasses,
            totalClassCount = totalClasses
        )
    }

    /**
     * Weekly summary for Monday..Sunday containing [today] (or rolling 7 days when [useCalendarWeek] is false).
     * Distinct null percentage indicates no data rather than 0%.
     */
    fun computeWeeklySummary(
        sessions: List<AttendanceSession>,
        today: LocalDate,
        useCalendarWeek: Boolean = false
    ): WeeklyAttendanceSummary {
        val start = if (useCalendarWeek) {
            today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        } else {
            today.minusDays(6)
        }
        val end = if (useCalendarWeek) start.plusDays(6) else today
        val daySeriesByDate = AttendanceAnalytics.computeDaySeries(sessions).associateBy { it.date }
        val dayFmt = DateTimeFormatter.ofPattern("EEE")

        val buckets = generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(end) }
            .map { d ->
                val point = daySeriesByDate[d]
                DayBarBucket(
                    date = d,
                    label = d.format(dayFmt).take(2),
                    percentage = point?.percentage,
                    attended = point?.attended ?: 0,
                    totalMarked = point?.totalMarked ?: 0
                )
            }.toList()

        val activePoints = buckets.mapNotNull { daySeriesByDate[it.date] }
        val total = activePoints.sumOf { it.totalMarked }
        val attended = activePoints.sumOf { it.attended }
        return WeeklyAttendanceSummary(
            startDate = start,
            endDate = end,
            averagePercentage = if (total == 0) null else (attended.toFloat() / total.toFloat()) * 100f,
            attended = attended,
            totalMarked = total,
            loggedDays = activePoints.size,
            days = buckets
        )
    }

    /**
     * Monthly summary for the calendar month of [today], broken into week buckets (W1..W5).
     */
    fun computeMonthlySummary(
        sessions: List<AttendanceSession>,
        today: LocalDate
    ): MonthlyAttendanceSummary {
        val ym = YearMonth.from(today)
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        val monthPoints = AttendanceAnalytics.computeDaySeries(sessions)
            .filter { !it.date.isBefore(start) && !it.date.isAfter(end) }

        val weeks = mutableListOf<WeekBreakdownBucket>()
        var cursor = start
        var weekIndex = 1
        while (!cursor.isAfter(end)) {
            val wEnd = minOf(cursor.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), end)
            val wPoints = monthPoints.filter { !it.date.isBefore(cursor) && !it.date.isAfter(wEnd) }
            val total = wPoints.sumOf { it.totalMarked }
            val attended = wPoints.sumOf { it.attended }
            weeks += WeekBreakdownBucket(
                label = "W$weekIndex",
                startDate = cursor,
                endDate = wEnd,
                percentage = if (total == 0) null else (attended.toFloat() / total.toFloat()) * 100f,
                attended = attended,
                totalMarked = total
            )
            cursor = wEnd.plusDays(1)
            weekIndex++
        }

        val total = monthPoints.sumOf { it.totalMarked }
        val attended = monthPoints.sumOf { it.attended }
        return MonthlyAttendanceSummary(
            yearMonth = ym,
            startDate = start,
            endDate = end,
            averagePercentage = if (total == 0) null else (attended.toFloat() / total.toFloat()) * 100f,
            attended = attended,
            totalMarked = total,
            loggedDays = monthPoints.size,
            weeks = weeks
        )
    }

    /**
     * Computes live attendance for [date] by aggregating all marked sessions on that date.
     * Shared with AttendanceAnalytics.computeDaySeries so multi-period logs stay consistent.
     */
    fun computeLiveAttendance(
        sessions: List<AttendanceSession>,
        students: List<Student>,
        date: LocalDate
    ): LiveAttendanceSummary {
        val daySessions = sessions.filter { it.dateIso == date.toString() && it.markedCount > 0 }
        val point: DayAttendancePoint? = AttendanceAnalytics.computeDaySeries(daySessions).firstOrNull()
        val label = when {
            daySessions.isEmpty() -> "No records marked today"
            daySessions.size == 1 && daySessions.first().periodId == "daily" -> "Daily roll call"
            daySessions.size == 1 -> "1 period logged"
            else -> "${daySessions.size} sessions aggregated"
        }
        return LiveAttendanceSummary(
            date = date,
            percentage = point?.percentage,
            attended = point?.attended ?: 0,
            absent = point?.absent ?: 0,
            onDuty = point?.onDuty ?: 0,
            leave = point?.leave ?: 0,
            other = point?.other ?: 0,
            totalMarked = point?.totalMarked ?: 0,
            rosterSize = students.size,
            sessionCount = daySessions.size,
            sourceLabel = label
        )
    }

    /**
     * Class Logging Streak (session-level, NOT per-student).
     * Sundays and configured holidays are treated as non-working skip days:
     * they neither extend nor break an active streak.
     */
    fun computeLoggingStreakDetails(
        sessions: List<AttendanceSession>,
        holidays: List<Holiday>,
        today: LocalDate
    ): LoggingStreakDetails {
        val loggedDates = sessions
            .filter { it.markedCount > 0 }
            .mapNotNull { AttendanceAnalytics.parseDate(it.dateIso) }
            .toSortedSet()
        val holidayDates = holidays
            .mapNotNull { AttendanceAnalytics.parseDate(it.dateIso) }
            .toSet()

        fun isSkipDay(d: LocalDate): Boolean = d.dayOfWeek == DayOfWeek.SUNDAY || d in holidayDates

        // Current streak (allow today to still be unlogged if previous working day is logged)
        var current = 0
        if (loggedDates.isNotEmpty()) {
            var cursor = today
            if (cursor !in loggedDates) {
                while (cursor !in loggedDates && isSkipDay(cursor) && cursor.isAfter(loggedDates.first())) {
                    cursor = cursor.minusDays(1)
                }
                if (cursor !in loggedDates) {
                    val prev = cursor.minusDays(1)
                    cursor = prev
                }
            }
            val earliest = loggedDates.first()
            while (!cursor.isBefore(earliest)) {
                if (cursor in loggedDates) {
                    current++
                    cursor = cursor.minusDays(1)
                } else if (isSkipDay(cursor)) {
                    cursor = cursor.minusDays(1)
                } else {
                    break
                }
            }
        }

        // Best historical streak across all logged dates using the exact same skip rule
        var best = 0
        if (loggedDates.isNotEmpty()) {
            val start = loggedDates.first()
            val end = maxOf(loggedDates.last(), today)
            var running = 0
            var d = start
            while (!d.isAfter(end)) {
                when {
                    d in loggedDates -> {
                        running++
                        if (running > best) best = running
                    }
                    isSkipDay(d) -> Unit // neutral skip day
                    else -> running = 0
                }
                d = d.plusDays(1)
            }
        }

        val nextMilestone = MILESTONES.firstOrNull { it > current } ?: ((current / 30 + 1) * 30)
        val prevMilestone = MILESTONES.lastOrNull { it <= current } ?: 0
        val dayFmt = DateTimeFormatter.ofPattern("EEE")
        val recent = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            RecentDayIndicator(
                date = d,
                shortLabel = d.format(dayFmt).take(2),
                isLogged = d in loggedDates,
                isHoliday = d in holidayDates,
                isSunday = d.dayOfWeek == DayOfWeek.SUNDAY,
                isToday = offset == 0
            )
        }

        return LoggingStreakDetails(
            currentStreak = current,
            bestStreak = best,
            totalLoggedDays = loggedDates.size,
            nextMilestone = nextMilestone,
            previousMilestone = prevMilestone,
            recentDays = recent
        )
    }
}
