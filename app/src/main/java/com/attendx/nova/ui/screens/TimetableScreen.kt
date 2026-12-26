package com.attendx.nova.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.model.Period
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.blurScrollReveal
import com.attendx.nova.ui.components.novaPressFeedback
import com.attendx.nova.ui.components.rememberNovaInteractionSource
import com.attendx.nova.ui.components.rememberRevealRegistry
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun TimetableScreen(
    state: AttendXUiState,
    onUpsertPeriod: (Period) -> String?,
    onDeletePeriod: (String) -> Unit,
    onOpenFaculty: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val reveal = rememberRevealRegistry("timetable_screen")
    val today = remember { LocalDate.now() }
    val nowTime = remember { LocalTime.now() }
    var selectedDay by remember { mutableIntStateOf(today.dayOfWeek.value.coerceIn(1, 6)) }
    var showAddForm by remember { mutableStateOf(false) }
    var editingPeriod by remember { mutableStateOf<Period?>(null) }

    val dayPeriods = remember(state.periods, selectedDay) {
        state.periods.filter { it.dayOfWeek == selectedDay }.sortedBy { it.startMinutes }
    }
    val classCount = dayPeriods.count { !it.isBreak }
    val breakCount = dayPeriods.count { it.isBreak }

    val days = listOf(
        DayOfWeek.MONDAY.value to "Mon",
        DayOfWeek.TUESDAY.value to "Tue",
        DayOfWeek.WEDNESDAY.value to "Wed",
        DayOfWeek.THURSDAY.value to "Thu",
        DayOfWeek.FRIDAY.value to "Fri",
        DayOfWeek.SATURDAY.value to "Sat"
    )

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "tt_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .blurScrollReveal("tt_header", 0, reveal),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Timetable", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                    Text("$classCount Periods • $breakCount Breaks", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenFaculty) {
                        Icon(Icons.Rounded.School, contentDescription = "Open Faculty Directory", tint = ext.accent)
                    }
                    PrimaryPillButton(
                        text = "Add",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddForm = true },
                        modifier = Modifier.testTag("add_period_button")
                    )
                }
            }
        }

        // Day selector strip
        item(key = "tt_day_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .blurScrollReveal("tt_day_strip", 1, reveal),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { (value, label) ->
                    val selected = selectedDay == value
                    val isToday = value == today.dayOfWeek.value
                    val dayInteraction = rememberNovaInteractionSource()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .novaPressFeedback(
                                interactionSource = dayInteraction,
                                pressedScale = 0.94f,
                                glowColor = ext.accent,
                                playHapticOnPress = true
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) ext.accentContainer else ext.glassSurface)
                            .border(
                                1.dp,
                                when {
                                    selected -> ext.accent
                                    isToday -> ext.accent.copy(alpha = 0.5f)
                                    else -> ext.glassBorder
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = dayInteraction,
                                indication = null
                            ) { selectedDay = value },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else ext.textPrimary
                        )
                        if (isToday) {
                            Text(
                                "Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (selected) Color.White.copy(alpha = 0.85f) else ext.accent
                            )
                        }
                    }
                }
            }
        }

        if (dayPeriods.isEmpty()) {
            item(key = "tt_empty_$selectedDay") {
                Box(modifier = Modifier.blurScrollReveal("tt_empty_$selectedDay", 2, reveal)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No periods scheduled",
                        message = "Add periods or breaks for this day to enable live current-class tracking on your dashboard.",
                        actionLabel = "Add Period",
                        onAction = { showAddForm = true }
                    )
                }
            }
        } else {
            items(dayPeriods, key = { it.id }) { period ->
                val isTodaySelected = selectedDay == today.dayOfWeek.value
                val isLive = isTodaySelected && !period.isBreak && period.isActiveNow(nowTime)
                val isDone = isTodaySelected && !period.isBreak && period.isCompleted(nowTime)
                val periodIdx = dayPeriods.indexOf(period).coerceAtLeast(0)

                if (period.isBreak) {
                    GlassCard(
                        cornerRadius = 14.dp,
                        containerColor = ext.subtleFill,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        onClick = { editingPeriod = period },
                        modifier = Modifier.blurScrollReveal("tt_period_${period.id}", periodIdx + 2, reveal)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Coffee, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(16.dp))
                                Text("${period.subject} • ${period.durationMinutes} min", style = MaterialTheme.typography.labelMedium, color = ext.textPrimary)
                            }
                            Text(
                                "${period.startTimeFormatted} – ${period.endTimeFormatted}",
                                style = MonoNumericStyle.copy(fontSize = 12.sp),
                                color = ext.textSecondary
                            )
                        }
                    }
                } else {
                    val periodColor = Color(PeriodPalette.toArgbLong(period.colorHex))
                    GlassCard(
                        borderColor = if (isLive) periodColor else periodColor.copy(alpha = 0.35f),
                        containerColor = if (isLive) ext.glassSurfaceElevated else ext.glassSurface,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.blurScrollReveal("tt_period_${period.id}", periodIdx + 2, reveal)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(periodColor)
                                )
                                StatusPill(text = period.label, color = periodColor)
                                Text(
                                    "${period.startTimeFormatted} – ${period.endTimeFormatted}",
                                    style = MonoNumericStyle.copy(fontSize = 12.sp),
                                    color = ext.textSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                when {
                                    isLive -> StatusPill(text = "LIVE • ${period.remainingMinutes(nowTime)}m", color = StatusPresent, leadingDot = true)
                                    isDone -> StatusPill(text = "Completed", color = ext.textSecondary)
                                    isTodaySelected -> StatusPill(text = "Upcoming", color = periodColor)
                                }
                                IconButton(onClick = { editingPeriod = period }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit period", tint = ext.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                period.subject,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (period.code.isNotBlank()) {
                                Text(period.code, style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = periodColor)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(14.dp))
                                Text(period.facultyName.ifBlank { "Faculty TBD" }, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                            }
                            if (period.room.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.MeetingRoom, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(14.dp))
                                    Text(period.room, style = MonoNumericStyle.copy(fontSize = 11.sp), color = ext.textSecondary)
                                }
                            }
                        }
                        if (isLive) {
                            Spacer(Modifier.height(10.dp))
                            ProgressBarTrack(progress = period.progress(nowTime), color = StatusPresent)
                        }
                    }
                }
            }
        }
    }

    if (showAddForm || editingPeriod != null) {
        PeriodFormSheet(
            defaultDayOfWeek = selectedDay,
            existing = editingPeriod,
            facultyList = state.faculty,
            onDismiss = {
                showAddForm = false
                editingPeriod = null
            },
            onOpenFacultyDirectory = {
                showAddForm = false
                editingPeriod = null
                onOpenFaculty()
            },
            onSave = { p ->
                val err = onUpsertPeriod(p)
                if (err == null) {
                    showAddForm = false
                    editingPeriod = null
                }
                err
            },
            onDelete = { id ->
                onDeletePeriod(id)
                editingPeriod = null
            }
        )
    }
}
