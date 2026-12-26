package com.attendx.nova.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.model.MfaEnrollUiState
import com.attendx.nova.model.PendingMfaChallengeState
import com.attendx.nova.model.PhoneAuthUiState
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusPresent

@Composable
fun PhoneSignInDialog(
    state: PhoneAuthUiState,
    onDismiss: () -> Unit,
    onSendCode: (phoneE164: String, isResend: Boolean) -> Unit,
    onVerifyCode: (smsCode: String) -> Unit,
    onChangeNumber: () -> Unit
) {
    var phone by remember { mutableStateOf(state.phoneNumber) }
    var otp by remember { mutableStateOf("") }
    var phoneAttempted by remember { mutableStateOf(false) }
    var otpAttempted by remember { mutableStateOf(false) }

    val phoneError = if (phoneAttempted || phone.isNotEmpty()) ProfileValidation.validateE164Phone(phone) else null
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        icon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
        title = { Text("Phone Sign-In (SMS)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (!state.codeSent) {
                        "Enter your mobile number with country code (E.164 format, e.g., +919876543210) to receive a one-time SMS code."
                    } else {
                        "Enter the 6-digit code sent to ${ProfileValidation.maskPhoneNumber(state.phoneNumber)}."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                if (!state.codeSent) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = ProfileValidation.filterE164PhoneInput(it) },
                        label = { Text("Phone Number (E.164)") },
                        placeholder = { Text("+919876543210") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = phoneError != null,
                        supportingText = phoneError?.let { msg -> { Text(msg) } },
                        trailingIcon = if (phone.isNotEmpty() && phoneError == null) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = "Valid phone", tint = StatusPresent, modifier = Modifier.size(18.dp)) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_number_input")
                    )
                } else {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                        label = { Text("6-Digit SMS Code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = otpError != null,
                        supportingText = otpError?.let { msg -> { Text(msg) } },
                        trailingIcon = if (otp.length == 6 && otpError == null) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = "Valid code", tint = StatusPresent, modifier = Modifier.size(18.dp)) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_otp_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                otp = ""
                                otpAttempted = false
                                onChangeNumber()
                            },
                            enabled = !state.isBusy
                        ) {
                            Text("Change Number")
                        }
                        TextButton(
                            onClick = { onSendCode(state.phoneNumber, true) },
                            enabled = !state.isBusy && state.resendSecondsLeft == 0,
                            modifier = Modifier.testTag("phone_resend_button")
                        ) {
                            Text(
                                if (state.resendSecondsLeft > 0) "Resend (${state.resendSecondsLeft}s)" else "Resend Code"
                            )
                        }
                    }
                }

                state.errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAbsent
                    )
                }
                state.infoMessage?.let { msg ->
                    if (state.errorMessage == null) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusPresent
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!state.codeSent) {
                        phoneAttempted = true
                        if (ProfileValidation.validateE164Phone(phone) != null) return@Button
                        onSendCode(phone, false)
                    } else {
                        otpAttempted = true
                        if (ProfileValidation.validateOtpCode(otp) != null) return@Button
                        onVerifyCode(otp)
                    }
                },
                enabled = !state.isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(if (!state.codeSent) "phone_send_code_button" else "phone_verify_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (!state.codeSent) "Send SMS Code" else "Verify & Sign In")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isBusy,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun MfaChallengeDialog(
    state: PendingMfaChallengeState,
    onSelectFactor: (Int) -> Unit,
    onSendCode: (isResend: Boolean) -> Unit,
    onVerifyCode: (smsCode: String) -> Unit,
    onCancel: () -> Unit
) {
    var otp by remember { mutableStateOf("") }
    var otpAttempted by remember { mutableStateOf(false) }
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null
    val selected = state.factors.getOrNull(state.selectedFactorIndex)

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onCancel() },
        icon = { Icon(Icons.Rounded.Security, contentDescription = null) },
        title = { Text("Two-Factor Verification") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (!state.codeSent) {
                        "Your account is protected with SMS Two-Factor Authentication. Select your phone number to receive a 6-digit code."
                    } else {
                        "Enter the 6-digit code sent to ${selected?.phoneNumberMasked ?: "your enrolled phone"}."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                if (!state.codeSent && state.factors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.factors.forEachIndexed { idx, factor ->
                            val isSelected = idx == state.selectedFactorIndex
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !state.isBusy) { onSelectFactor(idx) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { onSelectFactor(idx) },
                                        enabled = !state.isBusy
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = factor.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = factor.phoneNumberMasked,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (state.codeSent) {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                        label = { Text("6-Digit 2FA Code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = otpError != null,
                        supportingText = otpError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_challenge_otp_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { onSendCode(true) },
                            enabled = !state.isBusy && state.resendSecondsLeft == 0
                        ) {
                            Text(if (state.resendSecondsLeft > 0) "Resend (${state.resendSecondsLeft}s)" else "Resend Code")
                        }
                    }
                }

                state.errorMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                }
                state.infoMessage?.let { msg ->
                    if (state.errorMessage == null) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusPresent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!state.codeSent) {
                        onSendCode(false)
                    } else {
                        otpAttempted = true
                        if (ProfileValidation.validateOtpCode(otp) != null) return@Button
                        onVerifyCode(otp)
                    }
                },
                enabled = !state.isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(if (!state.codeSent) "mfa_send_code_button" else "mfa_verify_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (!state.codeSent) "Send SMS Code" else "Verify & Sign In")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                enabled = !state.isBusy,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun MfaEnrollDialog(
    state: MfaEnrollUiState,
    onDismiss: () -> Unit,
    onSendCode: (phoneE164: String, isResend: Boolean) -> Unit,
    onCompleteEnroll: (smsCode: String, displayName: String) -> Unit
) {
    var label by remember { mutableStateOf("Primary Phone") }
    var phone by remember { mutableStateOf(state.phoneNumber) }
    var otp by remember { mutableStateOf("") }
    var phoneAttempted by remember { mutableStateOf(false) }
    var otpAttempted by remember { mutableStateOf(false) }

    val phoneError = if (phoneAttempted || phone.isNotEmpty()) ProfileValidation.validateE164Phone(phone) else null
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        icon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
        title = { Text("Enable SMS Two-Factor Auth") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (!state.codeSent) {
                        "Enroll a phone number in E.164 format (e.g., +919876543210). You'll enter a 6-digit SMS code whenever signing in."
                    } else {
                        "Enter the 6-digit code sent to ${ProfileValidation.maskPhoneNumber(state.phoneNumber)}."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                if (!state.codeSent) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { if (it.length <= 32) label = it },
                        label = { Text("Device / Phone Label") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = ProfileValidation.filterE164PhoneInput(it) },
                        label = { Text("Phone Number (E.164)") },
                        placeholder = { Text("+919876543210") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = phoneError != null,
                        supportingText = phoneError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_enroll_phone_input")
                    )
                } else {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                        label = { Text("6-Digit SMS Code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = otpError != null,
                        supportingText = otpError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_enroll_otp_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = { onSendCode(state.phoneNumber, true) },
                            enabled = !state.isBusy && state.resendSecondsLeft == 0,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Spacer(Modifier.width(2.dp))
                            Text(if (state.resendSecondsLeft > 0) "Resend (${state.resendSecondsLeft}s)" else "Resend Code")
                        }
                    }
                }

                state.errorMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                }
                state.infoMessage?.let { msg ->
                    if (state.errorMessage == null) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusPresent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!state.codeSent) {
                        phoneAttempted = true
                        if (ProfileValidation.validateE164Phone(phone) != null) return@Button
                        onSendCode(phone, false)
                    } else {
                        otpAttempted = true
                        if (ProfileValidation.validateOtpCode(otp) != null) return@Button
                        onCompleteEnroll(otp, label)
                    }
                },
                enabled = !state.isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(if (!state.codeSent) "mfa_enroll_send_button" else "mfa_enroll_confirm_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (!state.codeSent) "Send Code" else "Enable 2FA")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isBusy,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
