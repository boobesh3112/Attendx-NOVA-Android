package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.LiveAttendanceSummary
import com.attendx.nova.data.LoggingStreakDetails
import com.attendx.nova.data.MonthlyAttendanceSummary
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.data.TodayScheduleSnapshot
import com.attendx.nova.data.WeeklyAttendanceSummary
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.Period
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusHoliday
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Isolated ticking Live Status Card. Only this composable updates every second,
 * preventing full-screen LazyColumn recompositions.
 */
@Composable
fun LiveStatusCard(
    periods: List<Period>,
    holidays: List<Holiday>,
    onDateChanged: (LocalDate) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowTime = LocalTime.now()
            val d = LocalDate.now()
            if (d != today) {
                today = d
                onDateChanged(d)
            }
        }
    }

    val snapshot = remember(periods, holidays, today, nowTime.hour, nowTime.minute) {
        DashboardMetrics.computeScheduleSnapshot(periods, holidays, today, nowTime)
    }

    val clockFormatter = remember { DateTimeFormatter.ofPattern("hh:mm:ss a") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM dd yyyy") }

    val (pillLabel, pillColor) = when (snapshot.status) {
        ScheduleDayStatus.HOLIDAY -> "Holiday" to StatusHoliday
        ScheduleDayStatus.IN_CLASS -> {
            val cur = snapshot.currentItem
            "${cur?.period?.label ?: "Class"} • ${cur?.remainingMinutes ?: 0}m left" to StatusPresent
        }
        ScheduleDayStatus.BREAK -> {
            val cur = snapshot.currentItem
            "Break • ${cur?.remainingMinutes ?: 0}m left" to StatusLeave
        }
        ScheduleDayStatus.BEFORE_CLASS -> "Before Classes" to ext.accent
        ScheduleDayStatus.BETWEEN_CLASSES -> "Between Classes" to StatusOnDuty
        ScheduleDayStatus.AFTER_CLASS -> "Day Complete" to ext.textSecondary
        ScheduleDayStatus.NO_TIMETABLE -> "No Timetable" to ext.accent
    }

    val detailLine = when (snapshot.status) {
        ScheduleDayStatus.HOLIDAY -> snapshot.holiday?.name ?: "Holiday configured"
        ScheduleDayStatus.IN_CLASS -> snapshot.currentItem?.period?.subject.orEmpty()
        ScheduleDayStatus.BREAK -> snapshot.currentItem?.period?.subject ?: "Short Break"
        ScheduleDayStatus.BEFORE_CLASS -> snapshot.nextClassItem?.let { "Starts ${it.period.startTimeFormatted} • ${it.period.subject}" } ?: "Ready for classes"
        ScheduleDayStatus.BETWEEN_CLASSES -> snapshot.nextClassItem?.let { "Next ${it.period.startTimeFormatted} • ${it.period.subject}" } ?: "Between sessions"
        ScheduleDayStatus.AFTER_CLASS -> "${snapshot.completedClassCount}/${snapshot.totalClassCount} classes finished today"
        ScheduleDayStatus.NO_TIMETABLE -> "Add timetable slots in Schedule tab"
    }

    GlassCard(
        modifier = modifier.testTag("live_status_card"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (snapshot.status) {
                            ScheduleDayStatus.HOLIDAY -> Icons.Rounded.Celebration
                            ScheduleDayStatus.BREAK -> Icons.Rounded.Coffee
                            else -> Icons.Rounded.AccessTime
                        },
                        contentDescription = null,
                        tint = pillColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nowTime.format(clockFormatter),
                        style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = ext.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = today.format(dateFormatter),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            val animMode = LocalAnimationMode.current
            AnimatedContent(
                targetState = Triple(snapshot.status, pillLabel, pillColor),
                transitionSpec = {
                    if (animMode == AnimationMode.OFF) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "live_status_pill"
            ) { (status, label, color) ->
                StatusPill(
                    text = label,
                    color = color,
                    leadingDot = status == ScheduleDayStatus.IN_CLASS || status == ScheduleDayStatus.BREAK
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val animMode = LocalAnimationMode.current
        AnimatedContent(
            targetState = detailLine,
            transitionSpec = {
                if (animMode == AnimationMode.OFF) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else fadeIn(tween(200)) togetherWith fadeOut(tween(140))
            },
            label = "live_status_detail"
        ) { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.labelMedium,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiveAttendanceCard(
    summary: LiveAttendanceSummary,
    thresholdPercent: Int,
    onMarkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val targetProgress = ((summary.percentage ?: 0f) / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 420),
        label = "live_att_progress"
    )
    val color = when {
        summary.percentage == null -> ext.textSecondary
        summary.percentage >= thresholdPercent -> StatusPresent
        summary.percentage >= 60f -> StatusLeave
        else -> StatusAbsent
    }

    GlassCard(
        modifier = modifier.testTag("live_attendance_card"),
        borderColor = if (summary.percentage != null) color.copy(alpha = 0.45f) else ext.glassBorder,
        onClick = onMarkClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.HowToReg, contentDescription = null, tint = if (summary.percentage != null) color else ext.accent, modifier = Modifier.size(18.dp))
                Text("Live Attendance", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            }
            StatusPill(
                text = if (summary.percentage != null) summary.sourceLabel else "No data",
                color = if (summary.percentage != null) color else ext.textSecondary,
                leadingDot = summary.percentage != null
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            AnimatedPercentageText(
                targetPercent = summary.percentage,
                decimals = 1,
                emptyText = "No data",
                style = MonoNumericStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                color = if (summary.percentage != null) ext.textPrimary else ext.textSecondary
            )
            Text(
                text = if (summary.totalMarked > 0) "${summary.attended}/${summary.totalMarked} marked" else "Unmarked today (${summary.rosterSize} in roster)",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }
        Spacer(Modifier.height(8.dp))
        ProgressBarTrack(progress = animatedProgress, color = if (summary.percentage != null) color else ext.subtleFill, height = 8.dp)
        if (summary.totalMarked > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "P ${summary.attended - summary.onDuty} • OD ${summary.onDuty} • A ${summary.absent} • L ${summary.leave} (Formula: (P+OD)/marked)",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WeeklyAttendanceCard(
    summary: WeeklyAttendanceSummary,
    thresholdPercent: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val target = ((summary.averagePercentage ?: 0f) / 100f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 450),
        label = "weekly_progress"
    )
    val color = when {
        summary.averagePercentage == null -> ext.textSecondary
        summary.averagePercentage >= thresholdPercent -> StatusPresent
        summary.averagePercentage >= 60f -> StatusLeave
        else -> StatusAbsent
    }

    GlassCard(
        modifier = modifier.testTag("weekly_attendance_card"),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = StatusOnDuty, modifier = Modifier.size(16.dp))
                Text("Weekly", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
            }
            Text(summary.rangeLabel, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        AnimatedPercentageText(
            targetPercent = summary.averagePercentage,
            decimals = 1,
            emptyText = "No data",
            style = MonoNumericStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = if (summary.averagePercentage != null) ext.textPrimary else ext.textSecondary
        )
        Text(
            text = if (summary.loggedDays > 0) "${summary.loggedDays} day(s) • ${summary.attended}/${summary.totalMarked}" else "No sessions in range",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        ProgressBarTrack(progress = animated, color = if (summary.averagePercentage != null) color else ext.subtleFill, height = 6.dp)
        Spacer(Modifier.height(8.dp))
        // Mini 7-day bar row (sequential rise; distinct muted empty bar when null)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            summary.days.forEachIndexed { idx, d ->
                val pct = d.percentage
                val animatedBarFrac by animateFloatAsState(
                    targetValue = if (pct == null) 0f else (pct / 100f).coerceIn(0.08f, 1f),
                    animationSpec = if (animMode == AnimationMode.OFF) tween(0)
                    else tween(
                        durationMillis = if (animMode == AnimationMode.HIGH) 520 else 360,
                        delayMillis = MotionPolicy.barStaggerMs(idx, animMode),
                        easing = FastOutSlowInEasing
                    ),
                    label = "weekly_mini_bar_$idx"
                )
                val barColor = when {
                    pct == null -> ext.subtleFill
                    pct >= thresholdPercent -> StatusPresent
                    pct >= 60f -> StatusLeave
                    else -> StatusAbsent
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Canvas(modifier = Modifier.width(10.dp).height(28.dp)) {
                        drawRoundRect(color = ext.subtleFill, size = size, cornerRadius = CornerRadius(5f, 5f))
                        if (pct != null && animatedBarFrac > 0.01f) {
                            val h = size.height * animatedBarFrac
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(0f, size.height - h),
                                size = Size(size.width, h),
                                cornerRadius = CornerRadius(5f, 5f)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(d.label.take(1), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = ext.textSecondary)
                }
            }
        }
    }
}

@Composable
fun MonthlyAttendanceCard(
    summary: MonthlyAttendanceSummary,
    thresholdPercent: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val target = ((summary.averagePercentage ?: 0f) / 100f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 450),
        label = "monthly_progress"
    )
    val color = when {
        summary.averagePercentage == null -> ext.textSecondary
        summary.averagePercentage >= thresholdPercent -> StatusPresent
        summary.averagePercentage >= 60f -> StatusLeave
        else -> StatusAbsent
    }

    GlassCard(
        modifier = modifier.testTag("monthly_attendance_card"),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(16.dp))
                Text("Monthly", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
            }
            Text(summary.rangeLabel, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        AnimatedPercentageText(
            targetPercent = summary.averagePercentage,
            decimals = 1,
            emptyText = "No data",
            style = MonoNumericStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = if (summary.averagePercentage != null) ext.textPrimary else ext.textSecondary
        )
        Text(
            text = if (summary.loggedDays > 0) "${summary.monthLabel} • ${summary.loggedDays}d" else "No sessions in ${summary.monthLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        ProgressBarTrack(progress = animated, color = if (summary.averagePercentage != null) color else ext.subtleFill, height = 6.dp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            summary.weeks.forEachIndexed { idx, w ->
                val pct = w.percentage
                val animatedBarFrac by animateFloatAsState(
                    targetValue = if (pct == null) 0f else (pct / 100f).coerceIn(0.08f, 1f),
                    animationSpec = if (animMode == AnimationMode.OFF) tween(0)
                    else tween(
                        durationMillis = if (animMode == AnimationMode.HIGH) 520 else 360,
                        delayMillis = MotionPolicy.barStaggerMs(idx, animMode),
                        easing = FastOutSlowInEasing
                    ),
                    label = "monthly_mini_bar_$idx"
                )
                val barColor = when {
                    pct == null -> ext.subtleFill
                    pct >= thresholdPercent -> StatusPresent
                    pct >= 60f -> StatusLeave
                    else -> StatusAbsent
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Canvas(modifier = Modifier.width(12.dp).height(28.dp)) {
                        drawRoundRect(color = ext.subtleFill, size = size, cornerRadius = CornerRadius(5f, 5f))
                        if (pct != null && animatedBarFrac > 0.01f) {
                            val h = size.height * animatedBarFrac
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(0f, size.height - h),
                                size = Size(size.width, h),
                                cornerRadius = CornerRadius(5f, 5f)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(w.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = ext.textSecondary)
                }
            }
        }
    }
}

@Composable
fun TodayScheduleCard(
    snapshot: TodayScheduleSnapshot,
    onPeriodClick: (Period) -> Unit,
    onOpenTimetable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    GlassCard(modifier = modifier.testTag("today_schedule_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                Text("Today's Schedule", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            }
            if (snapshot.status == ScheduleDayStatus.HOLIDAY) {
                StatusPill(text = "Holiday", color = StatusHoliday)
            } else if (snapshot.totalClassCount > 0) {
                StatusPill(text = "${snapshot.completedClassCount}/${snapshot.totalClassCount} done", color = ext.accent)
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            snapshot.status == ScheduleDayStatus.HOLIDAY -> {
                Text(
                    snapshot.holiday?.name ?: "Holiday today",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusHoliday
                )
                Text(
                    "Regular classes are paused for this holiday.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            snapshot.items.isEmpty() -> {
                Text(
                    "No periods scheduled for today.",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary
                )
                Text(
                    "Add classes or breaks to see your daily timeline here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            else -> {
                snapshot.items.forEachIndexed { idx, item ->
                    val p = item.period
                    if (idx > 0) {
                        HorizontalDivider(
                            color = ext.glassBorder.copy(alpha = 0.35f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    item.isActive && p.isBreak -> StatusLeave.copy(alpha = 0.14f)
                                    item.isActive -> StatusPresent.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { if (!p.isBreak) onPeriodClick(p) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (p.isBreak) "BRK" else p.label.ifBlank { "P${idx + 1}" },
                                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = when {
                                    item.isActive && p.isBreak -> StatusLeave
                                    item.isActive -> StatusPresent
                                    p.isBreak -> StatusLeave.copy(alpha = 0.8f)
                                    item.isCompleted -> ext.textSecondary
                                    else -> ext.accent
                                },
                                modifier = Modifier.width(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.subject,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (item.isCompleted && !item.isActive) ext.textSecondary else ext.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("${p.startTimeFormatted}–${p.endTimeFormatted}")
                                        if (!p.isBreak && p.facultyName.isNotBlank()) append(" • ${p.facultyName}")
                                        if (!p.isBreak && p.room.isNotBlank()) append(" • ${p.room}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = when {
                                item.isActive && p.isBreak -> "BREAK"
                                item.isActive -> "LIVE"
                                item.isCompleted -> "Done"
                                else -> "Next"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                item.isActive && p.isBreak -> StatusLeave
                                item.isActive -> StatusPresent
                                else -> ext.textSecondary
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = onOpenTimetable,
                modifier = Modifier.testTag("open_timetable_cta")
            ) {
                Text("Open Timetable")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun ClassLoggingStreakCard(
    details: LoggingStreakDetails,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val isResumed = rememberIsLifecycleResumed()
    val flameScale = if (animMode != AnimationMode.OFF && isResumed && details.currentStreak > 0) {
        val inf = rememberInfiniteTransition(label = "streak_flame")
        val s by inf.animateFloat(
            initialValue = 1f,
            targetValue = if (animMode == AnimationMode.HIGH) 1.1f else 1.05f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "flame_scale"
        )
        s
    } else 1f

    val milestoneProgress by animateFloatAsState(
        targetValue = details.milestoneProgress,
        animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 420),
        label = "milestone_progress"
    )

    GlassCard(modifier = modifier.testTag("class_logging_streak_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StatusLeave.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (details.currentStreak > 0) StatusLeave else ext.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .scale(flameScale)
                    )
                }
                Column {
                    Text("Class Logging Streak", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Text("Tracks logged session dates, not individual students", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                }
            }
            StatusPill(
                text = "Best ${details.bestStreak}d",
                color = ext.accent,
                icon = Icons.Rounded.EmojiEvents
            )
        }

        Spacer(Modifier.height(12.dp))

        if (details.totalLoggedDays == 0) {
            Text(
                "No attendance sessions logged yet. Save your first roll call to start your streak.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnimatedStatIntText(
                        targetValue = details.currentStreak,
                        style = MonoNumericStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                        color = StatusLeave
                    )
                    Text(
                        text = if (details.currentStreak == 1) "day current" else "days current",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Text(
                    text = "Next milestone: ${details.nextMilestone}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            ProgressBarTrack(progress = milestoneProgress, color = StatusLeave, height = 6.dp)
            Spacer(Modifier.height(12.dp))
            // Recent 7-day dot indicators
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                details.recentDays.forEach { d ->
                    val bg = when {
                        d.isLogged -> StatusPresent.copy(alpha = 0.22f)
                        d.isHoliday || d.isSunday -> StatusHoliday.copy(alpha = 0.14f)
                        else -> ext.subtleFill
                    }
                    val border = when {
                        d.isToday -> ext.accent
                        d.isLogged -> StatusPresent
                        d.isHoliday || d.isSunday -> StatusHoliday.copy(alpha = 0.5f)
                        else -> ext.glassBorder
                    }
                    val txtColor = when {
                        d.isLogged -> StatusPresent
                        d.isHoliday || d.isSunday -> StatusHoliday
                        else -> ext.textSecondary
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(if (d.isToday) 1.5.dp else 1.dp, border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    d.isLogged -> "✓"
                                    d.isHoliday -> "H"
                                    d.isSunday -> "S"
                                    else -> "·"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = txtColor
                            )
                        }
                        Text(d.shortLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (d.isToday) ext.accent else ext.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Sundays (S) & holidays (H) skip neutrally without breaking the streak.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = ext.textSecondary
            )
        }
    }
}
