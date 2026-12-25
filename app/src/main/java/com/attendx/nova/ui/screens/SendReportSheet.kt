package com.attendx.nova.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.AttendanceReportBuilder
import com.attendx.nova.data.AttendanceReportPayload
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendReportSheet(
    payload: AttendanceReportPayload,
    profile: ClassProfile,
    onDismiss: () -> Unit,
    onSaveSessionFirst: (() -> Unit)? = null,
    onOpenEditProfile: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val whatsAppTarget = remember(profile.tutorPhone, payload.message) {
        AttendanceReportBuilder.buildWhatsAppTarget(profile.tutorPhone, payload.message)
    }
    val mailtoTarget = remember(profile.tutorEmail, payload.emailSubject, payload.message) {
        AttendanceReportBuilder.buildMailtoTarget(profile.tutorEmail, payload.emailSubject, payload.message)
    }

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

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
            // Header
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
                            .background(ext.accentContainer.copy(alpha = 0.35f))
                            .border(1.dp, ext.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = ext.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            "Send Attendance Report",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Text(
                            "${payload.dateLabel} • ${payload.periodLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.subtleFill)
                        .testTag("send_report_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close report preview", tint = ext.textPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = if (payload.absentCount == 0) "No absentees" else "${payload.absentCount} Absent",
                        color = if (payload.absentCount == 0) StatusPresent else StatusAbsent
                    )
                    StatusPill(
                        text = if (payload.onDutyCount == 0) "No On Duty" else "${payload.onDutyCount} On Duty",
                        color = if (payload.onDutyCount == 0) ext.textSecondary else StatusOnDuty
                    )
                    if (payload.unmarkedCount > 0) {
                        StatusPill(
                            text = "${payload.unmarkedCount} Unmarked (excluded)",
                            color = StatusLeave
                        )
                    }
                    if (payload.isLocked) {
                        StatusPill(
                            text = "Locked",
                            color = StatusPresent,
                            icon = Icons.Rounded.Lock
                        )
                    }
                }

                // Unsaved Draft Warning Banner
                if (payload.hasUnsavedDraft) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StatusLeave.copy(alpha = 0.14f))
                            .border(1.dp, StatusLeave.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("send_report_draft_warning"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusLeave,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Unsaved draft changes included",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.textPrimary
                            )
                            Text(
                                "This preview reflects your current unsaved marks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        if (onSaveSessionFirst != null) {
                            TextButton(
                                onClick = onSaveSessionFirst,
                                modifier = Modifier.testTag("send_report_save_first_button")
                            ) {
                                Text("Save", color = StatusLeave, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Empty/Unmarked guidance
                if (payload.markedCount == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.accent.copy(alpha = 0.12f))
                            .border(1.dp, ext.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Text(
                            "No attendance marked for this session yet. Unmarked students are not counted as absent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary
                        )
                    }
                }

                // Preview Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ext.backgroundBottom.copy(alpha = 0.78f))
                        .border(1.dp, ext.glassBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "MESSAGE PREVIEW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            ),
                            color = ext.accent
                        )
                        Text(
                            "Tap text to select",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                    SelectionContainer {
                        Text(
                            text = payload.message,
                            style = MonoNumericStyle.copy(fontSize = 13.sp, lineHeight = 20.sp),
                            color = ext.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send_report_preview_text")
                        )
                    }
                }

                // Tutor Contact Readiness Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ext.subtleFill)
                        .border(1.dp, ext.glassBorder.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.tutorName.ifBlank { "Tutor contact not set" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.textPrimary
                            )
                            Text(
                                text = "Phone: ${profile.tutorPhone.ifBlank { "Missing" }} • Email: ${profile.tutorEmail.ifBlank { "Missing" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        TextButton(
                            onClick = onOpenEditProfile,
                            modifier = Modifier.testTag("send_report_edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Profile", color = ext.accent)
                        }
                    }
                    if (whatsAppTarget.error != null) {
                        Text(
                            "WhatsApp: ${whatsAppTarget.error}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusLeave
                        )
                    } else if (whatsAppTarget.warning != null) {
                        Text(
                            whatsAppTarget.warning,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusLeave
                        )
                    }
                    if (mailtoTarget.error != null) {
                        Text(
                            "Email: ${mailtoTarget.error}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusLeave
                        )
                    }
                }

                // Inline delivery / fallback feedback
                feedbackMessage?.let { msg ->
                    val color = if (feedbackIsError) StatusAbsent else StatusPresent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(color.copy(alpha = 0.14f))
                            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("send_report_feedback"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (feedbackIsError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                    }
                }

                // Primary External Draft Actions (Never auto-sends)
                Text(
                    "Opens your chosen app with a draft to review. AttendX Nova never auto-sends messages or transmits data to a server.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            // WhatsApp & Email Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val uriString = whatsAppTarget.uriString
                        if (uriString == null) {
                            feedbackIsError = true
                            feedbackMessage = "${whatsAppTarget.error ?: "Invalid tutor phone."} Tap Edit Profile or use Share."
                            return@Button
                        }
                        val opened = launchWhatsAppDraft(context, uriString)
                        if (opened) {
                            feedbackIsError = false
                            feedbackMessage = "Opened WhatsApp draft. Review and tap Send in WhatsApp."
                        } else {
                            feedbackIsError = true
                            feedbackMessage = "WhatsApp is not available on this device. Use Share or Copy instead."
                        }
                    },
                    enabled = whatsAppTarget.uriString != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF16A34A),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF16A34A).copy(alpha = 0.28f),
                        disabledContentColor = Color.White.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_report_whatsapp_button")
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }

                Button(
                    onClick = {
                        val uriString = mailtoTarget.uriString
                        if (uriString == null) {
                            feedbackIsError = true
                            feedbackMessage = "${mailtoTarget.error ?: "Invalid tutor email."} Tap Edit Profile or use Share."
                            return@Button
                        }
                        val opened = launchEmailDraft(context, uriString)
                        if (opened) {
                            feedbackIsError = false
                            feedbackMessage = "Opened email draft. Review and tap Send in your email app."
                        } else {
                            feedbackIsError = true
                            feedbackMessage = "No email app found on this device. Use Share or Copy instead."
                        }
                    },
                    enabled = mailtoTarget.uriString != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.accentContainer,
                        contentColor = Color.White,
                        disabledContainerColor = ext.accentContainer.copy(alpha = 0.28f),
                        disabledContentColor = Color.White.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_report_email_button")
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Email", maxLines = 1)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Copy, Share Fallback & Cancel Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Attendance Report", payload.message))
                        feedbackIsError = false
                        feedbackMessage = "Report copied to clipboard."
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_report_copy_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Copy", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val shared = launchSystemShareSheet(context, payload.emailSubject, payload.message)
                        if (shared) {
                            feedbackIsError = false
                            feedbackMessage = "Opened Android Share sheet."
                        } else {
                            feedbackIsError = true
                            feedbackMessage = "No compatible share app found. Copy the report text above."
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_report_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share", maxLines = 1)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("send_report_cancel_button")
                ) {
                    Text("Cancel", color = ext.textSecondary)
                }
            }
        }
    }
}

internal fun launchWhatsAppDraft(context: Context, waUriString: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

internal fun launchEmailDraft(context: Context, mailtoUriString: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

internal fun launchSystemShareSheet(context: Context, subject: String, body: String): Boolean {
    return try {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Attendance Report").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}
