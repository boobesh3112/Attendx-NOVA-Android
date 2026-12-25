package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun MarkAttendanceScreen(
    state: AttendXUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onMarkStudent: (String, AttendanceStatus) -> Unit,
    onMarkAll: (AttendanceStatus) -> Unit,
    onSaveSession: (Boolean) -> Unit,
    onUnlockSession: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenExport: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val haptic = LocalHapticFeedback.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf("Roll ↑") }
    var confirmBulkStatus by remember { mutableStateOf<AttendanceStatus?>(null) }

    val dayPeriods = remember(state.periods, state.selectedDate) {
        state.periods
            .filter { !it.isBreak && it.dayOfWeek == state.selectedDate.dayOfWeek.value }
            .sortedBy { it.startMinutes }
    }
    val selectedPeriodLabel = remember(state.selectedPeriodId, dayPeriods) {
        if (state.selectedPeriodId == "daily") "Daily Roll Call"
        else dayPeriods.firstOrNull { it.id == state.selectedPeriodId }?.let { "${it.label} • ${it.subject}" }
            ?: "Period Session"
    }

    val entries = state.effectiveMarkEntries
    val isLocked = state.activeSession.isLocked
    val studentStatsMap = remember(state.students, state.sessions) {
        AttendanceAnalytics.computeStudentStats(state.students, state.sessions).associateBy { it.student.id }
    }

    val presentCount = state.students.count { entries[it.id] == AttendanceStatus.PRESENT }
    val absentCount = state.students.count { entries[it.id] == AttendanceStatus.ABSENT }
    val onDutyCount = state.students.count { entries[it.id] == AttendanceStatus.ON_DUTY }
    val markedCount = state.students.count { (entries[it.id] ?: AttendanceStatus.UNMARKED) != AttendanceStatus.UNMARKED }

    val filteredStudents = remember(state.students, search, filter, sortMode, entries, studentStatsMap) {
        val base = state.students.filter { student ->
            val matchesQuery = search.isBlank() ||
                student.name.contains(search, ignoreCase = true) ||
                student.rollNumber.contains(search, ignoreCase = true)
            val status = entries[student.id] ?: AttendanceStatus.UNMARKED
            val matchesFilter = when (filter) {
                "Unmarked" -> status == AttendanceStatus.UNMARKED
                "Present" -> status == AttendanceStatus.PRESENT
                "Absent" -> status == AttendanceStatus.ABSENT
                "On Duty" -> status == AttendanceStatus.ON_DUTY
                "Leave" -> status == AttendanceStatus.LEAVE
                "Other" -> status == AttendanceStatus.OTHER
                else -> true
            }
            matchesQuery && matchesFilter
        }
        when (sortMode) {
            "Name" -> base.sortedBy { it.name.lowercase() }
            "Rate ↓" -> base.sortedByDescending { studentStatsMap[it.id]?.percentage ?: -1f }
            else -> base.sortedBy { it.rollNumber }
        }
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Header with Save / Lock CTA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mark Attendance", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                    Text(
                        state.selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenExport,
                        modifier = Modifier.testTag("mark_quick_export_button")
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = "Quick export report",
                            tint = ext.textPrimary
                        )
                    }
                    if (isLocked) {
                        PrimaryPillButton(
                            text = "Unlock",
                            icon = Icons.Rounded.LockOpen,
                            containerColor = StatusLeave,
                            contentColor = Color(0xFF2B1300),
                            onClick = onUnlockSession,
                            modifier = Modifier.testTag("unlock_attendance_button")
                        )
                    } else {
                        PrimaryPillButton(
                            text = "Save",
                            icon = Icons.Rounded.Lock,
                            enabled = state.students.isNotEmpty(),
                            onClick = { onSaveSession(true) },
                            modifier = Modifier.testTag("save_lock_attendance_button")
                        )
                    }
                }
            }
        }

        // Date Switcher Card
        item {
            GlassCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectDate(state.selectedDate.minusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day", tint = ext.textPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (state.selectedDate == LocalDate.now()) "Today" else state.selectedDate.format(DateTimeFormatter.ofPattern("EEE, dd MMM")),
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary
                        )
                        Text(
                            "${state.profile.classLabel} • $selectedPeriodLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onSelectDate(state.selectedDate.plusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day", tint = ext.textPrimary)
                    }
                }
            }
        }

        // Optional Period Selector
        if (dayPeriods.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedPeriodId == "daily",
                        onClick = { onSelectPeriod("daily") },
                        label = { Text("Daily Roll Call") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.accentContainer,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("period_chip_daily")
                    )
                    dayPeriods.forEach { period ->
                        FilterChip(
                            selected = state.selectedPeriodId == period.id,
                            onClick = { onSelectPeriod(period.id) },
                            label = { Text("${period.label}: ${period.subject.take(12)}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.accentContainer,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Status Banner (Draft / Locked)
        item {
            val bannerColor = when {
                isLocked -> StatusPresent
                state.hasUnsavedDraft -> StatusLeave
                else -> ext.accent
            }
            val bannerText = when {
                isLocked -> "Locked record • Tap Unlock to make changes"
                state.hasUnsavedDraft -> "Unsaved changes • Tap Save to lock record"
                else -> "Ready to mark attendance for ${state.students.size} students"
            }
            GlassCard(
                borderColor = bannerColor.copy(alpha = 0.45f),
                containerColor = bannerColor.copy(alpha = 0.12f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (isLocked) Icons.Rounded.Lock else Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = bannerColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(bannerText, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                    }
                    if (!isLocked && state.hasUnsavedDraft) {
                        TextButton(onClick = { onSaveSession(false) }) {
                            Text("Save Draft", color = bannerColor)
                        }
                    }
                }
            }
        }

        // Live 4-tile Count Summary
        item {
            GlassCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CountBox("Present", "$presentCount", StatusPresent, Modifier.weight(1f))
                    CountBox("Absent", "$absentCount", StatusAbsent, Modifier.weight(1f))
                    CountBox("On Duty", "$onDutyCount", StatusOnDuty, Modifier.weight(1f))
                    CountBox("Marked", "$markedCount/${state.students.size}", ext.accent, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                val progress = if (state.students.isEmpty()) 0f else markedCount.toFloat() / state.students.size.toFloat()
                ProgressBarTrack(progress = progress, color = StatusPresent)
            }
        }

        if (state.students.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.People,
                    title = "No students in roster",
                    message = "Add your class roster first before marking attendance.",
                    actionLabel = "Go to Students",
                    onAction = onOpenStudents
                )
            }
        } else {
            // Bulk Actions
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryPillButton(
                        text = "All Present",
                        icon = Icons.Rounded.DoneAll,
                        enabled = !isLocked,
                        containerColor = StatusPresent.copy(alpha = 0.22f),
                        contentColor = StatusPresent,
                        onClick = {
                            if (markedCount > 0) confirmBulkStatus = AttendanceStatus.PRESENT
                            else onMarkAll(AttendanceStatus.PRESENT)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_all_present_button")
                    )
                    PrimaryPillButton(
                        text = "All Absent",
                        icon = Icons.Rounded.Close,
                        enabled = !isLocked,
                        containerColor = StatusAbsent.copy(alpha = 0.22f),
                        contentColor = StatusAbsent,
                        onClick = {
                            if (markedCount > 0) confirmBulkStatus = AttendanceStatus.ABSENT
                            else onMarkAll(AttendanceStatus.ABSENT)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_all_absent_button")
                    )
                }
            }

            // Search & Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search student or roll no...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attendance_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                sortMode = when (sortMode) {
                                    "Roll ↑" -> "Name"
                                    "Name" -> "Rate ↓"
                                    else -> "Roll ↑"
                                }
                            },
                            leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = "Sort", modifier = Modifier.size(16.dp)) },
                            label = { Text(sortMode) },
                            modifier = Modifier.testTag("mark_sort_chip")
                        )
                        listOf("All", "Unmarked", "Present", "Absent", "On Duty", "Leave", "Other").forEach { chip ->
                            FilterChip(
                                selected = filter == chip,
                                onClick = { filter = chip },
                                label = { Text(chip) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.accentContainer,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Student Attendance Rows
            items(filteredStudents, key = { it.id }) { student ->
                val currentStatus = entries[student.id] ?: AttendanceStatus.UNMARKED
                val statPct = studentStatsMap[student.id]?.percentage
                GlassCard(contentPadding = PaddingValues(14.dp)) {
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
                                    student.rollNumber,
                                    style = MonoNumericStyle.copy(fontSize = 12.sp),
                                    color = ext.textSecondary
                                )
                                StatusPill(text = currentStatus.label, color = currentStatus.color)
                            }
                        }
                        Text(
                            statPct?.let { "%.0f%%".format(it) } ?: "—",
                            style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = when {
                                statPct == null -> ext.textSecondary
                                statPct >= state.preferences.lowAttendanceThreshold -> StatusPresent
                                else -> StatusAbsent
                            }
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
                                    if (state.preferences.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onMarkStudent(student.id, status)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    confirmBulkStatus?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmBulkStatus = null },
            title = { Text("Overwrite Existing Marks?") },
            text = { Text("$markedCount student(s) are already marked for this day. Mark all ${state.students.size} students as ${target.label}?") },
            confirmButton = {
                Button(onClick = {
                    onMarkAll(target)
                    confirmBulkStatus = null
                }) { Text("Mark All ${target.label}") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkStatus = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CountBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ext.subtleFill)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, maxLines = 1)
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
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = status.label, tint = fg, modifier = Modifier.size(16.dp))
        Text(status.shortCode, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}
