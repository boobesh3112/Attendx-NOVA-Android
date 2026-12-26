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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.attendx.nova.data.AutoLogoutOption
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.PinChangeStage
import com.attendx.nova.data.PinSetupStage
import com.attendx.nova.data.PinSetupState
import kotlinx.coroutines.delay
import com.attendx.nova.model.LoginHistoryEntry
import com.attendx.nova.model.MfaEnrollUiState
import com.attendx.nova.model.MfaFactorInfo
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PatternLockPad
import com.attendx.nova.ui.components.PinKeypadWidget
import com.attendx.nova.ui.components.PinLengthSelector
import com.attendx.nova.ui.components.SettingsIconTile
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Security subpage wired to real LocalSecurityManager (salted PBKDF2-HMAC-SHA256 PIN/Pattern
 * + Android BiometricPrompt). Cloud-only features (password change, passkey, recovery question)
 * remain transparently marked Unavailable until a relying-party backend is configured.
 */
@Composable
fun SettingsSecurityScreen(
    securityState: SecuritySetupState,
    biometricStatus: BiometricHardwareStatus,
    loginHistory: List<LoginHistoryEntry>,
    autoLogoutTimeout: String,
    onSetupPin: (pin: String, confirm: String, expectedLength: Int?) -> String?,
    onVerifyCurrentPin: (currentPin: String) -> Boolean = { false },
    onChangePinWithVerification: (currentPin: String, newPin: String, confirm: String, expectedLength: Int) -> String? =
        { _, newPin, confirm, expectedLength -> onSetupPin(newPin, confirm, expectedLength) },
    onSetPattern: (List<Int>) -> String?,
    onClearPattern: () -> Unit,
    onToggleBiometric: (enable: Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    firebaseUserSignedIn: Boolean = false,
    enrolledMfaFactors: List<MfaFactorInfo> = emptyList(),
    mfaEnrollState: MfaEnrollUiState = MfaEnrollUiState(),
    onRefreshMfaFactors: () -> Unit = {},
    onStartMfaEnrollSms: (context: android.content.Context, phoneE164: String, isResend: Boolean) -> Unit = { _, _, _ -> },
    onCompleteMfaEnroll: (smsCode: String, displayName: String) -> Unit = { _, _ -> },
    onResetMfaEnroll: () -> Unit = {},
    onUnenrollMfaFactor: (factorUid: String) -> Unit = {},
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val selectedTimeout = AutoLogoutOption.fromId(autoLogoutTimeout)
    val bioReady = biometricStatus == BiometricHardwareStatus.READY

    LaunchedEffect(Unit) {
        onRefreshMfaFactors()
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var showPatternDialog by remember { mutableStateOf(false) }
    var showMfaEnrollDialog by remember { mutableStateOf(false) }
    var factorToRemove by remember { mutableStateOf<MfaFactorInfo?>(null) }
    var lastFactorCount by remember { mutableIntStateOf(enrolledMfaFactors.size) }

    LaunchedEffect(enrolledMfaFactors.size) {
        if (showMfaEnrollDialog && enrolledMfaFactors.size > lastFactorCount) {
            showMfaEnrollDialog = false
        }
        lastFactorCount = enrolledMfaFactors.size
    }

    SettingsSubpageScaffold(
        title = "Security",
        subtitle = "App lock, biometrics & activity log",
        badge = if (securityState.pinConfigured) "Active" else "Setup Needed",
        badgeColor = if (securityState.pinConfigured) StatusPresent else StatusLeave,
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_security_screen"
    ) {
        item {
            SettingsInfoBanner(
                icon = Icons.Rounded.Security,
                tint = if (securityState.pinConfigured) StatusPresent else StatusLeave,
                text = "Local PIN and optional lock patterns are stored as salted PBKDF2-HMAC-SHA256 verifiers " +
                    "wrapped with Android Keystore when supported, and excluded from exports and Auto Backup. " +
                    "No plaintext passwords, PINs, or patterns are ever saved."
            )
        }

        // Credentials & App Lock
        item {
            SettingsSectionLabel("Device App Lock")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                // Active PIN control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Pin, tint = if (securityState.pinConfigured) StatusPresent else StatusLeave, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("App PIN", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            StatusPill(
                                text = if (securityState.pinConfigured) "Configured" else "Not set",
                                color = if (securityState.pinConfigured) StatusPresent else StatusLeave
                            )
                        }
                        val pinDetail = when {
                            !securityState.pinConfigured -> "Choose a 4-digit or 6-digit salted PBKDF2 verifier with progressive lockout."
                            securityState.pinLength == 4 -> "4-digit salted PBKDF2 verifier with progressive lockout."
                            securityState.pinLength == 6 -> "6-digit salted PBKDF2 verifier with progressive lockout."
                            else -> "Legacy PIN active — change anytime to choose 4 or 6 digits."
                        }
                        Text(pinDetail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    OutlinedButton(
                        onClick = { showPinDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("settings_set_pin_button")
                    ) {
                        Text(if (securityState.pinConfigured) "Change" else "Set")
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))

                // Active optional Pattern control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Pattern, tint = if (securityState.patternConfigured) StatusPresent else ext.textSecondary, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Pattern Lock", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            StatusPill(
                                text = if (securityState.patternConfigured) "Set" else "Optional",
                                color = if (securityState.patternConfigured) StatusPresent else ext.textSecondary
                            )
                        }
                        Text("Optional 3×3 unlock gesture stored as a hashed verifier.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    OutlinedButton(
                        onClick = { showPatternDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("settings_set_pattern_button")
                    ) {
                        Text(if (securityState.patternConfigured) "Edit" else "Set")
                    }
                }
                if (securityState.patternConfigured) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClearPattern, modifier = Modifier.height(48.dp)) {
                            Text("Remove Pattern", color = StatusAbsent)
                        }
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                DeferredSecurityRow(
                    icon = Icons.Rounded.Password,
                    title = "Change Password",
                    detail = "Requires a configured cloud authentication backend.",
                    status = "Unavailable"
                )
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                DeferredSecurityRow(
                    icon = Icons.Rounded.Key,
                    title = "Passkey & Recovery Question",
                    detail = "Requires a relying-party domain and server-side recovery policy.",
                    status = "Unavailable"
                )
            }
        }

        // Biometrics (Real Android BiometricManager & BiometricPrompt)
        item {
            SettingsSectionLabel("Biometric Authentication")
            Spacer(Modifier.height(6.dp))
            val bioColor = when (biometricStatus) {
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
                        Text(biometricStatus.detail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    StatusPill(text = biometricStatus.label, color = bioColor)
                }
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = if (bioReady) ext.accent else ext.textSecondary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Strong Biometric Unlock", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text(
                            when {
                                bioReady && !securityState.pinConfigured -> "Set up your app PIN first to enable biometric unlock."
                                bioReady -> "Verifies via Android BiometricPrompt. Your app PIN remains the fallback."
                                biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> "No biometric enrolled yet. Enroll in device settings to enable later."
                                else -> "Biometrics aren’t available on this device. Your app PIN secures the app."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    Switch(
                        checked = securityState.biometricEnabled && bioReady,
                        onCheckedChange = onToggleBiometric,
                        enabled = (bioReady && securityState.pinConfigured) || securityState.biometricEnabled,
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }
                if (biometricStatus == BiometricHardwareStatus.NOT_ENROLLED) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenBiometricSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Device Biometric Settings")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().alpha(0.62f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Face, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(18.dp))
                    Text(
                        "Face/Fingerprint selection is managed automatically by Android BiometricPrompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }
        }

        // SMS Two-Factor Authentication (Firebase MFA)
        item {
            SettingsSectionLabel("SMS Two-Factor Authentication (MFA)")
            Spacer(Modifier.height(6.dp))
            val mfaActive = enrolledMfaFactors.isNotEmpty()
            val mfaColor = when {
                !firebaseUserSignedIn -> ext.textSecondary
                mfaActive -> StatusPresent
                else -> StatusLeave
            }
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Sms, tint = mfaColor, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SMS Verification (2FA)", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text(
                            text = when {
                                !firebaseUserSignedIn -> "Sign in with Google or Phone to manage SMS 2FA."
                                mfaActive -> "${enrolledMfaFactors.size} phone number(s) enrolled for sign-in verification."
                                else -> "Add a phone number to require an SMS code on sign-in."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    StatusPill(
                        text = when {
                            !firebaseUserSignedIn -> "Sign In"
                            mfaActive -> "Enabled"
                            else -> "Off"
                        },
                        color = mfaColor
                    )
                }

                if (enrolledMfaFactors.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    enrolledMfaFactors.forEach { factor ->
                        HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(factor.displayName, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                Text(factor.phoneNumberMasked, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                            }
                            TextButton(
                                onClick = { factorToRemove = factor },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = StatusAbsent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remove", color = StatusAbsent)
                            }
                        }
                    }
                }

                if (firebaseUserSignedIn) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            onResetMfaEnroll()
                            showMfaEnrollDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_enroll_mfa_button")
                    ) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (mfaActive) "Add Another SMS Number" else "Enable SMS 2FA")
                    }
                }
            }
        }

        // Auto Logout Policy (inactive until cloud session backend is wired)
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
                    Text("Cloud Session Timeout", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(text = "Inactive", color = StatusLeave)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Auto Logout stays inactive until a cloud authentication session is configured. Local PIN locks automatically on cold launch.",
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

        // Login History (real records only — never fabricated, never contains secrets)
        item {
            SettingsSectionLabel("Login & Unlock History")
            Spacer(Modifier.height(6.dp))
            if (loginHistory.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No Login Activity",
                    message = "Sign-in and unlock events will appear here without storing any PINs, patterns, or passwords."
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

    if (showPinDialog) {
        val requiresCurrentVerify = securityState.pinConfigured
        var changeStage by remember {
            mutableStateOf(if (requiresCurrentVerify) PinChangeStage.VERIFY_CURRENT else PinChangeStage.NEW_PIN)
        }
        var verifiedCurrentPin by remember { mutableStateOf("") }
        var currentPinInput by remember { mutableStateOf("") }
        var currentPinError by remember { mutableStateOf<String?>(null) }
        var pinSetup by remember { mutableStateOf(PinSetupState()) }
        var lockRemainingSec by remember(securityState.lockedUntilMs) {
            mutableIntStateOf(securityState.lockoutRemainingSeconds())
        }

        LaunchedEffect(securityState.lockedUntilMs) {
            while (securityState.isLockedOut()) {
                lockRemainingSec = securityState.lockoutRemainingSeconds()
                if (lockRemainingSec <= 0) break
                delay(1000L)
            }
            lockRemainingSec = 0
        }

        val isLockedOut = lockRemainingSec > 0
        val currentTargetLen = securityState.pinLength ?: 6
        val currentMinLen = securityState.pinLength ?: 4
        val chosenLength = pinSetup.selectedLength

        val modalTitle = when {
            changeStage == PinChangeStage.VERIFY_CURRENT -> "Verify Current PIN"
            pinSetup.stage == PinSetupStage.CREATE -> if (requiresCurrentVerify) "Choose New App PIN" else "Set New App PIN"
            else -> "Confirm New App PIN"
        }
        val confirmLabel = if (changeStage == PinChangeStage.VERIFY_CURRENT) {
            "Verify Current PIN"
        } else {
            pinSetup.submitLabel
        }
        val confirmEnabled = if (changeStage == PinChangeStage.VERIFY_CURRENT) {
            !isLockedOut && currentPinInput.length in currentMinLen..currentTargetLen
        } else {
            pinSetup.canSubmit
        }

        val handleConfirm: () -> Unit = {
            if (changeStage == PinChangeStage.VERIFY_CURRENT) {
                if (onVerifyCurrentPin(currentPinInput)) {
                    verifiedCurrentPin = currentPinInput
                    currentPinInput = ""
                    currentPinError = null
                    pinSetup = PinSetupState()
                    changeStage = PinChangeStage.NEW_PIN
                } else {
                    val waitSec = securityState.lockoutRemainingSeconds()
                    currentPinError = if (waitSec > 0) {
                        "Too many attempts. Try again in ${waitSec}s."
                    } else {
                        "Incorrect current PIN. Try again."
                    }
                    currentPinInput = ""
                }
            } else {
                val (nextState, saved) = pinSetup.advanceOrSave { p, c, len ->
                    if (requiresCurrentVerify) {
                        onChangePinWithVerification(verifiedCurrentPin, p, c, len)
                    } else {
                        onSetupPin(p, c, len)
                    }
                }
                pinSetup = nextState
                if (saved) {
                    verifiedCurrentPin = ""
                    showPinDialog = false
                }
            }
        }

        AttendXModalDialog(
            title = modalTitle,
            severity = FeedbackSeverity.INFO,
            confirmLabel = confirmLabel,
            confirmEnabled = confirmEnabled,
            onConfirm = handleConfirm,
            onDismiss = {
                verifiedCurrentPin = ""
                currentPinInput = ""
                showPinDialog = false
            },
            dismissOnClickOutside = false,
            testTag = "security_pin_modal"
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (changeStage == PinChangeStage.VERIFY_CURRENT) {
                    Text(
                        text = if (securityState.pinLength != null) {
                            "Enter your current ${securityState.pinLength}-digit PIN to continue."
                        } else {
                            "Enter your current PIN (4 to 6 digits) to continue."
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accent,
                        modifier = Modifier.testTag("settings_verify_current_pin_instruction")
                    )
                    if (isLockedOut) {
                        Text(
                            text = "Too many attempts. Try again in ${lockRemainingSec}s.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusLeave
                        )
                    }
                    PinKeypadWidget(
                        pinValue = currentPinInput,
                        targetLength = currentTargetLen,
                        minSubmitLength = currentMinLen,
                        showIndicators = true,
                        showSubmitButton = false,
                        enabled = !isLockedOut,
                        errorMessage = currentPinError,
                        onPinChange = { currentPinInput = it; currentPinError = null },
                        onSubmit = handleConfirm
                    )
                } else {
                    PinLengthSelector(
                        selectedLength = chosenLength,
                        onSelectLength = { len -> pinSetup = pinSetup.selectLength(len) }
                    )
                    if (!pinSetup.lengthChangedNotice.isNullOrBlank()) {
                        Text(
                            text = pinSetup.lengthChangedNotice!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusLeave,
                            modifier = Modifier.testTag("settings_pin_length_notice")
                        )
                    }
                    Text(
                        text = pinSetup.instructionText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (chosenLength != null) ext.accent else ext.textSecondary,
                        modifier = Modifier.testTag("settings_pin_instruction")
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
                        onSubmit = handleConfirm
                    )
                }
            }
        }
    }

    if (showPatternDialog) {
        var nodes by remember { mutableStateOf<List<Int>>(emptyList()) }
        var err by remember { mutableStateOf<String?>(null) }
        AttendXModalDialog(
            title = "Set Lock Pattern",
            severity = FeedbackSeverity.INFO,
            confirmLabel = "Save Pattern",
            confirmEnabled = nodes.size >= 4,
            onConfirm = {
                val res = onSetPattern(nodes)
                if (res != null) err = res else showPatternDialog = false
            },
            onDismiss = { showPatternDialog = false },
            dismissOnClickOutside = false,
            testTag = "security_pattern_modal"
        ) {
            PatternLockPad(
                selectedNodes = nodes,
                onNodesChanged = { nodes = it; err = null },
                onPatternFinished = { }
            )
            AttendXInlineError(errorText = err, testTag = "security_pattern_error")
        }
    }

    if (showMfaEnrollDialog) {
        MfaEnrollDialog(
            state = mfaEnrollState,
            onDismiss = {
                onResetMfaEnroll()
                showMfaEnrollDialog = false
            },
            onSendCode = { phone, isResend -> onStartMfaEnrollSms(context, phone, isResend) },
            onCompleteEnroll = onCompleteMfaEnroll
        )
    }

    factorToRemove?.let { factor ->
        AttendXModalDialog(
            title = "Remove SMS 2FA?",
            severity = FeedbackSeverity.ERROR,
            isDestructive = true,
            confirmLabel = "Remove SMS 2FA",
            onConfirm = {
                val uid = factor.uid
                factorToRemove = null
                onUnenrollMfaFactor(uid)
            },
            onDismiss = { factorToRemove = null },
            testTag = "security_remove_mfa_modal"
        ) {
            Text(
                "Remove ${factor.displayName} (${factor.phoneNumberMasked}) as a two-factor verification method?",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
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
