package com.attendx.nova.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.DeviceCapabilities
import com.attendx.nova.data.NotificationCapabilityState
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.ui.components.AttendXBanner
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsIconTile
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent

/**
 * Notifications subpage matching Reference Image 8.
 * Uses Android's real POST_NOTIFICATIONS runtime permission flow on API 33+,
 * and clearly distinguishes Enabled / Disabled / Permission Denied / Unavailable states.
 */
@Composable
fun SettingsNotificationsScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onUpdatePreferences: (AppPreferences.() -> AppPreferences) -> Unit,
    onOpenVoiceSuite: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    var permCheckTick by remember { mutableIntStateOf(0) }

    val capability = remember(context, preferences.pushNotificationsEnabled, permCheckTick) {
        DeviceCapabilities.notificationState(context, preferences.pushNotificationsEnabled)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permCheckTick++
        if (granted) {
            onUpdatePreferences { copy(pushNotificationsEnabled = true) }
        }
    }

    val badgeColor = when (capability) {
        NotificationCapabilityState.ENABLED -> StatusPresent
        NotificationCapabilityState.PERMISSION_DENIED -> StatusLeave
        NotificationCapabilityState.DISABLED -> ext.textSecondary
        NotificationCapabilityState.UNAVAILABLE -> StatusLeave
    }

    SettingsSubpageScaffold(
        title = "Notifications",
        subtitle = "Alerts, reminders & audio suite",
        badge = capability.label,
        badgeColor = badgeColor,
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_notifications_screen"
    ) {
        item {
            AttendXBanner(
                visible = capability == NotificationCapabilityState.PERMISSION_DENIED,
                title = "Notification permission denied",
                message = "AttendX Nova cannot grant Android notification permission on its own. Allow notifications in the system prompt or app settings.",
                severity = FeedbackSeverity.WARNING,
                actionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Grant Permission" else "System Settings",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                },
                testTag = "notifications_permission_banner"
            )
        }

        // Push Notifications Master Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(
                        icon = if (capability == NotificationCapabilityState.ENABLED) {
                            Icons.Rounded.NotificationsActive
                        } else Icons.Rounded.Notifications,
                        tint = StatusInfo,
                        size = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Push Notifications", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text(
                            when (capability) {
                                NotificationCapabilityState.ENABLED -> "Permission granted • Local preference enabled"
                                NotificationCapabilityState.PERMISSION_DENIED -> "Android notification permission is currently denied"
                                NotificationCapabilityState.DISABLED -> "Turned off • No notifications requested"
                                NotificationCapabilityState.UNAVAILABLE -> "Notification service unavailable on this device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    Switch(
                        checked = preferences.pushNotificationsEnabled && capability != NotificationCapabilityState.PERMISSION_DENIED,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                capability == NotificationCapabilityState.PERMISSION_DENIED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onUpdatePreferences { copy(pushNotificationsEnabled = enable) }
                                permCheckTick++
                            }
                        },
                        modifier = Modifier.testTag("notifications_push_switch")
                    )
                }

                if (capability == NotificationCapabilityState.PERMISSION_DENIED) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("notifications_request_permission_button")
                            ) {
                                Text("Grant Permission")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("System")
                        }
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 12.dp))

                // Granular alert preference rows
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Low Attendance Alerts", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Highlight students below ${preferences.lowAttendanceThreshold}%", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.lowAttendanceAlertEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(lowAttendanceAlertEnabled = it) } }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Period Reminders", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Preference saved; background scheduler not yet enabled", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.periodReminderEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(periodReminderEnabled = it) } }
                    )
                }
            }
        }

        // Voice Alerts & Audio Suite card
        item {
            SettingsSectionLabel("Voice Alerts & Audio Suite")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.RecordVoiceOver, tint = ext.accent, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Voice & Audio Controls", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            StatusPill(
                                text = if (preferences.voiceAlertsEnabled) "On" else "Off",
                                color = if (preferences.voiceAlertsEnabled) StatusPresent else ext.textSecondary
                            )
                        }
                        Text(
                            "Speed ${"%.2fx".format(preferences.ttsSpeed)} • Vol ${(preferences.ttsVolume * 100).toInt()}% • Greeting ${if (preferences.ttsGreetingEnabled) "on" else "off"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenVoiceSuite,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("notifications_configure_voice_button")
                ) {
                    Text("Configure Voice, Volume & Greetings")
                }
            }
        }

        // Honest delivery explanation banner
        item {
            SettingsInfoBanner(
                tint = StatusInfo,
                text = "Remote push notifications and background spoken alerts are not delivered in this local-only build. " +
                    "Granting permission only prepares Android notification access for future reminder delivery."
            )
        }
    }
}
