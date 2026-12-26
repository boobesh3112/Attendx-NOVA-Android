package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendx.nova.data.CountryPhoneInfo
import com.attendx.nova.data.PhoneRegionHelper
import com.attendx.nova.data.PhoneValidationResult
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.model.MfaEnrollUiState
import com.attendx.nova.model.PendingMfaChallengeState
import com.attendx.nova.model.PhoneAuthUiState
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.CountryPhoneInputField
import com.attendx.nova.ui.components.CountryPickerDialog
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.MotionPolicy
import com.attendx.nova.ui.components.fieldValidationSemantics
import com.attendx.nova.ui.components.rememberSystemAnimatorScale
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.launch

/**
 * Redesigned Phone Sign-In (SMS) dialog featuring a friendly country selector (flag, calling code,
 * searchable picker), SIM/network/locale fallback detection, libphonenumber region validation,
 * internal E.164 conversion, purple glass surface, and purple-to-pink primary action button.
 */
@Composable
fun PhoneSignInDialog(
    state: PhoneAuthUiState,
    onDismiss: () -> Unit,
    onSendCode: (phoneE164: String, isResend: Boolean) -> Unit,
    onVerifyCode: (smsCode: String) -> Unit,
    onChangeNumber: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())

    val initialParse = remember {
        if (state.phoneNumber.isNotBlank()) {
            PhoneRegionHelper.parsePastedOrTypedInput(state.phoneNumber, null)
        } else null
    }
    var selectedCountry by remember {
        mutableStateOf<CountryPhoneInfo?>(
            initialParse?.country ?: PhoneRegionHelper.detectInitialCountry(context)
        )
    }
    var nationalNumber by remember { mutableStateOf(initialParse?.nationalInput.orEmpty()) }
    var countryHelperHint by remember { mutableStateOf<String?>(null) }
    var countryHelperIsWarning by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }

    var otp by remember { mutableStateOf("") }
    var phoneAttempted by remember { mutableStateOf(false) }
    var otpAttempted by remember { mutableStateOf(false) }
    val phoneFocus = remember { FocusRequester() }
    val otpFocus = remember { FocusRequester() }

    val phoneValidation = remember(nationalNumber, selectedCountry) {
        PhoneRegionHelper.validateAndFormat(nationalNumber, selectedCountry)
    }
    val phoneError = when {
        phoneAttempted || nationalNumber.isNotEmpty() -> (phoneValidation as? PhoneValidationResult.Invalid)?.message
        else -> null
    }
    val isPhoneValid = phoneValidation is PhoneValidationResult.Valid
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null

    val enterAlpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val enterScale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.94f) }
    LaunchedEffect(animMode) {
        if (animMode == AnimationMode.OFF) {
            enterAlpha.snapTo(1f)
            enterScale.snapTo(1f)
        } else {
            val dur = if (animMode == AnimationMode.HIGH) 230 else 170
            launch { enterAlpha.animateTo(1f, tween(dur, easing = FastOutSlowInEasing)) }
            launch {
                if (animMode == AnimationMode.HIGH) {
                    enterScale.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 460f))
                } else {
                    enterScale.animateTo(1f, tween(dur, easing = FastOutSlowInEasing))
                }
            }
        }
    }

    fun submitPrimaryAction() {
        if (state.isBusy) return
        if (!state.codeSent) {
            phoneAttempted = true
            when (val res = PhoneRegionHelper.validateAndFormat(nationalNumber, selectedCountry)) {
                is PhoneValidationResult.Valid -> {
                    keyboardController?.hide()
                    countryHelperHint = null
                    onSendCode(res.e164, false)
                }
                is PhoneValidationResult.Invalid -> {
                    if (selectedCountry == null) {
                        showCountryPicker = true
                    } else {
                        runCatching { phoneFocus.requestFocus() }
                    }
                }
            }
        } else {
            otpAttempted = true
            if (ProfileValidation.validateOtpCode(otp) != null) {
                runCatching { otpFocus.requestFocus() }
                return
            }
            keyboardController?.hide()
            onVerifyCode(otp)
        }
    }

    Dialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !state.isBusy,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.60f * enterAlpha.value))
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFA1F1038),
                border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.32f)),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .graphicsLayer {
                        alpha = enterAlpha.value
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                    }
                    .testTag("phone_signin_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF7C3AED), AccentPink)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phone Sign-In",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "SMS verification",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD2BBFF)
                            )
                        }
                        IconButton(
                            onClick = { if (!state.isBusy) onDismiss() },
                            enabled = !state.isBusy,
                            modifier = Modifier.testTag("phone_signin_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close phone sign-in",
                                tint = if (!state.isBusy) Color(0xFFD2BBFF) else Color(0xFFD2BBFF).copy(alpha = 0.4f)
                            )
                        }
                    }

                    Text(
                        text = if (!state.codeSent) {
                            "Enter your phone number to receive a verification code."
                        } else {
                            "Enter the 6-digit code sent to ${PhoneRegionHelper.maskInternationalPhone(state.phoneNumber)}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE9DDFF).copy(alpha = 0.88f)
                    )

                    if (!state.codeSent) {
                        CountryPhoneInputField(
                            selectedCountry = selectedCountry,
                            nationalNumber = nationalNumber,
                            onNationalNumberChange = { raw ->
                                val parsed = PhoneRegionHelper.parsePastedOrTypedInput(raw, selectedCountry)
                                val previousCountry = selectedCountry
                                nationalNumber = parsed.nationalInput
                                if (parsed.country != null && parsed.country.isoCode != previousCountry?.isoCode) {
                                    selectedCountry = parsed.country
                                    countryHelperHint = if (parsed.ambiguousSharedCode) {
                                        "Shared code ${parsed.country.callingCode} — confirm your country (${parsed.country.name})."
                                    } else {
                                        "Country updated to ${parsed.country.name} (${parsed.country.callingCode})."
                                    }
                                    countryHelperIsWarning = parsed.ambiguousSharedCode
                                } else if (parsed.ambiguousSharedCode && parsed.country != null) {
                                    countryHelperHint = "Shared code ${parsed.country.callingCode} — tap the flag to change country if needed."
                                    countryHelperIsWarning = true
                                } else if (raw.isEmpty()) {
                                    countryHelperHint = null
                                    countryHelperIsWarning = false
                                }
                            },
                            onOpenCountryPicker = {
                                keyboardController?.hide()
                                showCountryPicker = true
                            },
                            enabled = !state.isBusy,
                            isValid = isPhoneValid,
                            errorText = phoneError,
                            helperHint = countryHelperHint,
                            helperHintIsWarning = countryHelperIsWarning,
                            focusRequester = phoneFocus,
                            onDone = ::submitPrimaryAction,
                            selectorTestTag = "phone_country_selector",
                            inputTestTag = "phone_number_input",
                            errorTestTag = "phone_number_error"
                        )
                    } else {
                        Column {
                            OutlinedTextField(
                                value = otp,
                                onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                                label = { Text("6-Digit Verification Code") },
                                placeholder = { Text("123456") },
                                singleLine = true,
                                enabled = !state.isBusy,
                                isError = otpError != null,
                                trailingIcon = if (otp.length == 6 && otpError == null) {
                                    {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Valid code",
                                            tint = StatusPresent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitPrimaryAction() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF24113D),
                                    unfocusedContainerColor = Color(0xFF1A0C2E),
                                    focusedBorderColor = Color(0xFFA855F7),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = Color(0xFFD2BBFF),
                                    unfocusedLabelColor = Color(0xFFB5A3D1),
                                    errorBorderColor = Color(0xFFFF6B81),
                                    errorContainerColor = Color(0xFF2B1033)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(otpFocus)
                                    .fieldValidationSemantics(otpError)
                                    .testTag("phone_otp_input")
                            )
                            AttendXInlineError(errorText = otpError, testTag = "phone_otp_error")
                        }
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
                                enabled = !state.isBusy,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Change Number", color = Color(0xFFD2BBFF))
                            }
                            TextButton(
                                onClick = { onSendCode(state.phoneNumber, true) },
                                enabled = !state.isBusy && state.resendSecondsLeft == 0,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("phone_resend_button")
                            ) {
                                Text(
                                    text = if (state.resendSecondsLeft > 0) "Resend (${state.resendSecondsLeft}s)" else "Resend Code",
                                    color = if (state.resendSecondsLeft > 0 || state.isBusy) Color(0xFF8C7AA8) else AccentPink
                                )
                            }
                        }
                    }

                    // Live status feedback (never claims code sent before Firebase confirms)
                    AnimatedVisibility(
                        visible = state.isBusy,
                        enter = if (animMode == AnimationMode.OFF) EnterTransition.None else fadeIn(tween(150)),
                        exit = if (animMode == AnimationMode.OFF) ExitTransition.None else fadeOut(tween(120))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AccentPink
                            )
                            Text(
                                text = if (!state.codeSent) "Requesting verification code…" else "Verifying code…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD2BBFF)
                            )
                        }
                    }

                    AttendXInlineError(errorText = state.errorMessage, testTag = "phone_auth_error")

                    state.infoMessage?.let { msg ->
                        if (state.errorMessage == null && !state.isBusy) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusPresent
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    // Action row: Cancel + Purple-to-Pink primary gradient button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (!state.isBusy) onDismiss() },
                            enabled = !state.isBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("phone_signin_cancel_button")
                        ) {
                            Text(
                                text = "Cancel",
                                color = if (!state.isBusy) Color(0xFFD2BBFF) else Color(0xFFD2BBFF).copy(alpha = 0.45f),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        val primaryEnabled = !state.isBusy
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .alpha(if (primaryEnabled) 1f else 0.55f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF7C3AED), Color(0xFFA855F7), AccentPink)
                                    )
                                )
                                .clickable(
                                    enabled = primaryEnabled,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = ::submitPrimaryAction
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag(if (!state.codeSent) "phone_send_code_button" else "phone_verify_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = if (!state.codeSent) "Send Code" else "Verify & Sign In",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            selectedIso = selectedCountry?.isoCode,
            onSelect = { chosen ->
                selectedCountry = chosen
                countryHelperHint = null
                countryHelperIsWarning = false
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
fun MfaChallengeDialog(
    state: PendingMfaChallengeState,
    onSelectFactor: (Int) -> Unit,
    onSendCode: (isResend: Boolean) -> Unit,
    onVerifyCode: (smsCode: String) -> Unit,
    onCancel: () -> Unit
) {
    val ext = LocalAttendXColors.current
    var otp by remember { mutableStateOf("") }
    var otpAttempted by remember { mutableStateOf(false) }
    val otpFocus = remember { FocusRequester() }
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null
    val selected = state.factors.getOrNull(state.selectedFactorIndex)

    AttendXModalDialog(
        title = "Two-Factor Verification",
        severity = FeedbackSeverity.INFO,
        onDismiss = { if (!state.isBusy) onCancel() },
        onDismissAction = { if (!state.isBusy) onCancel() },
        dismissEnabled = !state.isBusy,
        dismissOnBackPress = !state.isBusy,
        dismissOnClickOutside = false,
        confirmLabel = when {
            state.isBusy -> "Working..."
            !state.codeSent -> "Send SMS Code"
            else -> "Verify & Sign In"
        },
        confirmEnabled = !state.isBusy,
        onConfirm = {
            if (!state.codeSent) {
                onSendCode(false)
            } else {
                otpAttempted = true
                if (ProfileValidation.validateOtpCode(otp) != null) {
                    runCatching { otpFocus.requestFocus() }
                    return@AttendXModalDialog
                }
                onVerifyCode(otp)
            }
        },
        testTag = "mfa_challenge_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (!state.codeSent) {
                    "Your account is protected with SMS Two-Factor Authentication. Select your phone number to receive a 6-digit code."
                } else {
                    "Enter the 6-digit code sent to ${selected?.phoneNumberMasked ?: "your enrolled phone"}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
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
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = factor.phoneNumberMasked,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.codeSent) {
                Column {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                        label = { Text("6-Digit 2FA Code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = otpError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(otpFocus)
                            .fieldValidationSemantics(otpError)
                            .testTag("mfa_challenge_otp_input")
                    )
                    AttendXInlineError(errorText = otpError, testTag = "mfa_challenge_otp_error")
                }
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

            if (state.isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ext.accent)
                    Text(
                        text = if (!state.codeSent) "Requesting 2FA code..." else "Verifying code...",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            AttendXInlineError(errorText = state.errorMessage, testTag = "mfa_challenge_error")
            state.infoMessage?.let { msg ->
                if (state.errorMessage == null) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusPresent)
                }
            }
        }
    }
}

@Composable
fun MfaEnrollDialog(
    state: MfaEnrollUiState,
    onDismiss: () -> Unit,
    onSendCode: (phoneE164: String, isResend: Boolean) -> Unit,
    onCompleteEnroll: (smsCode: String, displayName: String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAttendXColors.current
    var label by remember { mutableStateOf("Primary Phone") }
    val initialParse = remember {
        if (state.phoneNumber.isNotBlank()) PhoneRegionHelper.parsePastedOrTypedInput(state.phoneNumber, null) else null
    }
    var selectedCountry by remember {
        mutableStateOf<CountryPhoneInfo?>(
            initialParse?.country ?: PhoneRegionHelper.detectInitialCountry(context)
        )
    }
    var nationalNumber by remember { mutableStateOf(initialParse?.nationalInput.orEmpty()) }
    var countryHelperHint by remember { mutableStateOf<String?>(null) }
    var showCountryPicker by remember { mutableStateOf(false) }

    var otp by remember { mutableStateOf("") }
    var phoneAttempted by remember { mutableStateOf(false) }
    var otpAttempted by remember { mutableStateOf(false) }
    val phoneFocus = remember { FocusRequester() }
    val otpFocus = remember { FocusRequester() }

    val phoneValidation = remember(nationalNumber, selectedCountry) {
        PhoneRegionHelper.validateAndFormat(nationalNumber, selectedCountry)
    }
    val phoneError = if (phoneAttempted || nationalNumber.isNotEmpty()) {
        (phoneValidation as? PhoneValidationResult.Invalid)?.message
    } else null
    val otpError = if (otpAttempted || otp.isNotEmpty()) ProfileValidation.validateOtpCode(otp) else null

    AttendXModalDialog(
        title = "Enable SMS Two-Factor Auth",
        severity = FeedbackSeverity.INFO,
        onDismiss = { if (!state.isBusy) onDismiss() },
        onDismissAction = { if (!state.isBusy) onDismiss() },
        dismissEnabled = !state.isBusy,
        dismissOnBackPress = !state.isBusy,
        dismissOnClickOutside = false,
        confirmLabel = when {
            state.isBusy -> "Working..."
            !state.codeSent -> "Send Code"
            else -> "Enable 2FA"
        },
        confirmEnabled = !state.isBusy,
        onConfirm = {
            if (!state.codeSent) {
                phoneAttempted = true
                when (val res = PhoneRegionHelper.validateAndFormat(nationalNumber, selectedCountry)) {
                    is PhoneValidationResult.Valid -> onSendCode(res.e164, false)
                    is PhoneValidationResult.Invalid -> {
                        if (selectedCountry == null) showCountryPicker = true
                        else runCatching { phoneFocus.requestFocus() }
                    }
                }
            } else {
                otpAttempted = true
                if (ProfileValidation.validateOtpCode(otp) != null) {
                    runCatching { otpFocus.requestFocus() }
                    return@AttendXModalDialog
                }
                onCompleteEnroll(otp, label)
            }
        },
        testTag = "mfa_enroll_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (!state.codeSent) {
                    "Enroll a phone number to receive a 6-digit SMS code whenever signing in."
                } else {
                    "Enter the 6-digit code sent to ${PhoneRegionHelper.maskInternationalPhone(state.phoneNumber)}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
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
                CountryPhoneInputField(
                    selectedCountry = selectedCountry,
                    nationalNumber = nationalNumber,
                    onNationalNumberChange = { raw ->
                        val parsed = PhoneRegionHelper.parsePastedOrTypedInput(raw, selectedCountry)
                        nationalNumber = parsed.nationalInput
                        if (parsed.country != null && parsed.country.isoCode != selectedCountry?.isoCode) {
                            selectedCountry = parsed.country
                            countryHelperHint = "Country updated to ${parsed.country.name} (${parsed.country.callingCode})."
                        } else if (raw.isEmpty()) {
                            countryHelperHint = null
                        }
                    },
                    onOpenCountryPicker = { showCountryPicker = true },
                    enabled = !state.isBusy,
                    isValid = phoneValidation is PhoneValidationResult.Valid,
                    errorText = phoneError,
                    helperHint = countryHelperHint,
                    focusRequester = phoneFocus,
                    onDone = {
                        phoneAttempted = true
                        val res = PhoneRegionHelper.validateAndFormat(nationalNumber, selectedCountry)
                        if (res is PhoneValidationResult.Valid) onSendCode(res.e164, false)
                    },
                    selectorTestTag = "mfa_enroll_country_selector",
                    inputTestTag = "mfa_enroll_phone_input",
                    errorTestTag = "mfa_enroll_phone_error"
                )
            } else {
                Column {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = ProfileValidation.filterOtpInput(it) },
                        label = { Text("6-Digit SMS Code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        isError = otpError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(otpFocus)
                            .fieldValidationSemantics(otpError)
                            .testTag("mfa_enroll_otp_input")
                    )
                    AttendXInlineError(errorText = otpError, testTag = "mfa_enroll_otp_error")
                }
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

            if (state.isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ext.accent)
                    Text(
                        text = if (!state.codeSent) "Sending verification code..." else "Enabling SMS 2FA...",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            AttendXInlineError(errorText = state.errorMessage, testTag = "mfa_enroll_error")
            state.infoMessage?.let { msg ->
                if (state.errorMessage == null) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusPresent)
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            selectedIso = selectedCountry?.isoCode,
            onSelect = { chosen ->
                selectedCountry = chosen
                countryHelperHint = null
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}
