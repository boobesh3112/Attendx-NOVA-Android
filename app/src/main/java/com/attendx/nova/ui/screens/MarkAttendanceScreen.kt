package com.attendx.nova.ui.screens

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.AttendanceReportBuilder
import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.RosterFilter
import com.attendx.nova.data.RosterSortMode
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.CurrentPeriodBannerCard
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.FloatingSendReportButton
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.SwipeableStudentAttendanceCard
import com.attendx.nova.ui.components.blurScrollReveal
import com.attendx.nova.ui.components.rememberRevealRegistry
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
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
    onOpenEditProfile: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val layoutDir = LocalLayoutDirection.current
    val appAnimMode = LocalAnimationMode.current
    val reveal = rememberRevealRegistry("mark_attendance")

    val systemAnimScale = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
    }
    val effectiveAnimMode = if (systemAnimScale <= 0f) AnimationMode.OFF else appAnimMode

    var liveNow by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            liveNow = LocalDateTime.now()
        }
    }

    var search by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(RosterFilter.ALL.name) }
    var sortName by rememberSaveable { mutableStateOf(RosterSortMode.ROLL_ASC.name) }
    var showSortMenu by remember { mutableStateOf(false) }
    var confirmBulkStatus by remember { mutableStateOf<AttendanceStatus?>(null) }
    var showSendReportSheet by remember { mutableStateOf(false) }

    val activeFilter = remember(filterName) {
        RosterFilter.entries.firstOrNull { it.name == filterName } ?: RosterFilter.ALL
    }
    val activeSort = remember(sortName) {
        RosterSortMode.entries.firstOrNull { it.name == sortName } ?: RosterSortMode.ROLL_ASC
    }

    val liveScheduleSnapshot = remember(state.periods, state.holidays, liveNow.toLocalDate(), liveNow.hour, liveNow.minute) {
        DashboardMetrics.computeScheduleSnapshot(
            periods = state.periods,
            holidays = state.holidays,
            date = liveNow.toLocalDate(),
            time = liveNow.toLocalTime()
        )
    }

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

    val rosterResult = remember(state.students, entries, studentStatsMap, search, activeFilter, activeSort) {
        AttendanceReportBuilder.filterAndSortRoster(
            students = state.students,
            entries = entries,
            statsMap = studentStatsMap,
            query = search,
            filter = activeFilter,
            sortMode = activeSort
        )
    }
    val counts = rosterResult.counts
    val filteredStudents = rosterResult.students
    val presentCount = counts[RosterFilter.PRESENT] ?: 0
    val absentCount = counts[RosterFilter.ABSENT] ?: 0
    val onDutyCount = counts[RosterFilter.ON_DUTY] ?: 0
    val markedCount = state.students.size - (counts[RosterFilter.UNMARKED] ?: 0)
    val hasActiveFilterOrSearch = search.isNotBlank() || activeFilter != RosterFilter.ALL

    val listContentPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDir),
        end = contentPadding.calculateEndPadding(layoutDir),
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding() + 82.dp
    )

    var fabVisible by remember { mutableStateOf(effectiveAnimMode == AnimationMode.OFF) }
    LaunchedEffect(Unit) { fabVisible = true }

    Box(modifier = Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            contentPadding = listContentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header with Save / Lock CTA
            item(key = "mark_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .blurScrollReveal("mark_header", 0, reveal),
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

            // Live Current Period Card (strictly separate from selected marking session)
            item(key = "mark_live_banner") {
                Box(modifier = Modifier.blurScrollReveal("mark_live_banner", 1, reveal)) {
                    CurrentPeriodBannerCard(
                        snapshot = liveScheduleSnapshot,
                        selectedDate = state.selectedDate,
                        selectedPeriodId = state.selectedPeriodId,
                        selectedPeriodLabel = selectedPeriodLabel,
                        onJumpToLivePeriod = { liveDate, livePeriodId ->
                            if (state.selectedDate != liveDate) onSelectDate(liveDate)
                            onSelectPeriod(livePeriodId)
                        }
                    )
                }
            }

            // Selected Date Switcher Card
            item(key = "mark_date_switcher") {
                GlassCard(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.blurScrollReveal("mark_date_switcher", 2, reveal)
                ) {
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
                                if (state.selectedDate == liveNow.toLocalDate()) "Today"
                                else state.selectedDate.format(DateTimeFormatter.ofPattern("EEE, dd MMM")),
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
                item(key = "mark_period_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .blurScrollReveal("mark_period_chips", 3, reveal)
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
                                label = { Text("${period.label}: ${period.subject.take(14)}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.accentContainer,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("period_chip_${period.id}")
                            )
                        }
                    }
                }
            }

            // Status Banner (Draft / Locked)
            item(key = "mark_status_banner") {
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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.blurScrollReveal("mark_status_banner", 3, reveal)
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
            item(key = "mark_count_summary") {
                GlassCard(
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.blurScrollReveal("mark_count_summary", 4, reveal)
                ) {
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

                // Search, Sort & Filter-with-counts
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search name, roll, or reg. no...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
                            trailingIcon = {
                                if (search.isNotEmpty()) {
                                    IconButton(
                                        onClick = { search = "" },
                                        modifier = Modifier.testTag("mark_clear_search_button")
                                    ) {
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
                            Box {
                                FilterChip(
                                    selected = true,
                                    onClick = { showSortMenu = true },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.SwapVert,
                                            contentDescription = "Change sort order",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(activeSort.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.subtleFill,
                                        selectedLabelColor = ext.textPrimary,
                                        selectedLeadingIconColor = ext.accent
                                    ),
                                    modifier = Modifier.testTag("mark_sort_chip")
                                )
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    RosterSortMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(mode.label) },
                                            trailingIcon = if (mode == activeSort) {
                                                { Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ext.accent) }
                                            } else null,
                                            onClick = {
                                                sortName = mode.name
                                                showSortMenu = false
                                            },
                                            modifier = Modifier.testTag("sort_option_${mode.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            RosterFilter.entries.forEach { filterOption ->
                                val count = counts[filterOption] ?: 0
                                val isSelected = activeFilter == filterOption
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { filterName = filterOption.name },
                                    label = { Text("${filterOption.label} ($count)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.accentContainer,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("mark_filter_${filterOption.name.lowercase()}")
                                )
                            }

                            if (activeFilter != RosterFilter.ALL) {
                                TextButton(
                                    onClick = { filterName = RosterFilter.ALL.name },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("mark_clear_filter_button")
                                ) {
                                    Icon(Icons.Rounded.FilterListOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.accent)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear filter", color = ext.accent)
                                }
                            }
                        }

                        if (!isLocked) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "Swipe right = Present • Swipe left = Absent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textSecondary
                                    )
                                }
                                if (hasActiveFilterOrSearch) {
                                    Text(
                                        text = "${filteredStudents.size} of ${state.students.size}",
                                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                                        color = ext.accent
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredStudents.isEmpty()) {
                    item {
                        GlassCard(contentPadding = PaddingValues(22.dp), modifier = Modifier.testTag("mark_no_results_card")) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = ext.accent,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No matching students",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = when {
                                        search.isNotBlank() && activeFilter != RosterFilter.ALL ->
                                            "No ${activeFilter.label.lowercase()} students match \"$search\". Marked statuses are preserved."
                                        search.isNotBlank() ->
                                            "No students match \"$search\" by name, roll, or registration number."
                                        else ->
                                            "No students currently marked as ${activeFilter.label}."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (search.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { search = "" },
                                            modifier = Modifier.height(48.dp)
                                        ) { Text("Clear Search") }
                                    }
                                    if (activeFilter != RosterFilter.ALL) {
                                        OutlinedButton(
                                            onClick = { filterName = RosterFilter.ALL.name },
                                            modifier = Modifier.height(48.dp)
                                        ) { Text("Clear Filter") }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredStudents, key = { it.id }) { student ->
                        val currentStatus = entries[student.id] ?: AttendanceStatus.UNMARKED
                        val statPct = studentStatsMap[student.id]?.percentage
                        SwipeableStudentAttendanceCard(
                            student = student,
                            currentStatus = currentStatus,
                            attendancePercentage = statPct,
                            lowAttendanceThreshold = state.preferences.lowAttendanceThreshold,
                            isLocked = isLocked,
                            hapticsEnabled = state.preferences.hapticsEnabled,
                            effectiveAnimationMode = effectiveAnimMode,
                            onMarkStatus = { newStatus -> onMarkStudent(student.id, newStatus) }
                        )
                    }
                }
            }
        }

        // Floating Send Report CTA positioned safely above bottom dock & keyboard
        AnimatedVisibility(
            visible = fabVisible,
            enter = if (effectiveAnimMode == AnimationMode.OFF) fadeIn(tween(0))
            else fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 2 },
            exit = if (effectiveAnimMode == AnimationMode.OFF) fadeOut(tween(0))
            else fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = (contentPadding.calculateBottomPadding() - 8.dp).coerceAtLeast(0.dp)
                )
        ) {
            FloatingSendReportButton(
                reportCount = absentCount + onDutyCount,
                effectiveAnimationMode = effectiveAnimMode,
                onClick = {
                    liveNow = LocalDateTime.now()
                    showSendReportSheet = true
                }
            )
        }
    }

    if (showSendReportSheet) {
        val payload = remember(
            state.selectedDate,
            liveNow,
            selectedPeriodLabel,
            state.students,
            entries,
            state.profile.tutorName,
            state.hasUnsavedDraft,
            isLocked
        ) {
            AttendanceReportBuilder.buildAttendanceReportPayload(
                selectedDate = state.selectedDate,
                today = liveNow.toLocalDate(),
                nowTime = liveNow.toLocalTime(),
                periodLabel = selectedPeriodLabel,
                students = state.students,
                entries = entries,
                tutorName = state.profile.tutorName,
                hasUnsavedDraft = state.hasUnsavedDraft,
                isLocked = isLocked
            )
        }
        SendReportSheet(
            payload = payload,
            profile = state.profile,
            onDismiss = { showSendReportSheet = false },
            onSaveSessionFirst = if (!isLocked && state.hasUnsavedDraft) {
                { onSaveSession(false) }
            } else null,
            onOpenEditProfile = {
                showSendReportSheet = false
                onOpenEditProfile()
            }
        )
    }

    confirmBulkStatus?.let { target ->
        AttendXModalDialog(
            title = "Overwrite Existing Marks?",
            severity = FeedbackSeverity.WARNING,
            confirmLabel = "Mark All ${target.label}",
            onConfirm = {
                onMarkAll(target)
                confirmBulkStatus = null
            },
            onDismiss = { confirmBulkStatus = null },
            testTag = "mark_bulk_overwrite_modal"
        ) {
            Text(
                "$markedCount student(s) are already marked for this session. Mark all ${state.students.size} students as ${target.label}?",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
        }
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
