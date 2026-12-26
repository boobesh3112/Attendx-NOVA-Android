package com.attendx.nova.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.fieldValidationSemantics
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.attendx.nova.R
import com.attendx.nova.model.Faculty
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState

@Composable
fun FacultyScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onUpsertFaculty: (Faculty) -> String?,
    onToggleFavorite: (String) -> Unit,
    onDeleteFaculty: (String) -> Unit,
    onFeedback: (String, FeedbackSeverity) -> Unit = { _, _ -> },
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Faculty?>(null) }
    var viewing by remember { mutableStateOf<Faculty?>(null) }
    var deleteConfirm by remember { mutableStateOf<Faculty?>(null) }

    val filtered = remember(state.faculty, search, filter) {
        state.faculty.filter { f ->
            val q = search.trim()
            val matchesSearch = q.isBlank() ||
                f.name.contains(q, true) ||
                f.department.contains(q, true) ||
                f.subjects.any { it.contains(q, true) }
            val matchesFilter = when (filter) {
                "Starred" -> f.isFavorite
                "Active" -> f.isActive
                "On Leave" -> !f.isActive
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Faculty", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                            StatusPill(text = "${state.faculty.size}", color = ext.accent)
                        }
                        Text("Teaching Staff Directory", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                PrimaryPillButton(text = "Add", icon = Icons.Rounded.Add, onClick = { showAdd = true })
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, dept, or subject...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
                trailingIcon = {
                    if (search.isNotEmpty()) IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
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
                listOf("All", "Starred", "Active", "On Leave").forEach { chip ->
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
                    icon = Icons.Rounded.School,
                    title = if (state.faculty.isEmpty()) "No faculty added yet" else "No matching faculty",
                    message = "Add faculty members to keep subject contacts handy for class coordination.",
                    actionLabel = if (state.faculty.isEmpty()) "Add Faculty" else null,
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { faculty ->
                GlassCard(onClick = { viewing = faculty }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ext.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(faculty.name.firstOrNull()?.uppercase() ?: "F", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(faculty.name, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusPill(
                                    text = if (faculty.isActive) "Active" else "On Leave",
                                    color = if (faculty.isActive) StatusPresent else StatusLeave
                                )
                            }
                            Text(
                                listOf(faculty.title, faculty.department).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(faculty.id) }) {
                            Icon(
                                if (faculty.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (faculty.isFavorite) StatusLeave else ext.textSecondary
                            )
                        }
                    }
                    if (faculty.subjects.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            faculty.subjects.forEach { subject ->
                                StatusPill(text = subject, color = ext.accent)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd || editing != null) {
        FacultyFormDialog(
            existing = editing,
            onDismiss = { showAdd = false; editing = null },
            onSave = { f ->
                val err = onUpsertFaculty(f)
                if (err == null) { showAdd = false; editing = null }
                err
            }
        )
    }

    viewing?.let { f ->
        val latest = state.faculty.firstOrNull { it.id == f.id } ?: return@let
        AttendXModalDialog(
            title = latest.name,
            severity = FeedbackSeverity.INFO,
            confirmLabel = "Close",
            onConfirm = { viewing = null },
            onDismiss = { viewing = null },
            onDismissAction = null,
            testTag = "faculty_detail_modal"
        ) {
            Text(
                "${latest.title} • ${latest.department.ifBlank { "General" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textPrimary
            )
            if (latest.staffCode.isNotBlank()) Text("Staff Code: ${latest.staffCode}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            if (latest.subjects.isNotEmpty()) Text("Subjects: ${latest.subjects.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            if (latest.phone.isNotBlank()) Text("Phone: ${latest.phone}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            if (latest.email.isNotBlank()) Text("Email: ${latest.email}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                if (latest.phone.isNotBlank()) {
                    IconButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${latest.phone}"))) }
                            .onFailure { onFeedback("No phone app found", FeedbackSeverity.WARNING) }
                    }) { Icon(Icons.Rounded.Call, contentDescription = "Call faculty", tint = StatusPresent) }
                }
                if (latest.email.isNotBlank()) {
                    IconButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${latest.email}"))) }
                            .onFailure { onFeedback("No email app found", FeedbackSeverity.WARNING) }
                    }) { Icon(Icons.Rounded.Email, contentDescription = "Email faculty", tint = ext.accent) }
                }
                IconButton(onClick = { editing = latest; viewing = null }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit faculty", tint = ext.textPrimary)
                }
                IconButton(onClick = { deleteConfirm = latest; viewing = null }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete faculty", tint = StatusAbsent)
                }
            }
        }
    }

    deleteConfirm?.let { target ->
        AttendXModalDialog(
            title = "Remove Faculty?",
            severity = FeedbackSeverity.ERROR,
            isDestructive = true,
            confirmLabel = "Remove",
            onConfirm = { onDeleteFaculty(target.id); deleteConfirm = null },
            onDismiss = { deleteConfirm = null },
            testTag = "faculty_delete_modal"
        ) {
            Text(
                "Remove ${target.name} from the directory? Linked timetable entries stay intact and you can undo right after.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
        }
    }
}

@Composable
private fun FacultyFormDialog(
    existing: Faculty?,
    onDismiss: () -> Unit,
    onSave: (Faculty) -> String?
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var title by remember { mutableStateOf(existing?.title ?: "Assistant Professor") }
    var department by remember { mutableStateOf(existing?.department ?: "") }
    var staffCode by remember { mutableStateOf(existing?.staffCode ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var subjects by remember { mutableStateOf(existing?.subjects?.joinToString(", ") ?: "") }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    val phoneError = if (phone.isNotBlank()) com.attendx.nova.data.ProfileValidation.validatePhone(phone, "Phone") else null
    val emailError = if (email.isNotBlank()) com.attendx.nova.data.ProfileValidation.validateEmail(email, required = false) else null

    AttendXModalDialog(
        title = if (existing == null) "Add Faculty" else "Edit Faculty",
        severity = FeedbackSeverity.INFO,
        confirmLabel = "Save",
        onConfirm = {
            val contactErr = phoneError ?: emailError
            if (contactErr != null) {
                error = contactErr
                return@AttendXModalDialog
            }
            val list = subjects.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val f = existing?.copy(
                name = name, title = title, department = department, staffCode = staffCode,
                phone = phone.trim(), email = email.trim(), subjects = list, isActive = isActive
            ) ?: Faculty(
                name = name, title = title, department = department, staffCode = staffCode,
                phone = phone.trim(), email = email.trim(), subjects = list, isActive = isActive
            )
            error = onSave(f)
        },
        onDismiss = onDismiss,
        dismissOnClickOutside = false,
        testTag = "faculty_form_modal"
    ) {
        AttendXInlineError(errorText = error, testTag = "faculty_form_error")
        OutlinedTextField(value = name, onValueChange = { name = it; error = null }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = staffCode, onValueChange = { staffCode = it }, label = { Text("Staff Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = subjects, onValueChange = { subjects = it }, label = { Text("Subjects (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = com.attendx.nova.data.ProfileValidation.filterPhoneInput(it) },
            label = { Text("Phone") },
            singleLine = true,
            isError = phoneError != null,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
            modifier = Modifier
                .fillMaxWidth()
                .fieldValidationSemantics(phoneError)
        )
        AttendXInlineError(errorText = phoneError, testTag = "faculty_phone_error")
        OutlinedTextField(
            value = email,
            onValueChange = { email = com.attendx.nova.data.ProfileValidation.filterEmailInput(it) },
            label = { Text("Email") },
            singleLine = true,
            isError = emailError != null,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .fieldValidationSemantics(emailError)
        )
        AttendXInlineError(errorText = emailError, testTag = "faculty_email_error")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = isActive, onCheckedChange = { isActive = it })
            Text("Currently Active")
        }
    }
}
