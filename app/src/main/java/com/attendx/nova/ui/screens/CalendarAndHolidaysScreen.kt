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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusHoliday
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun AttendanceCalendarScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onJumpToMarkDate: (LocalDate) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val daySeriesByDate = remember(state.sessions) {
        AttendanceAnalytics.computeDaySeries(state.sessions).associateBy { it.date.toString() }
    }
    val sessionsByDate = remember(state.sessions) {
        state.sessions.filter { it.markedCount > 0 }
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sortedByDescending { if (it.periodId == "daily") Long.MAX_VALUE else it.savedAt } }
    }
    val holidaysByDate = remember(state.holidays) { state.holidays.associateBy { it.dateIso } }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
                }
                Column {
                    Text("Attendance Calendar", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                    Text("Color-coded daily log history", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                }
            }
        }

        item {
            MonthGridCard(
                month = month,
                selectedDate = selectedDate,
                onPrevMonth = { month = month.minusMonths(1) },
                onNextMonth = { month = month.plusMonths(1) },
                onSelectDate = { selectedDate = it },
                dayColorProvider = { date ->
                    val iso = date.toString()
                    val point = daySeriesByDate[iso]
                    val pct = point?.percentage
                    when {
                        holidaysByDate.containsKey(iso) -> StatusHoliday
                        pct == null -> null
                        pct >= 90f -> StatusPresent
                        pct >= state.preferences.lowAttendanceThreshold -> ext.accent
                        else -> StatusAbsent
                    }
                }
            )
        }

        item {
            val iso = selectedDate.toString()
            val dayPoint = daySeriesByDate[iso]
            val daySessions = sessionsByDate[iso].orEmpty()
            val primarySession = daySessions.firstOrNull()
            val holiday = holidaysByDate[iso]
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy")),
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    if (holiday != null) StatusPill(holiday.type.label, StatusHoliday)
                }
                if (holiday != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("Holiday: ${holiday.name}", style = MaterialTheme.typography.titleSmall, color = StatusHoliday)
                }
                Spacer(Modifier.height(8.dp))
                if (dayPoint == null || primarySession == null) {
                    Text("No attendance recorded for this date.", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                } else {
                    val pctLabel = dayPoint.percentage?.let { "%.1f%%".format(it) } ?: "No Data"
                    Text(
                        "$pctLabel • P: ${dayPoint.present} • OD: ${dayPoint.onDuty} • A: ${dayPoint.absent} • L: ${dayPoint.leave} • O: ${dayPoint.other}",
                        style = MonoNumericStyle.copy(fontSize = 12.sp),
                        color = ext.textPrimary
                    )
                    if (daySessions.size > 1) {
                        Text(
                            "Aggregated across ${daySessions.size} sessions; showing roster statuses from ${if (primarySession.periodId == "daily") "Daily" else primarySession.periodId}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    state.students.take(15).forEach { stu ->
                        val st = primarySession.entries[stu.id] ?: AttendanceStatus.UNMARKED
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${stu.rollNumber} • ${stu.name}", style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                            StatusPill(st.label, st.color)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryPillButton(
                    text = "Open in Mark Attendance",
                    onClick = { onJumpToMarkDate(selectedDate) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun HolidayCalendarScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onUpsertHoliday: (Holiday) -> String?,
    onDeleteHoliday: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showForm by remember { mutableStateOf(false) }
    var editingHoliday by remember { mutableStateOf<Holiday?>(null) }

    val holidaysByDate = remember(state.holidays) { state.holidays.associateBy { it.dateIso } }
    val monthHolidays = remember(state.holidays, month) {
        state.holidays.filter {
            val d = AttendanceAnalytics.parseDate(it.dateIso)
            d != null && d.year == month.year && d.month == month.month
        }.sortedBy { it.dateIso }
    }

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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
                    }
                    Column {
                        Text("Holiday Calendar", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                        Text("Reference list • Editable", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                PrimaryPillButton(text = "Add", icon = Icons.Rounded.Add, onClick = { showForm = true })
            }
        }

        item {
            MonthGridCard(
                month = month,
                selectedDate = selectedDate,
                onPrevMonth = { month = month.minusMonths(1) },
                onNextMonth = { month = month.plusMonths(1) },
                onSelectDate = { selectedDate = it },
                dayColorProvider = { date ->
                    val h = holidaysByDate[date.toString()] ?: return@MonthGridCard null
                    when (h.type) {
                        HolidayType.NATIONAL -> StatusHoliday
                        HolidayType.FESTIVAL -> StatusLeave
                        HolidayType.CAMPUS -> ext.accent
                        HolidayType.OBSERVANCE -> StatusPresent
                    }
                }
            )
        }

        item {
            Text(
                "Holidays in ${month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} (${monthHolidays.size})",
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
        }

        if (monthHolidays.isEmpty()) {
            item {
                GlassCard {
                    Text("No holidays scheduled this month. Tap Add to mark a custom campus break.", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                }
            }
        } else {
            items(monthHolidays, key = { it.id }) { h ->
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(h.name, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                StatusPill(h.type.label, StatusHoliday)
                            }
                            Text("${h.dateIso}${if (h.description.isNotBlank()) " • ${h.description}" else ""}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                        Row {
                            IconButton(onClick = { editingHoliday = h }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit holiday", tint = ext.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteHoliday(h.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete holiday", tint = StatusAbsent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingHoliday != null) {
        HolidayFormDialog(
            existing = editingHoliday,
            defaultDateIso = selectedDate.toString(),
            onDismiss = { showForm = false; editingHoliday = null },
            onSave = { h ->
                val err = onUpsertHoliday(h)
                if (err == null) { showForm = false; editingHoliday = null }
                err
            }
        )
    }
}

@Composable
private fun MonthGridCard(
    month: YearMonth,
    selectedDate: LocalDate,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    dayColorProvider: (LocalDate) -> Color?
) {
    val ext = LocalAttendXColors.current
    val firstOfMonth = month.atDay(1)
    val startOffset = firstOfMonth.dayOfWeek.value - 1 // Mon=0..Sun=6
    val totalDays = month.lengthOfMonth()
    val today = LocalDate.now()

    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = ext.textPrimary)
            }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = ext.textPrimary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(
                    d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val cells = startOffset + totalDays
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c
                    val dayNum = idx - startOffset + 1
                    if (dayNum in 1..totalDays) {
                        val date = month.atDay(dayNum)
                        val badgeColor = dayColorProvider(date)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeColor?.copy(alpha = 0.28f) ?: ext.subtleFill)
                                .border(
                                    width = if (isSelected || isToday) 1.5.dp else 0.5.dp,
                                    color = when {
                                        isSelected -> Color.White
                                        isToday -> ext.accent
                                        badgeColor != null -> badgeColor.copy(alpha = 0.6f)
                                        else -> Color.Transparent
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectDate(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    dayNum.toString(),
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                                    color = ext.textPrimary
                                )
                                if (badgeColor != null) {
                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(badgeColor))
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HolidayFormDialog(
    existing: Holiday?,
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onSave: (Holiday) -> String?
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var dateIso by remember { mutableStateOf(existing?.dateIso ?: defaultDateIso) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: HolidayType.CAMPUS) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Holiday" else "Edit Holiday") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Holiday Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Note / Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(HolidayType.CAMPUS, HolidayType.FESTIVAL, HolidayType.NATIONAL).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val h = existing?.copy(name = name.trim(), dateIso = dateIso.trim(), description = description.trim(), type = type)
                    ?: Holiday(name = name.trim(), dateIso = dateIso.trim(), description = description.trim(), type = type, isCustom = true)
                error = onSave(h)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
