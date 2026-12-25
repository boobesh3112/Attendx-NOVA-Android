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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.attendx.nova.model.Period
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { (value, label) ->
                    val selected = selectedDay == value
                    val isToday = value == today.dayOfWeek.value
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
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
                            .clickable { selectedDay = value },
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
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No periods scheduled",
                    message = "Add periods or breaks for this day to enable live current-class tracking on your dashboard.",
                    actionLabel = "Add Period",
                    onAction = { showAddForm = true }
                )
            }
        } else {
            items(dayPeriods, key = { it.id }) { period ->
                val isTodaySelected = selectedDay == today.dayOfWeek.value
                val isLive = isTodaySelected && !period.isBreak && period.isActiveNow(nowTime)
                val isDone = isTodaySelected && !period.isBreak && period.isCompleted(nowTime)

                if (period.isBreak) {
                    GlassCard(
                        cornerRadius = 14.dp,
                        containerColor = ext.subtleFill,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        onClick = { editingPeriod = period }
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
                    GlassCard(
                        borderColor = if (isLive) ext.accent else ext.glassBorder,
                        containerColor = if (isLive) ext.glassSurfaceElevated else ext.glassSurface,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(text = period.label, color = ext.accent)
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
                                    isTodaySelected -> StatusPill(text = "Upcoming", color = ext.accent)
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
                                Text(period.code, style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = ext.accent)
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
        PeriodFormDialog(
            dayOfWeek = selectedDay,
            existing = editingPeriod,
            onDismiss = {
                showAddForm = false
                editingPeriod = null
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

@Composable
private fun PeriodFormDialog(
    dayOfWeek: Int,
    existing: Period?,
    onDismiss: () -> Unit,
    onSave: (Period) -> String?,
    onDelete: (String) -> Unit
) {
    var label by remember { mutableStateOf(existing?.label ?: "P1") }
    var subject by remember { mutableStateOf(existing?.subject ?: "") }
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var faculty by remember { mutableStateOf(existing?.facultyName ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }
    var startStr by remember { mutableStateOf(existing?.startTimeFormatted ?: "09:00") }
    var endStr by remember { mutableStateOf(existing?.endTimeFormatted ?: "09:50") }
    var isBreak by remember { mutableStateOf(existing?.isBreak ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parseMinutes(text: String): Int? {
        val parts = text.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Period" else "Edit Period") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (error != null) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isBreak, onCheckedChange = { isBreak = it })
                    Text("This is a break slot")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(0.4f))
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text(if (isBreak) "Break Name *" else "Subject *") }, singleLine = true, modifier = Modifier.weight(0.6f))
                }
                if (!isBreak) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(0.4f))
                        OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    OutlinedTextField(value = faculty, onValueChange = { faculty = it }, label = { Text("Faculty Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startStr, onValueChange = { startStr = it }, label = { Text("Start (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endStr, onValueChange = { endStr = it }, label = { Text("End (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete period", tint = StatusAbsent)
                    }
                }
                Button(onClick = {
                    val sMin = parseMinutes(startStr)
                    val eMin = parseMinutes(endStr)
                    if (sMin == null || eMin == null) {
                        error = "Use 24-hour HH:MM format (e.g. 09:30)."
                        return@Button
                    }
                    val p = existing?.copy(
                        label = label.trim().ifBlank { if (isBreak) "BRK" else "P" },
                        subject = subject.trim(),
                        code = code.trim(),
                        facultyName = faculty.trim(),
                        room = room.trim(),
                        startMinutes = sMin,
                        endMinutes = eMin,
                        isBreak = isBreak
                    ) ?: Period(
                        dayOfWeek = dayOfWeek,
                        label = label.trim().ifBlank { if (isBreak) "BRK" else "P" },
                        subject = subject.trim(),
                        code = code.trim(),
                        facultyName = faculty.trim(),
                        room = room.trim(),
                        startMinutes = sMin,
                        endMinutes = eMin,
                        isBreak = isBreak
                    )
                    error = onSave(p)
                }) { Text("Save") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
