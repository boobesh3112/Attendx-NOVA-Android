package com.attendx.nova.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.data.SwipeGesturePolicy
import com.attendx.nova.data.SwipeStage
import com.attendx.nova.data.TodayScheduleSnapshot
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Student
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Prominent purple-glass Current Period card at the top of the Mark Attendance screen.
 * Always reflects the ACTUAL live timetable status for [snapshot.date], strictly separated
 * from whichever date/period the user has selected for marking attendance.
 */
@Composable
fun CurrentPeriodBannerCard(
    snapshot: TodayScheduleSnapshot,
    selectedDate: LocalDate,
    selectedPeriodId: String,
    selectedPeriodLabel: String,
    onJumpToLivePeriod: (LocalDate, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val current = snapshot.currentItem
    val isLiveClass = snapshot.status == ScheduleDayStatus.IN_CLASS && current != null
    val isBreak = snapshot.status == ScheduleDayStatus.BREAK && current != null
    val isDifferentFromSelection = when {
        selectedDate != snapshot.date -> true
        isLiveClass -> selectedPeriodId != current.period.id
        else -> false
    }

    val badgeColor = when (snapshot.status) {
        ScheduleDayStatus.IN_CLASS -> StatusPresent
        ScheduleDayStatus.BREAK -> StatusLeave
        ScheduleDayStatus.HOLIDAY -> StatusAbsent
        ScheduleDayStatus.NO_TIMETABLE -> ext.textSecondary
        ScheduleDayStatus.BEFORE_CLASS, ScheduleDayStatus.BETWEEN_CLASSES -> ext.accent
        ScheduleDayStatus.AFTER_CLASS -> ext.textSecondary
    }
    val badgeText = when (snapshot.status) {
        ScheduleDayStatus.IN_CLASS -> "LIVE NOW"
        ScheduleDayStatus.BREAK -> "BREAK"
        ScheduleDayStatus.HOLIDAY -> "HOLIDAY"
        ScheduleDayStatus.NO_TIMETABLE -> "NO TIMETABLE"
        ScheduleDayStatus.BEFORE_CLASS -> "UPCOMING"
        ScheduleDayStatus.BETWEEN_CLASSES -> "BETWEEN CLASSES"
        ScheduleDayStatus.AFTER_CLASS -> "DAY ENDED"
    }
    val headerIcon = when (snapshot.status) {
        ScheduleDayStatus.IN_CLASS -> Icons.Rounded.Schedule
        ScheduleDayStatus.BREAK -> Icons.Rounded.Coffee
        ScheduleDayStatus.HOLIDAY -> Icons.Rounded.EventBusy
        ScheduleDayStatus.NO_TIMETABLE -> Icons.Rounded.CalendarToday
        ScheduleDayStatus.AFTER_CLASS -> Icons.Rounded.NightlightRound
        else -> Icons.Rounded.Schedule
    }

    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        ext.accentContainer.copy(alpha = if (ext.isDark) 0.42f else 0.16f),
                        ext.glassSurfaceElevated
                    )
                )
            )
            .border(1.dp, ext.accent.copy(alpha = 0.45f), shape)
            .padding(16.dp)
            .testTag("mark_current_period_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "CURRENT PERIOD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = ext.textSecondary
                    )
                }
                StatusPill(
                    text = badgeText,
                    color = badgeColor,
                    leadingDot = isLiveClass || isBreak
                )
            }

            when (snapshot.status) {
                ScheduleDayStatus.IN_CLASS -> if (current != null) {
                    val p = current.period
                    val pColor = Color(PeriodPalette.toArgbLong(p.colorHex))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(pColor)
                            )
                            Text(
                                text = p.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = pColor
                            )
                            if (p.code.isNotBlank()) {
                                Text(
                                    text = "• ${p.code}",
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = ext.textSecondary
                                )
                            }
                        }
                        Text(
                            text = p.subject,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (p.facultyName.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = ext.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = p.facultyName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Text(
                                text = "${p.startTimeFormatted} – ${p.endTimeFormatted}",
                                style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = ext.textPrimary
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        ProgressBarTrack(progress = current.progress, color = StatusPresent, height = 7.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${(current.progress * 100).roundToInt()}% elapsed",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                            Text(
                                text = "${current.remainingMinutes} min remaining",
                                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = StatusPresent
                            )
                        }
                    }
                }

                ScheduleDayStatus.BREAK -> if (current != null) {
                    val p = current.period
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = p.subject.ifBlank { p.label },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = "${p.startTimeFormatted} – ${p.endTimeFormatted} • ${current.remainingMinutes} min left",
                            style = MonoNumericStyle.copy(fontSize = 12.sp),
                            color = StatusLeave
                        )
                        ProgressBarTrack(progress = current.progress, color = StatusLeave, height = 6.dp)
                        snapshot.nextClassItem?.let { next ->
                            Text(
                                text = "Next: ${next.period.label} • ${next.period.subject} (${next.period.startTimeFormatted})",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                ScheduleDayStatus.HOLIDAY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = snapshot.holiday?.name ?: "Holiday",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = "${snapshot.holiday?.type?.label ?: "Holiday"} • No active class scheduled today",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }

                ScheduleDayStatus.NO_TIMETABLE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "No timetable for ${snapshot.date.format(DateTimeFormatter.ofPattern("EEEE"))}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = "Add classes in Schedule to track live periods. You can still mark Daily Roll Call below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }

                ScheduleDayStatus.BEFORE_CLASS, ScheduleDayStatus.BETWEEN_CLASSES -> {
                    val next = snapshot.nextClassItem
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (snapshot.status == ScheduleDayStatus.BEFORE_CLASS) {
                                "No active class right now"
                            } else {
                                "Between scheduled periods"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.textPrimary
                        )
                        if (next != null) {
                            Text(
                                text = "Next: ${next.period.label} • ${next.period.subject}" +
                                    (if (next.period.code.isNotBlank()) " (${next.period.code})" else "") +
                                    " at ${next.period.startTimeFormatted}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                ScheduleDayStatus.AFTER_CLASS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Classes finished for today",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = "${snapshot.completedClassCount}/${snapshot.totalClassCount} periods completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
            }

            // Explicit distinction between live current period and selected attendance session
            if (isDifferentFromSelection) {
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.55f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val selectedDateText = if (selectedDate == snapshot.date) {
                        "Today"
                    } else {
                        selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                    }
                    Text(
                        text = "Marking: $selectedDateText • $selectedPeriodLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusLeave,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isLiveClass && current != null) {
                        Surface(
                            color = ext.accentContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .height(32.dp)
                                .clickable { onJumpToLivePeriod(snapshot.date, current.period.id) }
                                .testTag("jump_to_live_period_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Jump to Live",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ext.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Swipeable roster card matching Stitch Designs/mark_attendance/code.html:
 * - Drag right -> Present (P)
 * - Drag left  -> Absent (A)
 * - Vertical scroll cancels drag cleanly so LazyColumn scrolling is never hijacked
 * - Honors locked sessions and reduced motion (AnimationMode.OFF suppresses translation)
 * - Keeps all 5 accessible status buttons intact as the primary tap alternative
 */
@Composable
fun SwipeableStudentAttendanceCard(
    student: Student,
    currentStatus: AttendanceStatus,
    attendancePercentage: Float?,
    lowAttendanceThreshold: Int,
    isLocked: Boolean,
    hapticsEnabled: Boolean,
    effectiveAnimationMode: AnimationMode,
    onMarkStatus: (AttendanceStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragDp by remember(student.id) { mutableFloatStateOf(0f) }

    val eval = SwipeGesturePolicy.evaluate(dragDp, isLocked)
    val animatedOffsetDp by animateFloatAsState(
        targetValue = if (effectiveAnimationMode == AnimationMode.OFF) 0f else eval.clampedDp,
        animationSpec = tween(durationMillis = if (dragDp != 0f || effectiveAnimationMode == AnimationMode.OFF) 0 else 160),
        label = "swipe_offset_${student.id}"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            eval.stage == SwipeStage.COMMIT && eval.targetStatus == AttendanceStatus.PRESENT -> StatusPresent
            eval.stage == SwipeStage.COMMIT && eval.targetStatus == AttendanceStatus.ABSENT -> StatusAbsent
            eval.stage == SwipeStage.PREVIEW && eval.targetStatus == AttendanceStatus.PRESENT -> StatusPresent.copy(alpha = 0.65f)
            eval.stage == SwipeStage.PREVIEW && eval.targetStatus == AttendanceStatus.ABSENT -> StatusAbsent.copy(alpha = 0.65f)
            else -> ext.glassBorder
        },
        animationSpec = tween(if (effectiveAnimationMode == AnimationMode.OFF) 0 else 120),
        label = "swipe_border_${student.id}"
    )

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .testTag("student_mark_card_${student.rollNumber}")
    ) {
        // Background Swipe Action Cue
        if (eval.targetStatus != null && eval.stage != SwipeStage.NONE) {
            val isRight = eval.targetStatus == AttendanceStatus.PRESENT
            val cueColor = if (isRight) StatusPresent else StatusAbsent
            val cueText = when {
                isRight && eval.stage == SwipeStage.COMMIT -> "Release → Present"
                isRight -> "Swipe → Present"
                eval.stage == SwipeStage.COMMIT -> "Release → Absent"
                else -> "Swipe → Absent"
            }
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(cueColor.copy(alpha = if (eval.stage == SwipeStage.COMMIT) 0.28f else 0.14f), shape)
                    .padding(horizontal = 18.dp),
                horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isRight) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = cueText,
                    tint = cueColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = cueText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = cueColor
                )
            }
        }

        // Foreground Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(with(density) { animatedOffsetDp.dp.roundToPx() }, 0) }
                .clip(shape)
                .background(ext.glassSurface, shape)
                .border(1.dp, borderColor, shape)
                .pointerInput(isLocked, student.id, hapticsEnabled) {
                    if (isLocked) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDxPx = 0f
                        var totalDyPx = 0f
                        var horizontalLocked = false
                        var cancelled = false
                        var crossedCommit = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Gesture released
                                if (horizontalLocked && !cancelled) {
                                    val finalDxDp = totalDxPx / density.density
                                    val committed = SwipeGesturePolicy.resolveCommit(finalDxDp, isLocked)
                                    if (committed != null) {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onMarkStatus(committed)
                                    }
                                }
                                dragDp = 0f
                                break
                            }
                            val delta = change.positionChange()
                            if (delta.x == 0f && delta.y == 0f) continue
                            totalDxPx += delta.x
                            totalDyPx += delta.y
                            val dxDp = totalDxPx / density.density
                            val dyDp = totalDyPx / density.density

                            if (SwipeGesturePolicy.shouldCancelForVerticalScroll(dxDp, dyDp, horizontalLocked)) {
                                cancelled = true
                                dragDp = 0f
                                break
                            }
                            if (!horizontalLocked && abs(dxDp) > 12f && abs(dxDp) > abs(dyDp) * 1.2f) {
                                horizontalLocked = true
                            }
                            if (horizontalLocked) {
                                change.consume()
                                dragDp = dxDp
                                val nowCommitted = SwipeGesturePolicy.resolveCommit(dxDp, isLocked) != null
                                if (nowCommitted && !crossedCommit) {
                                    crossedCommit = true
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (!nowCommitted) {
                                    crossedCommit = false
                                }
                            }
                        }
                    }
                }
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ext.accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        student.name.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        student.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (student.registerNumber.isNotBlank()) {
                                "${student.rollNumber} • ${student.registerNumber}"
                            } else {
                                student.rollNumber
                            },
                            style = MonoNumericStyle.copy(fontSize = 11.sp),
                            color = ext.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(text = currentStatus.label, color = currentStatus.color)
                    }
                }
                Text(
                    attendancePercentage?.let { "%.0f%%".format(it) } ?: "—",
                    style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = when {
                        attendancePercentage == null -> ext.textSecondary
                        attendancePercentage >= lowAttendanceThreshold -> StatusPresent
                        else -> StatusAbsent
                    }
                )
            }

            if (effectiveAnimationMode == AnimationMode.OFF && eval.targetStatus != null && eval.stage != SwipeStage.NONE) {
                Spacer(Modifier.height(6.dp))
                val label = if (eval.stage == SwipeStage.COMMIT) {
                    "Release to mark ${eval.targetStatus.label}"
                } else {
                    "Swipe further for ${eval.targetStatus.label}"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = eval.targetStatus.color
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val options = listOf(
                    AttendanceStatus.PRESENT to Icons.Rounded.Check,
                    AttendanceStatus.ABSENT to Icons.Rounded.Close,
                    AttendanceStatus.ON_DUTY to Icons.Rounded.WorkOutline,
                    AttendanceStatus.LEAVE to Icons.Rounded.EventBusy,
                    AttendanceStatus.OTHER to Icons.Rounded.MoreHoriz
                )
                options.forEach { (status, icon) ->
                    StatusSegmentButton(
                        status = status,
                        icon = icon,
                        selected = currentStatus == status,
                        enabled = !isLocked,
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onMarkStatus(status)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_${student.rollNumber}_${status.shortCode}")
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusSegmentButton(
    status: AttendanceStatus,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val bg = if (selected) status.color else ext.subtleFill
    val fg = if (selected) Color.White else ext.textSecondary
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, if (selected) status.color else ext.glassBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "Mark ${status.label}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(status.shortCode, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

/**
 * Prominent glowing floating Send Report pill anchored above the bottom dock and keyboard.
 */
@Composable
fun FloatingSendReportButton(
    reportCount: Int,
    effectiveAnimationMode: AnimationMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && effectiveAnimationMode != AnimationMode.OFF) 0.94f else 1f,
        animationSpec = tween(if (effectiveAnimationMode == AnimationMode.OFF) 0 else 110),
        label = "send_report_fab_scale"
    )
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = ext.accent,
                spotColor = ext.accentContainer
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(ext.accentContainer, ext.accent)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .height(52.dp)
            .padding(horizontal = 18.dp)
            .testTag("mark_send_report_fab")
            .semantics { contentDescription = "Open attendance report preview" },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Send Report",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
            if (reportCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$reportCount",
                        style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}
