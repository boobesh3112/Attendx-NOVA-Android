package com.attendx.nova.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.PhotoDecodeResult
import com.attendx.nova.data.ProfilePhotoStorage
import com.attendx.nova.data.orEmDash
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.ProfileAvatar
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent

/**
 * Account subpage matching Reference Image 2.
 * Shows centered circular avatar with camera edit badge, Edit Profile action,
 * and complete personal/academic/tutor information rows with em-dash fallbacks.
 */
@Composable
fun SettingsAccountScreen(
    profile: ClassProfile,
    avatarVersion: Int,
    onBack: () -> Unit,
    onUpdateProfile: (ClassProfile, Boolean) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    var showEditProfile by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }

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
            is PhotoDecodeResult.Error -> photoError = decoded.message
        }
    }

    SettingsSubpageScaffold(
        title = "Account",
        subtitle = "Profile & class representative details",
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_account_screen"
    ) {
        // Centered Avatar Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ext.accentContainer.copy(alpha = 0.24f),
                                AccentPink.copy(alpha = 0.08f),
                                ext.glassSurface
                            )
                        )
                    )
                    .border(1.dp, ext.glassBorder, RoundedCornerShape(24.dp))
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        ProfileAvatar(
                            photoPath = profile.photoPath,
                            initials = profile.initials,
                            size = 96.dp,
                            borderWidth = 3.dp,
                            initialsStyle = MaterialTheme.typography.headlineLarge,
                            avatarVersion = avatarVersion
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .semantics { contentDescription = "Change profile photo" }
                                .testTag("account_avatar_camera_button"),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(ext.accentContainer)
                                    .border(2.dp, ext.glassSurfaceElevated, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = profile.repName.orEmDash(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.textPrimary
                    )
                    StatusPill(text = "Class Representative", color = ext.accent)

                    if (photoError != null) {
                        SettingsInfoBanner(text = photoError.orEmpty(), tint = StatusAbsent)
                    }

                    Button(
                        onClick = { showEditProfile = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accentContainer,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("account_edit_profile_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Edit Profile")
                    }
                }
            }
        }

        // Personal Details
        item {
            SettingsSectionLabel("Personal & Contact")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                AccountInfoRow(Icons.Rounded.Email, "Email", profile.repEmail.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Phone, "Phone", profile.phone.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Badge, "Roll Number", profile.repRoll.orEmDash())
            }
        }

        // Academic Details
        item {
            SettingsSectionLabel("Academic Details")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                AccountInfoRow(Icons.Rounded.School, "College", profile.institution.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Class, "Department", profile.department.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Person, "Branch", profile.branch.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.CalendarMonth, "Study Year", profile.year.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.CalendarMonth, "Academic Year", profile.academicYearLabel.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Class, "Semester", profile.semester.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Class, "Class", listOf(profile.className, profile.section).filter { it.isNotBlank() }.joinToString(" • ").orEmDash())
            }
        }

        // Tutor Contact Details
        item {
            SettingsSectionLabel("Tutor / Advisor")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                AccountInfoRow(Icons.Rounded.SupervisorAccount, "Tutor Name", profile.tutorName.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Phone, "Tutor Phone", profile.tutorPhone.orEmDash())
                AccountDivider()
                AccountInfoRow(Icons.Rounded.Email, "Tutor Email", profile.tutorEmail.orEmDash())
            }
        }

        item {
            SettingsInfoBanner(
                text = "Your profile photo is cropped and stored locally in app-private storage (not included in portable JSON backups)."
            )
        }
    }

    if (showEditProfile) {
        EditProfileSheet(
            profile = profile,
            avatarVersion = avatarVersion,
            onDismiss = { showEditProfile = false },
            onSave = { updated, avatarChanged ->
                onUpdateProfile(updated, avatarChanged)
                showEditProfile = false
            }
        )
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
                    photoError = null
                    onUpdateProfile(profile.copy(photoPath = savedPath), true)
                }.onFailure { err ->
                    photoError = err.message ?: "Failed to save cropped photo."
                }
            }
        )
    }
}

@Composable
private fun AccountInfoRow(icon: ImageVector, label: String, value: String) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ext.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = ext.textPrimary
            )
        }
    }
}

@Composable
private fun AccountDivider() {
    HorizontalDivider(color = LocalAttendXColors.current.glassBorder.copy(alpha = 0.35f))
}
