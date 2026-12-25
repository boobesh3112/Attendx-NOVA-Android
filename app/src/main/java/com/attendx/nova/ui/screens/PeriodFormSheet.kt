package com.attendx.nova.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Period
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent

/**
 * Dark-glass Add / Edit Period bottom sheet matching Stitch Designs/period_form_add_edit/screen.png.
 * Includes curated accessible color palette and linked Faculty Directory selector (with search,
 * empty-state action, and explicit distinction between linked records and custom free-text entry).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodFormSheet(
    defaultDayOfWeek: Int,
    existing: Period?,
    facultyList: List<Faculty>,
    onDismiss: () -> Unit,
    onOpenFacultyDirectory: () -> Unit,
    onSave: (Period) -> String?,
    onDelete: (String) -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var label by remember(existing) { mutableStateOf(existing?.label ?: "P1") }
    var subject by remember(existing) { mutableStateOf(existing?.subject ?: "") }
    var code by remember(existing) { mutableStateOf(existing?.code ?: "") }
    var room by remember(existing) { mutableStateOf(existing?.room ?: "") }
    var selectedDay by remember(existing, defaultDayOfWeek) { mutableIntStateOf(existing?.dayOfWeek ?: defaultDayOfWeek) }
    var selectedColorHex by remember(existing) { mutableStateOf(PeriodPalette.normalizeHex(existing?.colorHex)) }
    var selectedFacultyId by remember(existing) { mutableStateOf(existing?.facultyId ?: "") }
    var facultyName by remember(existing) { mutableStateOf(existing?.facultyName ?: "") }
    var facultySearch by remember { mutableStateOf("") }
    var startStr by remember(existing) { mutableStateOf(existing?.startTimeFormatted ?: "09:00") }
    var endStr by remember(existing) { mutableStateOf(existing?.endTimeFormatted ?: "09:50") }
    var isBreak by remember(existing) { mutableStateOf(existing?.isBreak ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val linkedFaculty = remember(selectedFacultyId, facultyList) {
        if (selectedFacultyId.isBlank()) null else facultyList.firstOrNull { it.id == selectedFacultyId }
    }
    val hasDeletedLink = selectedFacultyId.isNotBlank() && linkedFaculty == null

    val filteredFaculty = remember(facultyList, facultySearch) {
        val q = facultySearch.trim()
        val sorted = facultyList.sortedWith(compareByDescending<Faculty> { it.isFavorite }.thenBy { it.name.lowercase() })
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.department.contains(q, ignoreCase = true) ||
                it.staffCode.contains(q, ignoreCase = true)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(PeriodPalette.toArgbLong(selectedColorHex)),
        unfocusedBorderColor = ext.glassBorder,
        focusedContainerColor = ext.backgroundBottom.copy(alpha = 0.65f),
        unfocusedContainerColor = ext.backgroundBottom.copy(alpha = 0.5f),
        focusedTextColor = ext.textPrimary,
        unfocusedTextColor = ext.textPrimary,
        focusedLabelColor = Color(PeriodPalette.toArgbLong(selectedColorHex)),
        unfocusedLabelColor = ext.textSecondary
    )

    fun parseMinutes(text: String): Int? {
        val parts = text.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatAmPmHint(text: String): String? {
        val mins = parseMinutes(text) ?: return null
        val h24 = mins / 60
        val m = mins % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%02d:%02d %s".format(h12, m, amPm)
    }

    val selectedColor = Color(PeriodPalette.toArgbLong(selectedColorHex))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.glassSurfaceElevated,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ext.glassBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp)
        ) {
            // Sheet Header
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
                            .background(selectedColor.copy(alpha = 0.22f))
                            .border(1.dp, selectedColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = selectedColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (existing == null) "Add Period" else "Edit Period",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = "Fields marked with * are required",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                if (existing != null) {
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("period_delete_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete period", tint = StatusAbsent)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.subtleFill)
                        .testTag("period_form_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close period form", tint = ext.textPrimary)
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                error?.let { errText ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StatusAbsent.copy(alpha = 0.14f))
                            .border(1.dp, StatusAbsent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("period_form_error"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(errText, style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                    }
                }

                // Break Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.subtleFill)
                        .clickable { isBreak = !isBreak }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isBreak,
                        onCheckedChange = { isBreak = it },
                        modifier = Modifier.testTag("period_break_checkbox")
                    )
                    Text("This is a break slot", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                }

                // Label & Subject
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Label *") },
                        placeholder = { Text("P1") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.36f)
                            .testTag("period_label_input")
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it; error = null },
                        label = { Text(if (isBreak) "Break Name *" else "Subject Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.64f)
                            .testTag("period_subject_input")
                    )
                }

                if (!isBreak) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Subject Code") },
                            placeholder = { Text("CS301") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(0.45f)
                        )
                        OutlinedTextField(
                            value = room,
                            onValueChange = { room = it },
                            label = { Text("Room / Lab") },
                            placeholder = { Text("LH-204") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                }

                // Color Palette Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Period Color",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.textPrimary
                        )
                        Text(
                            text = PeriodPalette.optionFor(selectedColorHex).label,
                            style = MaterialTheme.typography.labelSmall,
                            color = selectedColor
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PeriodPalette.options.forEach { option ->
                            val swatchColor = Color(PeriodPalette.toArgbLong(option.hex))
                            val isSelected = selectedColorHex.equals(option.hex, ignoreCase = true)
                            val borderColor by animateColorAsState(
                                targetValue = if (isSelected) ext.textPrimary else Color.Transparent,
                                animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 150),
                                label = "swatch_border_${option.id}"
                            )
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected && animMode != AnimationMode.OFF) 1.08f else 1f,
                                animationSpec = tween(if (animMode == AnimationMode.OFF) 0 else 150),
                                label = "swatch_scale_${option.id}"
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .scale(scale)
                                    .clip(CircleShape)
                                    .border(2.dp, borderColor, CircleShape)
                                    .clickable { selectedColorHex = option.hex }
                                    .semantics {
                                        contentDescription = "Color ${option.label}" + if (isSelected) ", selected" else ""
                                        this.selected = isSelected
                                    }
                                    .testTag("period_color_${option.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Faculty Selector (linked directory + manual free-text parity with Stitch)
                if (!isBreak) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ext.subtleFill)
                            .border(1.dp, ext.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Faculty",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.textPrimary
                                )
                            }
                            when {
                                linkedFaculty != null -> StatusPill(text = "Linked directory record", color = StatusPresent)
                                hasDeletedLink -> StatusPill(text = "Previously linked", color = StatusLeave)
                                facultyName.isNotBlank() -> StatusPill(text = "Custom entry", color = ext.textSecondary)
                            }
                        }

                        if (facultyList.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.backgroundBottom.copy(alpha = 0.45f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No faculty members in your directory yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                                OutlinedButton(
                                    onClick = onOpenFacultyDirectory,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("period_open_faculty_directory")
                                ) {
                                    Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Faculty Directory")
                                }
                            }
                        } else {
                            if (facultyList.size >= 5) {
                                OutlinedTextField(
                                    value = facultySearch,
                                    onValueChange = { facultySearch = it },
                                    placeholder = { Text("Search faculty by name, dept, or code...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        if (facultySearch.isNotEmpty()) {
                                            IconButton(onClick = { facultySearch = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear faculty search", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("period_faculty_search")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filteredFaculty.forEach { fac ->
                                    val isFacSelected = selectedFacultyId == fac.id
                                    val meta = listOf(fac.staffCode, fac.department)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isFacSelected) ext.accentContainer else ext.backgroundBottom.copy(alpha = 0.55f))
                                            .border(
                                                1.dp,
                                                if (isFacSelected) ext.accent else ext.glassBorder,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                selectedFacultyId = fac.id
                                                facultyName = fac.name
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                            .testTag("period_faculty_option_${fac.id}"),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = fac.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isFacSelected) Color.White else ext.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = if (isFacSelected) Color.White.copy(alpha = 0.85f) else ext.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            if (filteredFaculty.isEmpty() && facultySearch.isNotBlank()) {
                                Text(
                                    text = "No directory faculty matches \"$facultySearch\". You can enter a custom name below.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = facultyName,
                            onValueChange = { typed ->
                                facultyName = typed
                                // If the user edits text away from the linked record's name, switch cleanly to custom entry
                                if (linkedFaculty != null && typed.trim() != linkedFaculty.name.trim()) {
                                    selectedFacultyId = ""
                                } else if (hasDeletedLink && typed.trim() != existing?.facultyName?.trim()) {
                                    selectedFacultyId = ""
                                }
                            },
                            label = { Text("Select above or enter faculty name") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (facultyName.isNotEmpty() || selectedFacultyId.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            facultyName = ""
                                            selectedFacultyId = ""
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear faculty", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("period_faculty_input")
                        )

                        if (hasDeletedLink) {
                            Text(
                                text = "This linked faculty record is no longer in the directory. The saved name is preserved unless you choose another.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusLeave
                            )
                        }
                    }
                }

                // Start & End Time
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startStr,
                        onValueChange = { startStr = it; error = null },
                        label = { Text("Start (HH:MM) *") },
                        supportingText = formatAmPmHint(startStr)?.let { hint -> { Text(hint, style = MonoNumericStyle.copy(fontSize = 11.sp)) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("period_start_input")
                    )
                    OutlinedTextField(
                        value = endStr,
                        onValueChange = { endStr = it; error = null },
                        label = { Text("End (HH:MM) *") },
                        supportingText = formatAmPmHint(endStr)?.let { hint -> { Text(hint, style = MonoNumericStyle.copy(fontSize = 11.sp)) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("period_end_input")
                    )
                }

                // Day Selector (Mon..Sat)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Day *",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat").forEach { (dayVal, dayLbl) ->
                            val daySelected = selectedDay == dayVal
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (daySelected) ext.accentContainer else ext.subtleFill)
                                    .border(1.dp, if (daySelected) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedDay = dayVal }
                                    .testTag("period_day_$dayVal"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayLbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (daySelected) Color.White else ext.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("period_cancel_button")
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val sMin = parseMinutes(startStr)
                        val eMin = parseMinutes(endStr)
                        if (subject.isBlank()) {
                            error = if (isBreak) "Break name is required." else "Subject name is required."
                            return@Button
                        }
                        if (sMin == null || eMin == null) {
                            error = "Use 24-hour HH:MM format (e.g. 09:30)."
                            return@Button
                        }
                        if (eMin <= sMin) {
                            error = "End time must be after start time."
                            return@Button
                        }
                        val cleaned = existing?.copy(
                            dayOfWeek = selectedDay,
                            label = label.trim().ifBlank { if (isBreak) "BRK" else "P" },
                            subject = subject.trim(),
                            code = if (isBreak) "" else code.trim(),
                            facultyName = if (isBreak) "" else facultyName.trim(),
                            facultyId = if (isBreak) "" else selectedFacultyId.trim(),
                            room = if (isBreak) "" else room.trim(),
                            colorHex = PeriodPalette.normalizeHex(selectedColorHex),
                            startMinutes = sMin,
                            endMinutes = eMin,
                            isBreak = isBreak
                        ) ?: Period(
                            dayOfWeek = selectedDay,
                            label = label.trim().ifBlank { if (isBreak) "BRK" else "P" },
                            subject = subject.trim(),
                            code = if (isBreak) "" else code.trim(),
                            facultyName = if (isBreak) "" else facultyName.trim(),
                            facultyId = if (isBreak) "" else selectedFacultyId.trim(),
                            room = if (isBreak) "" else room.trim(),
                            colorHex = PeriodPalette.normalizeHex(selectedColorHex),
                            startMinutes = sMin,
                            endMinutes = eMin,
                            isBreak = isBreak
                        )
                        error = onSave(cleaned)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.accentContainer,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("period_save_button")
                ) {
                    Text(
                        text = if (existing == null) "Save Period" else "Save Changes",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Period?") },
            text = { Text("Remove ${existing.subject.ifBlank { existing.label }} from your timetable?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    onClick = {
                        confirmDelete = false
                        onDelete(existing.id)
                    }
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
