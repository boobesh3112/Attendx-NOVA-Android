package com.attendx.nova.widget

import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import com.attendx.nova.ui.theme.ThemeMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure-JVM builder that computes all 8 widgets' data using the exact same
 * `AttendanceAnalytics` and `DashboardMetrics` formulas as the main app.
 * Never loads or retains student names, phone numbers, emails, or credentials.
 */
object WidgetSnapshotBuilder {

    private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a")
    private val DATE_FMT = DateTimeFormatter.ofPattern("EEE, MMM d")

    fun build(
        rosterCount: Int,
        periods: List<Period>,
        holidays: List<Holiday>,
        sessions: List<AttendanceSession>,
        preferences: AppPreferences,
        isPinConfigured: Boolean,
        isSessionUnlocked: Boolean,
        date: LocalDate = LocalDate.now(),
        time: LocalTime = LocalTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        updatedAtEpochMs: Long = System.currentTimeMillis()
    ): WidgetDataSnapshot {
        val themeMode = ThemeMode.entries.firstOrNull { it.name == preferences.themeModeName } ?: ThemeMode.DARK
        val schedule = DashboardMetrics.computeScheduleSnapshot(periods, holidays, date, time)

        // Reuse DashboardMetrics.computeLiveAttendance with zero student PII needed
        val dummyRoster = if (rosterCount > 0) List(rosterCount) { idx ->
            Student(id = "_$idx", name = "", rollNumber = "")
        } else emptyList()
        val live = DashboardMetrics.computeLiveAttendance(sessions, dummyRoster, date)
        val todaySessions = sessions.filter { it.dateIso == date.toString() }
        val presentOnly = todaySessions.sumOf { it.presentCount }

        val weekly = DashboardMetrics.computeWeeklySummary(sessions, date, useCalendarWeek = false)
        val monthly = DashboardMetrics.computeMonthlySummary(sessions, date)
        val prevMonthly = DashboardMetrics.computeMonthlySummary(sessions, date.minusMonths(1).withDayOfMonth(1))
        val trendDelta = if (monthly.averagePercentage != null && prevMonthly.averagePercentage != null) {
            monthly.averagePercentage - prevMonthly.averagePercentage
        } else null

        val streak = DashboardMetrics.computeLoggingStreakDetails(sessions, holidays, date)
        val nowMinutes = time.hour * 60 + time.minute

        val currentItem = schedule.currentItem?.let { item ->
            toPeriodSummary(item.period, item.isActive, item.isCompleted, item.remainingMinutes, item.progress)
        }
        val nextClass = schedule.nextClassItem?.let { item ->
            toPeriodSummary(item.period, item.isActive, item.isCompleted, item.remainingMinutes, item.progress)
        }
        val periodSummaries = schedule.items.map { item ->
            toPeriodSummary(item.period, item.isActive, item.isCompleted, item.remainingMinutes, item.progress)
        }

        val minutesUntilNext = nextClass?.let { (it.startMinutes - nowMinutes).coerceAtLeast(0) }
        val nextTransitionEpochMs = computeNextTransitionEpochMs(schedule.items.map { it.period }, schedule.status, date, nowMinutes, zoneId)

        // Determine quick-mark status strictly from saved session state (never modifies data!)
        val targetPeriodId = currentItem?.takeIf { !it.isBreak }?.id
            ?: nextClass?.id
            ?: "daily"
        val targetPeriodLabel = currentItem?.takeIf { !it.isBreak }?.let { "${it.label} • ${it.subject}" }
            ?: nextClass?.let { "Next: ${it.label}" }
            ?: "Daily Roll Call"

        val matchingSession = todaySessions.firstOrNull { it.periodId == targetPeriodId }
            ?: todaySessions.firstOrNull { it.periodId == "daily" }

        val quickMarkStatus = when {
            schedule.status == ScheduleDayStatus.HOLIDAY -> QuickMarkStatus.HOLIDAY
            rosterCount == 0 -> QuickMarkStatus.NO_ROSTER
            matchingSession != null && matchingSession.isLocked -> QuickMarkStatus.LOCKED
            matchingSession != null && matchingSession.markedCount > 0 -> QuickMarkStatus.SAVED
            todaySessions.any { it.isLocked } && targetPeriodId == "daily" -> QuickMarkStatus.LOCKED
            else -> QuickMarkStatus.PENDING
        }

        val motivational = resolveMotivationalMessage(
            currentStreak = streak.currentStreak,
            bestStreak = streak.bestStreak,
            totalLogged = streak.totalLoggedDays
        )

        return WidgetDataSnapshot(
            dateIso = date.toString(),
            dateLabel = date.format(DATE_FMT),
            updatedAtLabel = time.format(TIME_FMT),
            updatedAtEpochMs = updatedAtEpochMs,
            appThemeMode = themeMode,
            accentName = preferences.accentName,
            lowAttendanceThreshold = preferences.lowAttendanceThreshold,
            isPinConfigured = isPinConfigured,
            isSessionUnlocked = isSessionUnlocked,
            rosterSize = rosterCount,
            livePercentage = live.percentage,
            livePresent = presentOnly,
            liveAbsent = live.absent,
            liveOnDuty = live.onDuty,
            liveLeave = live.leave,
            liveTotalMarked = live.totalMarked,
            liveSessionCount = live.sessionCount,
            liveSourceLabel = live.sourceLabel,
            scheduleStatus = schedule.status,
            holidayName = schedule.holiday?.name.orEmpty(),
            currentPeriod = currentItem,
            nextClass = nextClass,
            todayPeriods = periodSummaries,
            completedClassCount = schedule.completedClassCount,
            totalClassCount = schedule.totalClassCount,
            minutesUntilNextClass = minutesUntilNext,
            nextTransitionEpochMs = nextTransitionEpochMs,
            quickMarkStatus = quickMarkStatus,
            quickMarkTargetPeriodId = targetPeriodId,
            quickMarkPeriodLabel = targetPeriodLabel,
            quickMarkSavedCount = matchingSession?.markedCount ?: 0,
            weeklyPercentage = weekly.averagePercentage,
            weeklyAttended = weekly.attended,
            weeklyTotalMarked = weekly.totalMarked,
            weeklyLoggedDays = weekly.loggedDays,
            weeklyDays = weekly.days.map { b ->
                WidgetDayBar(
                    label = b.label,
                    dateIso = b.date.toString(),
                    percentage = b.percentage,
                    attended = b.attended,
                    totalMarked = b.totalMarked,
                    isToday = b.date == date
                )
            },
            monthLabel = monthly.monthLabel,
            monthlyPercentage = monthly.averagePercentage,
            previousMonthPercentage = prevMonthly.averagePercentage,
            monthlyTrendDelta = trendDelta,
            monthlyAttended = monthly.attended,
            monthlyTotalMarked = monthly.totalMarked,
            monthlyLoggedDays = monthly.loggedDays,
            monthlyWeeks = monthly.weeks.map { w ->
                WidgetWeekBar(
                    label = w.label,
                    percentage = w.percentage,
                    attended = w.attended,
                    totalMarked = w.totalMarked
                )
            },
            currentStreak = streak.currentStreak,
            bestStreak = streak.bestStreak,
            totalLoggedDays = streak.totalLoggedDays,
            nextMilestone = streak.nextMilestone,
            milestoneProgress = streak.milestoneProgress,
            streakDots = streak.recentDays.map { d ->
                WidgetStreakDot(
                    label = d.shortLabel,
                    isLogged = d.isLogged,
                    isHoliday = d.isHoliday,
                    isSunday = d.isSunday,
                    isToday = d.isToday
                )
            },
            motivationalMessage = motivational
        )
    }

    /**
     * Computes the next relevant schedule boundary (class start, class end, or midnight)
     * so an inexact AlarmManager trigger refreshes widgets smoothly without polling loops.
     */
    fun computeNextTransitionEpochMs(
        todayPeriods: List<Period>,
        status: ScheduleDayStatus,
        date: LocalDate,
        nowMinutes: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val nextMinuteOfDay = if (status == ScheduleDayStatus.HOLIDAY || status == ScheduleDayStatus.NO_TIMETABLE || status == ScheduleDayStatus.AFTER_CLASS) {
            null
        } else {
            todayPeriods
                .flatMap { listOf(it.startMinutes, it.endMinutes) }
                .filter { it > nowMinutes }
                .minOrNull()
        }

        val targetDateTime = if (nextMinuteOfDay != null && nextMinuteOfDay < 24 * 60) {
            LocalDateTime.of(date, LocalTime.of(nextMinuteOfDay / 60, nextMinuteOfDay % 60, 5))
        } else {
            // Next local midnight rollover
            LocalDateTime.of(date.plusDays(1), LocalTime.of(0, 1))
        }
        return targetDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    fun formatDurationMinutes(minutes: Int): String = when {
        minutes <= 0 -> "Now"
        minutes < 60 -> "${minutes}m"
        else -> {
            val h = minutes / 60
            val m = minutes % 60
            if (m == 0) "${h}h" else "${h}h ${m}m"
        }
    }

    fun formatPercent(value: Float?): String = value?.let { "${"%.0f".format(it)}%" } ?: "—"

    fun resolveAttendanceStatusLabel(percentage: Float?, threshold: Int): String = when {
        percentage == null -> "No data yet"
        percentage >= threshold -> "On Track"
        percentage >= (threshold - 15).coerceAtLeast(40) -> "Needs Attention"
        else -> "Below Goal"
    }

    fun resolveMotivationalMessage(currentStreak: Int, bestStreak: Int, totalLogged: Int): String = when {
        totalLogged == 0 -> "Log your first session to start a streak"
        currentStreak == 0 -> "Ready to start a fresh streak today"
        currentStreak >= bestStreak && currentStreak >= 7 -> "New personal best! Keep the momentum"
        currentStreak >= 14 -> "Two+ weeks consistent — outstanding!"
        currentStreak >= 7 -> "A full week strong — keep it up!"
        currentStreak >= 3 -> "Building great daily habits"
        else -> "Nice start — come back tomorrow"
    }

    private fun toPeriodSummary(
        p: Period,
        isActive: Boolean,
        isCompleted: Boolean,
        remainingMinutes: Int,
        progress: Float
    ): WidgetPeriodSummary = WidgetPeriodSummary(
        id = p.id,
        label = p.label,
        subject = p.subject,
        facultyName = p.facultyName,
        room = p.room,
        startTimeFormatted = p.startTimeFormatted,
        endTimeFormatted = p.endTimeFormatted,
        startMinutes = p.startMinutes,
        endMinutes = p.endMinutes,
        isBreak = p.isBreak,
        isActive = isActive,
        isCompleted = isCompleted,
        remainingMinutes = remainingMinutes,
        progress = progress
    )
}
