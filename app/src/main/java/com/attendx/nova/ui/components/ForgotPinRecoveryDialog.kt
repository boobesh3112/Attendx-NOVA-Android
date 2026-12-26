package com.attendx.nova.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.PinSetupStage
import com.attendx.nova.data.PinSetupState
import com.attendx.nova.model.PinRecoveryMethod
import com.attendx.nova.model.PinRecoveryUiState
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.delay

/**
 * Verified Forgot-PIN recovery dialog.
 * - Preserves all attendance records, students, timetable, profile, and settings.
 * - Requires real provider reauthentication (Google Credential Manager or linked Phone SMS OTP)
 *   when available; honestly explains when no recovery method is linked (no bypass).
 * - After verification, enforces explicit 4-digit or 6-digit PIN choice and confirmation.
 */
@Composable
fun ForgotPinRecoveryDialog(
    securityState: SecuritySetupState,
    recoveryState: PinRecoveryUiState,
    onStartGoogleVerify: () -> Unit,
    onSendPhoneCode: (isResend: Boolean) -> Unit,
    onVerifyPhoneCode: (smsCode: String) -> Unit,
    onCompleteReset: (newPin: String, confirm: String, expectedLength: Int) -> String?,
    onSwitchAccountKeepData: () -> Unit,
    onCancel: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val method = recoveryState.availability.method
    var smsCode by remember { mutableStateOf("") }
    var pinSetup by remember { mutableStateOf(PinSetupState()) }
    var recoveryLockSec by remember(securityState.recoveryLockedUntilMs) {
        mutableIntStateOf(securityState.recoveryLockoutRemainingSeconds())
    }

    LaunchedEffect(securityState.recoveryLockedUntilMs) {
        while (securityState.isRecoveryLockedOut()) {
            recoveryLockSec = securityState.recoveryLockoutRemainingSeconds()
            if (recoveryLockSec <= 0) break
            delay(1000L)
        }
        recoveryLockSec = 0
    }

    val isThrottled = recoveryLockSec > 0

    if (recoveryState.isIdentityVerified) {
        val chosenLength = pinSetup.selectedLength
        AttendXModalDialog(
            title = if (pinSetup.stage == PinSetupStage.CREATE) "Reset App PIN" else "Confirm New App PIN",
            severity = FeedbackSeverity.SUCCESS,
            confirmLabel = pinSetup.submitLabel,
            confirmEnabled = pinSetup.canSubmit,
            onConfirm = {
                val (nextState, saved) = pinSetup.advanceOrSave { p, c, len ->
                    onCompleteReset(p, c, len)
                }
                pinSetup = nextState
                if (saved) pinSetup = PinSetupState()
            },
            onDismiss = onCancel,
            dismissOnClickOutside = false,
            testTag = "forgot_pin_reset_modal"
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StatusPresent.copy(alpha = 0.14f))
                        .border(1.dp, StatusPresent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Identity verified. Your attendance data will stay untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusPresent
                    )
                }

                PinLengthSelector(
                    selectedLength = chosenLength,
                    onSelectLength = { len -> pinSetup = pinSetup.selectLength(len) }
                )
                if (!pinSetup.lengthChangedNotice.isNullOrBlank()) {
                    Text(
                        text = pinSetup.lengthChangedNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusLeave,
                        modifier = Modifier.testTag("recovery_pin_length_notice")
                    )
                }
                Text(
                    text = pinSetup.instructionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosenLength != null) ext.accent else ext.textSecondary,
                    modifier = Modifier.testTag("recovery_pin_instruction")
                )
                if (!pinSetup.warningMessage.isNullOrBlank()) {
                    Text(pinSetup.warningMessage!!, style = MaterialTheme.typography.bodySmall, color = StatusLeave)
                }
                PinKeypadWidget(
                    pinValue = pinSetup.activePin,
                    targetLength = chosenLength ?: 6,
                    minSubmitLength = chosenLength ?: 6,
                    showIndicators = chosenLength != null,
                    showSubmitButton = false,
                    enabled = chosenLength != null,
                    errorMessage = pinSetup.errorMessage,
                    onPinChange = { pinSetup = pinSetup.updateInput(it) },
                    onSubmit = {
                        val (nextState, saved) = pinSetup.advanceOrSave { p, c, len ->
                            onCompleteReset(p, c, len)
                        }
                        pinSetup = nextState
                        if (saved) pinSetup = PinSetupState()
                    }
                )
            }
        }
        return
    }

    when (method) {
        PinRecoveryMethod.NONE -> {
            AttendXModalDialog(
                title = "Forgot PIN / Recovery",
                severity = FeedbackSeverity.WARNING,
                confirmLabel = "Switch Account",
                onConfirm = onSwitchAccountKeepData,
                onDismiss = onCancel,
                testTag = "forgot_pin_modal"
            ) {
                Text(
                    text = recoveryState.availability.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }
        }

        PinRecoveryMethod.GOOGLE_REAUTH -> {
            AttendXModalDialog(
                title = "Recover App PIN",
                severity = FeedbackSeverity.INFO,
                confirmLabel = if (recoveryState.isBusy) "Verifying..." else "Verify with Google",
                confirmEnabled = !recoveryState.isBusy && !isThrottled,
                onConfirm = onStartGoogleVerify,
                onDismiss = onCancel,
                dismissEnabled = !recoveryState.isBusy,
                testTag = "forgot_pin_modal"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = recoveryState.availability.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                    if (recoveryState.availability.maskedTarget.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.subtleFill)
                                .border(1.dp, ext.glassBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Linked account: ${recoveryState.availability.maskedTarget}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ext.textPrimary
                            )
                        }
                    }
                    if (isThrottled) {
                        Text(
                            text = "Too many failed attempts. Try again in ${recoveryLockSec}s.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusLeave
                        )
                    }
                    if (recoveryState.isBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ext.accent)
                            Text("Waiting for Google verification...", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    AttendXInlineError(errorText = recoveryState.errorMessage, testTag = "forgot_pin_error")
                    if (!recoveryState.infoMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                            Text(recoveryState.infoMessage, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    TextButton(
                        onClick = onSwitchAccountKeepData,
                        enabled = !recoveryState.isBusy,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Switch Account Instead", color = ext.textSecondary)
                    }
                }
            }
        }

        PinRecoveryMethod.PHONE_SMS_REAUTH -> {
            val canVerifyCode = recoveryState.codeSent && smsCode.length == 6 && !recoveryState.isBusy && !isThrottled
            AttendXModalDialog(
                title = "Recover App PIN",
                severity = FeedbackSeverity.INFO,
                confirmLabel = if (!recoveryState.codeSent) {
                    if (recoveryState.isBusy) "Sending..." else "Send Code"
                } else {
                    if (recoveryState.isBusy) "Verifying..." else "Verify Code"
                },
                confirmEnabled = if (!recoveryState.codeSent) {
                    !recoveryState.isBusy && !isThrottled
                } else {
                    canVerifyCode
                },
                onConfirm = {
                    if (!recoveryState.codeSent) onSendPhoneCode(false) else onVerifyPhoneCode(smsCode)
                },
                onDismiss = onCancel,
                dismissEnabled = !recoveryState.isBusy,
                testTag = "forgot_pin_modal"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = recoveryState.availability.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                    if (recoveryState.availability.maskedTarget.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.subtleFill)
                                .border(1.dp, ext.glassBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Linked phone: ${recoveryState.availability.maskedTarget}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ext.textPrimary
                            )
                        }
                    }
                    if (recoveryState.codeSent) {
                        OutlinedTextField(
                            value = smsCode,
                            onValueChange = { raw -> smsCode = raw.filter { it.isDigit() }.take(6) },
                            label = { Text("6-digit SMS code") },
                            singleLine = true,
                            enabled = !recoveryState.isBusy && !isThrottled,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_pin_sms_code_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { smsCode = ""; onSendPhoneCode(true) },
                                enabled = recoveryState.resendSecondsLeft <= 0 && !recoveryState.isBusy && !isThrottled,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    if (recoveryState.resendSecondsLeft > 0) "Resend in ${recoveryState.resendSecondsLeft}s"
                                    else "Resend Code"
                                )
                            }
                        }
                    }
                    if (isThrottled) {
                        Text(
                            text = "Too many failed attempts. Try again in ${recoveryLockSec}s.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusLeave
                        )
                    }
                    if (recoveryState.isBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ext.accent)
                            Text("Contacting verification service...", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    AttendXInlineError(errorText = recoveryState.errorMessage, testTag = "forgot_pin_error")
                    if (!recoveryState.infoMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(16.dp))
                            Text(recoveryState.infoMessage, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    TextButton(
                        onClick = onSwitchAccountKeepData,
                        enabled = !recoveryState.isBusy,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Switch Account Instead", color = ext.textSecondary)
                    }
                }
            }
        }
    }
}
