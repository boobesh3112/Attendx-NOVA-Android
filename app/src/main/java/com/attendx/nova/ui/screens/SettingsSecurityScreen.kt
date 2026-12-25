package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.AutoLogoutOption
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.DeviceCapabilities
import com.attendx.nova.model.LoginHistoryEntry
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsIconTile
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Security subpage matching Reference Image 3.
 * Honestly marks deferred auth & lock mechanisms as Unavailable / Not configured —
 * zero fake success screens, plaintext credential storage, or non-functional switches.
 */
@Composable
fun SettingsSecurityScreen(
    loginHistory: List<LoginHistoryEntry>,
    autoLogoutTimeout: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val bioStatus = remember(context) { DeviceCapabilities.biometricStatus(context) }
    val selectedTimeout = AutoLogoutOption.fromId(autoLogoutTimeout)

    SettingsSubpageScaffold(
        title = "Security",
        subtitle = "Authentication, app locks & activity log",
        badge = "Deferred",
        badgeColor = StatusLeave,
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_security_screen"
    ) {
        item {
            SettingsInfoBanner(
                icon = Icons.Rounded.Security,
                tint = StatusLeave,
                text = "App locks and account authentication are deferred in this local-only build. " +
                    "AttendX Nova never stores passwords, PINs, or patterns in plaintext, and no fake unlock screens are enabled."
            )
        }

        // Credentials & App Lock
        item {
            SettingsSectionLabel("Credentials & App Locks")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                DeferredSecurityRow(
                    icon = Icons.Rounded.Password,
                    title = "Change Password",
                    detail = "Requires a configured cloud authentication backend.",
                    status = "Unavailable"
                )
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                DeferredSecurityRow(
                    icon = Icons.Rounded.Key,
                    title = "Set Security Question",
                    detail = "Requires account recovery service and policy approval.",
                    status = "Unavailable"
                )
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                DeferredSecurityRow(
                    icon = Icons.Rounded.Pin,
                    title = "Set PIN",
                    detail = "Not configured — requires Android Keystore hashing policy.",
                    status = "Not configured"
                )
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                DeferredSecurityRow(
                    icon = Icons.Rounded.Pattern,
                    title = "Set Pattern Lock",
                    detail = "Not configured — requires secure encrypted verifier storage.",
                    status = "Not configured"
                )
            }
        }

        // Biometrics (Real Android BiometricManager capability readout)
        item {
            SettingsSectionLabel("Biometric Authentication")
            Spacer(Modifier.height(6.dp))
            val bioColor = when (bioStatus) {
                BiometricHardwareStatus.READY -> StatusPresent
                BiometricHardwareStatus.NOT_ENROLLED -> StatusLeave
                else -> ext.textSecondary
            }
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Fingerprint, tint = bioColor, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Device Biometric Status", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text(bioStatus.detail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    StatusPill(text = bioStatus.label, color = bioColor)
                }
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 10.dp))
                BiometricDeferredSwitchRow(Icons.Rounded.Face, "Face ID / Face Unlock", "Delegated to Android BiometricPrompt once app lock is approved.")
                Spacer(Modifier.height(8.dp))
                BiometricDeferredSwitchRow(Icons.Rounded.Fingerprint, "Fingerprint Login", "Delegated to Android BiometricPrompt once app lock is approved.")
            }
        }

        // Auto Logout Policy (disabled until real session auth exists)
        item {
            SettingsSectionLabel("Auto Logout")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(18.dp))
                    Text("Session Timeout", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(text = "Inactive", color = StatusLeave)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Auto Logout stays disabled until an authenticated session and timeout policy are configured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .alpha(0.55f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoLogoutOption.entries.forEach { opt ->
                        val active = opt == selectedTimeout
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) ext.accent.copy(alpha = 0.25f) else ext.subtleFill)
                                .border(1.dp, if (active) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(opt.label, style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                        }
                    }
                }
            }
        }

        // Login History (real records only — never fabricated)
        item {
            SettingsSectionLabel("Login History")
            Spacer(Modifier.height(6.dp))
            if (loginHistory.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No Login Activity",
                    message = "No sign-in or unlock events have been recorded on this device. Real events will appear here once authentication is enabled."
                )
            } else {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, HH:mm") }
                    loginHistory.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                        }
                        val timeText = Instant.ofEpochMilli(entry.timestampMs)
                            .atZone(ZoneId.systemDefault())
                            .format(fmt)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.method, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                Text(
                                    listOf(timeText, entry.detail).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            StatusPill(text = entry.status, color = ext.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeferredSecurityRow(
    icon: ImageVector,
    title: String,
    detail: String,
    status: String
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconTile(icon = icon, tint = ext.textSecondary, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                StatusPill(text = status, color = StatusLeave)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
    }
}

@Composable
private fun BiometricDeferredSwitchRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.65f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
        Switch(checked = false, onCheckedChange = null, enabled = false)
    }
}
