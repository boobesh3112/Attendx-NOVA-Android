package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.ProfileAvatar
import com.attendx.nova.ui.components.SettingsHubRowCard
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState

/**
 * Profile / Settings hub matching Reference Image 1 in dark plum glassmorphic style.
 * Surfaces all 8 dedicated subpages and keeps the 5-tab navigation contract intact.
 */
@Composable
fun SettingsScreen(
    state: AttendXUiState,
    onUpdateProfile: (ClassProfile, Boolean) -> Unit,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    onGoHome: () -> Unit,
    onSignOutKeepData: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    var showEditProfile by remember { mutableStateOf(false) }
    var showLogoutInfo by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(animMode == AnimationMode.OFF) }
    LaunchedEffect(Unit) { visible = true }

    val activeCompanion = remember(state.preferences.aiCompanionId) {
        CompanionStyle.fromId(state.preferences.aiCompanionId)
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_hub_screen")
    ) {
        // Hub Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = ext.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Your account & settings hub",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }
        }

        // Featured Profile Card
        item {
            AnimatedVisibility(
                visible = visible,
                enter = if (animMode == AnimationMode.OFF) fadeIn(tween(0))
                else fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 10 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    ext.accentContainer.copy(alpha = 0.22f),
                                    AccentPink.copy(alpha = 0.08f),
                                    ext.glassSurface
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(ext.accent.copy(alpha = 0.55f), ext.glassBorder)),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProfileAvatar(
                            photoPath = state.profile.photoPath,
                            initials = state.profile.initials,
                            size = 62.dp,
                            borderWidth = 2.dp,
                            avatarVersion = state.avatarVersion
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = state.profile.repName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(text = "Class Rep", color = ext.accent)
                            }
                            Text(
                                text = state.profile.repEmail.ifBlank { "No email set" },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showEditProfile = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = ext.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Edit", color = ext.textPrimary)
                        }
                    }
                }
            }
        }

        // Exact 8 ordered Settings Hub cards per Reference Image 1
        item {
            SettingsHubRowCard(
                title = "Account",
                subtitle = "Profile • Email • College",
                icon = Icons.Rounded.Person,
                accent = ext.accent,
                testTag = "settings_card_account",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_ACCOUNT) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "Security",
                subtitle = "PIN • Pattern • Biometrics",
                icon = Icons.Rounded.Lock,
                accent = if (state.securityState.pinConfigured) StatusPresent else StatusLeave,
                statusText = if (state.securityState.pinConfigured) "Protected" else "Setup",
                statusColor = if (state.securityState.pinConfigured) StatusPresent else StatusLeave,
                testTag = "settings_card_security",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_SECURITY) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "Appearance",
                subtitle = "Theme • Animations • Sound",
                icon = Icons.Rounded.Palette,
                accent = AccentPink,
                statusText = state.themeMode.label,
                statusColor = AccentPink,
                testTag = "settings_card_appearance",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_APPEARANCE) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "Notifications",
                subtitle = "Push • Alerts • Reminders",
                icon = Icons.Rounded.Notifications,
                accent = StatusInfo,
                testTag = "settings_card_notifications",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_NOTIFICATIONS) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "AI Companion",
                subtitle = "Assistant • Voice • Style",
                icon = Icons.Rounded.AutoAwesome,
                accent = Color(activeCompanion.accentHex),
                statusText = activeCompanion.displayName,
                statusColor = Color(activeCompanion.accentHex),
                testTag = "settings_card_ai_companion",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_AI_COMPANION) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "Data & Backup",
                subtitle = "Backup • Restore • Timetable",
                icon = Icons.Rounded.Backup,
                accent = StatusPresent,
                testTag = "settings_card_data_backup",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_DATA_BACKUP) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "Storage",
                subtitle = "Usage • Cache • Optimize",
                icon = Icons.Rounded.Storage,
                accent = StatusInfo,
                testTag = "settings_card_storage",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_STORAGE) }
            )
        }
        item {
            SettingsHubRowCard(
                title = "About AttendX",
                subtitle = "Version • Developer • Social",
                icon = Icons.Rounded.Info,
                accent = ext.accent,
                testTag = "settings_card_about",
                onClick = { onOpenSecondary(SecondaryRoute.SETTINGS_ABOUT) }
            )
        }

        // Honest Logout button at bottom
        item {
            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = { showLogoutInfo = true },
                shape = RoundedCornerShape(18.dp),
                color = StatusAbsent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("settings_logout_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = StatusAbsent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Logout",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusAbsent
                    )
                }
            }
            Text(
                text = "Active session: ${state.authSession.mode.label} • Local records stay preserved on sign-out",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    if (showEditProfile) {
        EditProfileSheet(
            profile = state.profile,
            avatarVersion = state.avatarVersion,
            onDismiss = { showEditProfile = false },
            onSave = { updated, avatarChanged ->
                onUpdateProfile(updated, avatarChanged)
                showEditProfile = false
            }
        )
    }

    if (showLogoutInfo) {
        AlertDialog(
            onDismissRequest = { showLogoutInfo = false },
            title = { Text("Sign Out of Current Session?") },
            text = {
                Text(
                    "Session mode: ${state.authSession.mode.label}\n\n" +
                        "Signing out returns you to the Sign In screen. All your students, faculty, schedules, " +
                        "holidays, and attendance records will remain safely preserved on this device."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showLogoutInfo = false; onSignOutKeepData() },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent, contentColor = Color.White),
                    modifier = Modifier.testTag("settings_confirm_logout_button")
                ) {
                    Text("Sign Out & Keep Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutInfo = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
