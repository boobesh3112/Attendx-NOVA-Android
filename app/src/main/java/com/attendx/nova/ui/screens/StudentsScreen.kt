package com.attendx.nova.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.model.Student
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

@Composable
fun StudentsScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onUpsertStudent: (Student) -> String?,
    onToggleFavorite: (String) -> Unit,
    onDeleteStudent: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showAddForm by remember { mutableStateOf(false) }
    var profileStudent by remember { mutableStateOf<Student?>(null) }
    var deleteConfirmStudent by remember { mutableStateOf<Student?>(null) }

    val statsMap = remember(state.students, state.sessions) {
        AttendanceAnalytics.computeStudentStats(state.students, state.sessions).associateBy { it.student.id }
    }

    val filtered = remember(state.students, search, filter, statsMap) {
        state.students.filter { s ->
            val matchesSearch = search.isBlank() ||
                s.name.contains(search, ignoreCase = true) ||
                s.rollNumber.contains(search, ignoreCase = true) ||
                s.registerNumber.contains(search, ignoreCase = true)
            val pct = statsMap[s.id]?.percentage
            val matchesFilter = when (filter) {
                "Starred" -> s.isFavorite
                "90%+" -> pct != null && pct >= 90f
                "75–89%" -> pct != null && pct >= 75f && pct < 90f
                "Below 75%" -> pct != null && pct < 75f
                else -> true
            }
            matchesSearch && matchesFilter
        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Students", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                            StatusPill(text = "${state.students.size}", color = ext.accent)
                        }
                        Text(state.profile.classLabel, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                PrimaryPillButton(
                    text = "Add",
                    icon = Icons.Rounded.PersonAdd,
                    onClick = { showAddForm = true },
                    modifier = Modifier.testTag("add_student_button")
                )
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, roll or reg number...") },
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
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Starred", "90%+", "75–89%", "Below 75%").forEach { chip ->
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

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.People,
                    title = if (state.students.isEmpty()) "No students added yet" else "No matching students",
                    message = if (state.students.isEmpty()) "Add students to build your class roster and track attendance." else "Try adjusting your search or filter.",
                    actionLabel = if (state.students.isEmpty()) "Add First Student" else null,
                    onAction = { showAddForm = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { student ->
                val stat = statsMap[student.id]
                val pct = stat?.percentage
                val barColor = when {
                    pct == null -> ext.accent
                    pct >= 90f -> StatusPresent
                    pct >= 75f -> ext.accent
                    else -> StatusAbsent
                }
                GlassCard(
                    contentPadding = PaddingValues(14.dp),
                    onClick = { profileStudent = student }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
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
                            Text(
                                listOf(student.rollNumber, student.registerNumber).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MonoNumericStyle.copy(fontSize = 12.sp),
                                color = ext.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProgressBarTrack(
                                    progress = (pct ?: 0f) / 100f,
                                    color = barColor,
                                    height = 6.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    if (pct == null) "No logs" else "${pct.toInt()}% (${stat.attended}/${stat.totalMarked})",
                                    style = MonoNumericStyle.copy(fontSize = 11.sp),
                                    color = barColor
                                )
                            }
                        }
                        IconButton(onClick = { onToggleFavorite(student.id) }) {
                            Icon(
                                if (student.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (student.isFavorite) StatusLeave else ext.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddForm || editingStudent != null) {
        StudentFormDialog(
            existing = editingStudent,
            defaultSemester = state.profile.semester,
            onDismiss = {
                showAddForm = false
                editingStudent = null
            },
            onSave = { student ->
                val error = onUpsertStudent(student)
                if (error == null) {
                    showAddForm = false
                    editingStudent = null
                }
                error
            }
        )
    }

    profileStudent?.let { current ->
        val latest = state.students.firstOrNull { it.id == current.id } ?: return@let
        val stat = statsMap[latest.id]
        AlertDialog(
            onDismissRequest = { profileStudent = null },
            title = { Text(latest.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Roll: ${latest.rollNumber}", style = MonoNumericStyle.copy(fontSize = 13.sp))
                    if (latest.registerNumber.isNotBlank()) Text("Reg No: ${latest.registerNumber}", style = MonoNumericStyle.copy(fontSize = 13.sp))
                    Text("${latest.accommodation} • ${latest.gender}")
                    if (latest.phone.isNotBlank()) Text("Phone: ${latest.phone}")
                    if (latest.email.isNotBlank()) Text("Email: ${latest.email}")
                    Spacer(Modifier.height(6.dp))
                    if (stat != null && stat.totalMarked > 0) {
                        Text("Attendance: %.1f%% (${stat.attended}/${stat.totalMarked})".format(stat.percentage ?: 0f), fontWeight = FontWeight.Bold)
                        Text("P: ${stat.presentSessions} • OD: ${stat.onDutySessions} • A: ${stat.absentSessions} • L: ${stat.leaveSessions}", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("No attendance records yet for this student.", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (latest.phone.isNotBlank()) {
                            IconButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${latest.phone}")))
                                }.onFailure { Toast.makeText(context, "No phone app found", Toast.LENGTH_SHORT).show() }
                            }) { Icon(Icons.Rounded.Call, contentDescription = "Call student", tint = StatusPresent) }
                        }
                        if (latest.email.isNotBlank()) {
                            IconButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${latest.email}")))
                                }.onFailure { Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show() }
                            }) { Icon(Icons.Rounded.Email, contentDescription = "Email student", tint = ext.accent) }
                        }
                        IconButton(onClick = {
                            editingStudent = latest
                            profileStudent = null
                        }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit student") }
                        IconButton(onClick = {
                            deleteConfirmStudent = latest
                            profileStudent = null
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete student", tint = StatusAbsent) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { profileStudent = null }) { Text("Close") } }
        )
    }

    deleteConfirmStudent?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmStudent = null },
            title = { Text("Remove Student?") },
            text = { Text("Remove ${target.name} (${target.rollNumber}) from the roster? Past session logs remain preserved.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    onClick = {
                        onDeleteStudent(target.id)
                        deleteConfirmStudent = null
                    }
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmStudent = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudentFormDialog(
    existing: Student?,
    defaultSemester: String,
    onDismiss: () -> Unit,
    onSave: (Student) -> String?
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var roll by remember { mutableStateOf(existing?.rollNumber ?: "") }
    var reg by remember { mutableStateOf(existing?.registerNumber ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var accommodation by remember { mutableStateOf(existing?.accommodation ?: "Day Scholar") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Student" else "Edit Student") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (error != null) {
                    Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reg, onValueChange = { reg = it }, label = { Text("Register Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Day Scholar", "Hosteller").forEach { option ->
                        FilterChip(
                            selected = accommodation == option,
                            onClick = { accommodation = option },
                            label = { Text(option) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val student = existing?.copy(
                    name = name, rollNumber = roll, registerNumber = reg,
                    phone = phone, email = email, accommodation = accommodation
                ) ?: Student(
                    name = name, rollNumber = roll, registerNumber = reg,
                    phone = phone, email = email, accommodation = accommodation, semester = defaultSemester
                )
                error = onSave(student)
            }) { Text(if (existing == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
