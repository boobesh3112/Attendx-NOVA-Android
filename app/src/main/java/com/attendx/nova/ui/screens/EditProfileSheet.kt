package com.attendx.nova.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.PhotoDecodeResult
import com.attendx.nova.data.ProfilePhotoStorage
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.ProfileAvatar
import com.attendx.nova.ui.components.fieldValidationSemantics
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent

/**
 * Dark-glass Edit Profile bottom sheet matching Stitch Designs/dashboard_edit_profile/screen.png.
 * Reused by both HomeDashboardScreen and SettingsScreen.
 * Uses zero-permission Android Photo Picker (PickVisualMedia) + circular crop modal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    profile: ClassProfile,
    avatarVersion: Int = 0,
    onDismiss: () -> Unit,
    onSave: (ClassProfile, avatarChanged: Boolean) -> Unit
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(profile) { mutableStateOf(profile.repName) }
    var roll by remember(profile) { mutableStateOf(profile.repRoll) }
    var email by remember(profile) { mutableStateOf(profile.repEmail) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var institution by remember(profile) { mutableStateOf(profile.institution) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var branch by remember(profile) { mutableStateOf(profile.branch) }
    var semester by remember(profile) { mutableStateOf(profile.semester) }
    var studyYear by remember(profile) { mutableStateOf(profile.year.ifBlank { "1st Year" }) }
    var section by remember(profile) { mutableStateOf(profile.section) }
    var className by remember(profile) { mutableStateOf(profile.className) }
    var academicYearStart by remember(profile) { mutableIntStateOf(profile.academicYearStart) }
    var academicYearEnd by remember(profile) { mutableIntStateOf(profile.academicYearEnd) }
    var tutorName by remember(profile) { mutableStateOf(profile.tutorName) }
    var tutorPhone by remember(profile) { mutableStateOf(profile.tutorPhone) }
    var tutorEmail by remember(profile) { mutableStateOf(profile.tutorEmail) }
    var localPhotoPath by remember(profile) { mutableStateOf(profile.photoPath) }
    var localAvatarVersion by remember { mutableIntStateOf(avatarVersion) }
    var avatarModified by remember { mutableStateOf(false) }

    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var showAcademicYearModal by remember { mutableStateOf(false) }
    var validationAttempted by remember { mutableStateOf(false) }

    val emailError = if (validationAttempted || email.isNotBlank()) ProfileValidation.validateEmail(email) else null
    val phoneError = if (validationAttempted || phone.isNotBlank()) ProfileValidation.validatePhone(phone, "Rep phone") else null
    val tutorPhoneError = if (validationAttempted || tutorPhone.isNotBlank()) ProfileValidation.validatePhone(tutorPhone, "Tutor phone") else null
    val tutorEmailError = if (validationAttempted || tutorEmail.isNotBlank()) ProfileValidation.validateEmail(tutorEmail) else null
    val ayError = ProfileValidation.validateAcademicYearRange(academicYearStart, academicYearEnd)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoError = null
        when (val decoded = ProfilePhotoStorage.decodeSampledOriented(context, uri)) {
            is PhotoDecodeResult.Success -> {
                pendingCropBitmap?.recycle()
                pendingCropBitmap = decoded.bitmap
            }
            is PhotoDecodeResult.Error -> {
                photoError = decoded.message
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ext.accent,
        unfocusedBorderColor = ext.glassBorder,
        focusedContainerColor = ext.backgroundBottom.copy(alpha = 0.7f),
        unfocusedContainerColor = ext.backgroundBottom.copy(alpha = 0.55f),
        focusedTextColor = ext.textPrimary,
        unfocusedTextColor = ext.textPrimary,
        focusedLabelColor = ext.accent,
        unfocusedLabelColor = ext.textSecondary,
        errorBorderColor = StatusAbsent,
        errorLabelColor = StatusAbsent
    )

    val initialsPreview = remember(name) {
        name.trim().split(Regex("\\s+")).mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "CR" }
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Edit Profile", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
                    Text("Update ClassRep & academic details", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.subtleFill)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close edit profile", tint = ext.textPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Scrollable Form
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ext.backgroundBottom.copy(alpha = 0.6f))
                        .border(1.dp, ext.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProfileAvatar(
                            photoPath = localPhotoPath,
                            initials = initialsPreview,
                            size = 54.dp,
                            avatarVersion = localAvatarVersion
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Profile Photo", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ext.textPrimary)
                            Text("Stored locally • Not included in JSON backups", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = ext.textSecondary)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("edit_profile_photo_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (localPhotoPath.isNotBlank()) "Replace" else "Change")
                        }
                    }
                    if (localPhotoPath.isNotBlank()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = {
                                    ProfilePhotoStorage.removeSavedAvatar(context, localPhotoPath)
                                    localPhotoPath = ""
                                    localAvatarVersion++
                                    avatarModified = true
                                },
                                modifier = Modifier.testTag("edit_profile_remove_photo")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = StatusAbsent, modifier = Modifier.size(16.dp))
                                Text(" Remove photo", color = StatusAbsent)
                            }
                        }
                    }
                    AttendXInlineError(
                        errorText = photoError,
                        testTag = "edit_profile_photo_error"
                    )
                }

                // PERSONAL
                SectionHeader("PERSONAL")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )
                OutlinedTextField(
                    value = roll,
                    onValueChange = { roll = it },
                    label = { Text("Roll Number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = ProfileValidation.filterEmailInput(it) },
                            label = { Text("Rep Email") },
                            singleLine = true,
                            isError = emailError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fieldValidationSemantics(emailError)
                        )
                        AttendXInlineError(errorText = emailError, testTag = "edit_profile_email_error")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = ProfileValidation.filterPhoneInput(it) },
                            label = { Text("Rep Phone") },
                            singleLine = true,
                            isError = phoneError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fieldValidationSemantics(phoneError)
                                .testTag("edit_profile_phone_input")
                        )
                        AttendXInlineError(errorText = phoneError, testTag = "edit_profile_phone_error")
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f))

                // ACADEMIC / CLASS
                SectionHeader("ACADEMIC / CLASS")
                OutlinedTextField(
                    value = institution,
                    onValueChange = { institution = it },
                    label = { Text("College / Institution") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("Department") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = branch,
                        onValueChange = { branch = it },
                        label = { Text("Branch / Degree") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = semester,
                        onValueChange = { semester = it },
                        label = { Text("Semester") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = section,
                        onValueChange = { section = it },
                        label = { Text("Section") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Study Year chips (kept strictly independent from Academic Year batch range)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Study Year", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year").forEach { yr ->
                            val selected = studyYear.equals(yr, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) ext.accentContainer else ext.subtleFill)
                                    .border(1.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                    .clickable { studyYear = yr }
                                    .padding(horizontal = 14.dp)
                                    .testTag("study_year_${yr.take(1)}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(yr, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else ext.textPrimary)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it },
                        label = { Text("Class Name") },
                        placeholder = { Text("e.g. AIDS102") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_profile_class_name_input")
                    )
                    val ayText = ProfileValidation.formatAcademicYearRange(academicYearStart, academicYearEnd).ifBlank { "Set range" }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Academic Year", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ext.backgroundBottom.copy(alpha = 0.6f))
                                .border(1.dp, if (ayError != null) StatusAbsent else ext.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { showAcademicYearModal = true }
                                .padding(horizontal = 12.dp)
                                .testTag("edit_profile_academic_year_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = ayText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (academicYearStart > 0) ext.textPrimary else ext.textSecondary
                            )
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick academic year", tint = ext.accent, modifier = Modifier.size(18.dp))
                        }
                        AttendXInlineError(errorText = ayError, testTag = "edit_profile_ay_error")
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f))

                // TUTOR
                SectionHeader("TUTOR")
                OutlinedTextField(
                    value = tutorName,
                    onValueChange = { tutorName = it },
                    label = { Text("Tutor / Advisor Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = tutorPhone,
                            onValueChange = { tutorPhone = ProfileValidation.filterPhoneInput(it) },
                            label = { Text("Tutor Phone") },
                            singleLine = true,
                            isError = tutorPhoneError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fieldValidationSemantics(tutorPhoneError)
                                .testTag("edit_profile_tutor_phone_input")
                        )
                        AttendXInlineError(errorText = tutorPhoneError, testTag = "edit_profile_tutor_phone_error")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = tutorEmail,
                            onValueChange = { tutorEmail = ProfileValidation.filterEmailInput(it) },
                            label = { Text("Tutor Email (opt.)") },
                            singleLine = true,
                            isError = tutorEmailError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fieldValidationSemantics(tutorEmailError)
                        )
                        AttendXInlineError(errorText = tutorEmailError, testTag = "edit_profile_tutor_email_error")
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(10.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_profile_cancel")
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        validationAttempted = true
                        val hasError = listOfNotNull(
                            ProfileValidation.validateEmail(email),
                            ProfileValidation.validatePhone(phone, "Rep phone"),
                            ProfileValidation.validatePhone(tutorPhone, "Tutor phone"),
                            ProfileValidation.validateEmail(tutorEmail),
                            ProfileValidation.validateAcademicYearRange(academicYearStart, academicYearEnd)
                        ).isNotEmpty()
                        if (hasError) return@Button
                        onSave(
                            profile.copy(
                                repName = name.trim().ifBlank { "Class Representative" },
                                repRoll = roll.trim(),
                                repEmail = email.trim(),
                                phone = phone.trim(),
                                institution = institution.trim(),
                                department = department.trim(),
                                branch = branch.trim(),
                                semester = semester.trim().ifBlank { "Semester 1" },
                                year = studyYear.trim().ifBlank { "1st Year" },
                                section = section.trim().ifBlank { "Section A" },
                                className = className.trim(),
                                academicYearStart = academicYearStart,
                                academicYearEnd = academicYearEnd,
                                tutorName = tutorName.trim(),
                                tutorPhone = tutorPhone.trim(),
                                tutorEmail = tutorEmail.trim(),
                                photoPath = localPhotoPath
                            ),
                            avatarModified
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.textPrimary, contentColor = ext.backgroundBottom),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("edit_profile_save")
                ) {
                    Text("Save Changes", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }

    pendingCropBitmap?.let { bitmap ->
        PhotoCropModal(
            sourceBitmap = bitmap,
            onCancel = {
                bitmap.recycle()
                pendingCropBitmap = null
            },
            onConfirmCrop = { zoom, ox, oy ->
                val result = ProfilePhotoStorage.saveCroppedAvatar(context, bitmap, zoom, ox, oy)
                bitmap.recycle()
                pendingCropBitmap = null
                result.onSuccess { savedPath ->
                    localPhotoPath = savedPath
                    localAvatarVersion++
                    avatarModified = true
                    photoError = null
                }.onFailure { err ->
                    photoError = err.message ?: "Failed to save cropped photo."
                }
            }
        )
    }

    if (showAcademicYearModal) {
        AcademicYearModal(
            initialStartYear = academicYearStart,
            initialEndYear = academicYearEnd,
            onDismiss = { showAcademicYearModal = false },
            onConfirm = { start, end ->
                academicYearStart = start
                academicYearEnd = end
                showAcademicYearModal = false
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val ext = LocalAttendXColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
        color = ext.accent
    )
}
