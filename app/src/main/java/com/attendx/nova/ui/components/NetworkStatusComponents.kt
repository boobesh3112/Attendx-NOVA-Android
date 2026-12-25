package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendx.nova.data.BackendReachability
import com.attendx.nova.data.DeviceConnectivity
import com.attendx.nova.data.NetworkStatusState
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Compact header-level network status bubble showing icon + text + subtle status ring.
 * Never obscures the bottom dock, Nova Chat FAB, or screen actions.
 */
@Composable
fun NetworkStatusBubble(
    status: NetworkStatusState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val color = when (status.connectivity) {
        DeviceConnectivity.ONLINE -> StatusPresent
        DeviceConnectivity.OFFLINE -> StatusLeave
        DeviceConnectivity.CHECKING -> ext.accent
        DeviceConnectivity.ERROR -> StatusAbsent
    }

    val pulseScale = if (animMode != AnimationMode.OFF && status.connectivity == DeviceConnectivity.ONLINE) {
        val infinite = rememberInfiniteTransition(label = "net_pulse")
        val s by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
            label = "net_pulse_scale"
        )
        s
    } else 1f

    val pulseAlpha = if (animMode != AnimationMode.OFF && status.connectivity == DeviceConnectivity.ONLINE) {
        val infinite = rememberInfiniteTransition(label = "net_pulse_a")
        val a by infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
            label = "net_pulse_alpha"
        )
        a
    } else 0f

    val icon = when (status.connectivity) {
        DeviceConnectivity.ONLINE -> Icons.Rounded.CloudDone
        DeviceConnectivity.OFFLINE -> Icons.Rounded.CloudOff
        DeviceConnectivity.CHECKING -> Icons.Rounded.Sync
        DeviceConnectivity.ERROR -> Icons.Rounded.ErrorOutline
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Network status: ${status.shortBadgeLabel}. Tap for details."
            }
            .testTag("network_status_bubble"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f))
                .border(1.dp, color.copy(alpha = 0.42f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                if (pulseAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(color.copy(alpha = pulseAlpha))
                    )
                }
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        val ms = if (animMode == AnimationMode.OFF) 0 else 180
                        fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))
                    },
                    label = "net_icon"
                ) { ic ->
                    Icon(ic, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = status.shortBadgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dark-glass Network Status dialog modeled after Stitch Designs/dashboard_network_status/screen.png,
 * strictly honest about device connectivity vs backend/AI reachability.
 * Never claims "All records synced" or "API Configured".
 */
@Composable
fun NetworkStatusDialog(
    status: NetworkStatusState,
    studentsCount: Int,
    sessionsCount: Int,
    lastBackupMs: Long,
    onRecheck: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val statusColor = when (status.connectivity) {
        DeviceConnectivity.ONLINE -> StatusPresent
        DeviceConnectivity.OFFLINE -> StatusLeave
        DeviceConnectivity.CHECKING -> ext.accent
        DeviceConnectivity.ERROR -> StatusAbsent
    }
    val statusIcon = when (status.connectivity) {
        DeviceConnectivity.ONLINE -> Icons.Rounded.CloudDone
        DeviceConnectivity.OFFLINE -> Icons.Rounded.CloudOff
        DeviceConnectivity.CHECKING -> Icons.Rounded.Sync
        DeviceConnectivity.ERROR -> Icons.Rounded.ErrorOutline
    }
    val lastCheckedText = if (status.lastCheckedMs > 0L) {
        Instant.ofEpochMilli(status.lastCheckedMs)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(DateTimeFormatter.ofPattern("hh:mm:ss a"))
    } else "Not checked"
    val lastBackupText = if (lastBackupMs > 0L) {
        Instant.ofEpochMilli(lastBackupMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("MMM dd, yyyy"))
    } else "Never"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = ext.glassSurfaceElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, ext.glassBorder),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(24.dp))
                        Text("Network Status", style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.subtleFill)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close network status", tint = ext.textPrimary)
                    }
                }

                // Read-only honest indicator pills (Online vs Offline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ext.backgroundBottom.copy(alpha = 0.7f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusSegmentPill(
                        label = "Online",
                        active = status.isOnline,
                        activeColor = ext.accentContainer,
                        modifier = Modifier.weight(1f)
                    )
                    StatusSegmentPill(
                        label = "Offline",
                        active = status.connectivity == DeviceConnectivity.OFFLINE,
                        activeColor = StatusLeave.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Details card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ext.backgroundBottom.copy(alpha = 0.55f))
                        .border(1.dp, ext.glassBorder.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusDetailRow(
                        label = "Device Network",
                        value = when (status.connectivity) {
                            DeviceConnectivity.ONLINE -> "${status.transportLabel}${if (status.isValidatedInternet) " • Validated" else " • Unvalidated"}"
                            DeviceConnectivity.OFFLINE -> "Disconnected"
                            DeviceConnectivity.CHECKING -> "Checking…"
                            DeviceConnectivity.ERROR -> "Error"
                        },
                        valueColor = statusColor,
                        badge = true
                    )
                    StatusDetailRow(
                        label = "Storage Mode",
                        value = "Local Only ($studentsCount stu / $sessionsCount sess)",
                        valueColor = ext.textPrimary
                    )
                    StatusDetailRow(
                        label = "Cloud Sync",
                        value = "Not Connected",
                        valueColor = StatusLeave
                    )
                    StatusDetailRow(
                        label = "Nova AI Backend",
                        value = when (status.backendStatus) {
                            BackendReachability.NOT_CONFIGURED -> "Not Configured"
                            BackendReachability.OFFLINE -> "Unavailable Offline"
                            BackendReachability.REACHABLE -> "Reachable"
                        },
                        valueColor = StatusLeave
                    )
                    StatusDetailRow(
                        label = "Last Checked",
                        value = lastCheckedText,
                        valueColor = ext.textSecondary,
                        mono = true
                    )
                    StatusDetailRow(
                        label = "Last JSON Backup",
                        value = lastBackupText,
                        valueColor = ext.textSecondary,
                        mono = true
                    )
                }

                Text(
                    text = status.detailedStatusSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onRecheck,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("network_recheck_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check Again", maxLines = 1)
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        color = ext.textPrimary,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("network_done_button")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                            Text("Done", style = MaterialTheme.typography.labelLarge, color = ext.backgroundBottom)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { onDismiss(); onOpenSettings() }) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage Local Backups")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusSegmentPill(
    label: String,
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) activeColor else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Color.White else ext.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusDetailRow(
    label: String,
    value: String,
    valueColor: Color,
    badge: Boolean = false,
    mono: Boolean = false
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        Spacer(Modifier.width(12.dp))
        if (badge) {
            StatusPill(text = value, color = valueColor)
        } else {
            Text(
                text = value,
                style = if (mono) MonoNumericStyle.copy(fontSize = 12.sp) else MaterialTheme.typography.labelMedium,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
