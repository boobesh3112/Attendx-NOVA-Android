package com.attendx.nova.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.AuthProfilePrefillHelper
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.PinSetupState
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PatternLockPad
import com.attendx.nova.ui.components.PinKeypadWidget
import com.attendx.nova.ui.components.PinLengthSelector
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Step 3 of 7 — Security setup matching `Stitch Designs/setup_wizard_step_3_security`.
 * Enforces mandatory local PIN + Biometric verification (or explicit fallback ack when
 * biometrics are unavailable/not enrolled). Optional pattern lock; passkey and recovery
 * question are transparently marked unavailable without a relying-party backend.
 */
@Composable
fun OnboardingSecurityStep(
    securityState: SecuritySetupState,
    biometricStatus: BiometricHardwareStatus,
    onSetupPin: (pin: String, confirm: String, expectedLength: Int?) -> String?,
    onSetPattern: (List<Int>) -> String?,
    onClearPattern: () -> Unit,
    onVerifyBiometric: () -> Unit,
    onAcknowledgeBiometricFallback: (Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit
) {
    val ext = LocalAttendXColors.current
    var showPinEditor by remember { mutableStateOf(!securityState.pinConfigured) }
    var pinSetup by remember { mutableStateOf(PinSetupState()) }

    var showPatternEditor by remember { mutableStateOf(false) }
    var patternNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var patternError by remember { mutableStateOf<String?>(null) }

    val bioReady = biometricStatus == BiometricHardwareStatus.READY

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Secure Your Workspace",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "A hashed local PIN is required to protect student attendance records on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }

        // 1. MANDATORY PIN
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Pin, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                        Text("App PIN", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ext.textPrimary)
                    }
                    StatusPill(
                        text = if (securityState.pinConfigured) "Configured" else "Required",
                        color = if (securityState.pinConfigured) StatusPresent else StatusLeave
                    )
                }

                if (securityState.pinConfigured && !showPinEditor) {
                    val configuredLabel = when (securityState.pinLength) {
                        4 -> "Your 4-digit PIN is stored as a salted PBKDF2-HMAC-SHA256 verifier wrapped by Android Keystore when supported."
                        6 -> "Your 6-digit PIN is stored as a salted PBKDF2-HMAC-SHA256 verifier wrapped by Android Keystore when supported."
                        else -> "Your existing PIN is stored as a salted PBKDF2-HMAC-SHA256 verifier wrapped by Android Keystore when supported. Change anytime to choose 4 or 6 digits."
                    }
                    Text(
                        text = configuredLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            showPinEditor = true
                            pinSetup = PinSetupState()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_change_pin_button")
                    ) {
                        Text("Change PIN")
                    }
                } else {
                    PinLengthSelector(
                        selectedLength = pinSetup.selectedLength,
                        onSelectLength = { len -> pinSetup = pinSetup.selectLength(len) }
                    )
                    if (!pinSetup.lengthChangedNotice.isNullOrBlank()) {
                        Text(
                            text = pinSetup.lengthChangedNotice!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusLeave,
                            modifier = Modifier.testTag("onboarding_pin_length_notice")
                        )
                    }
                    Text(
                        text = pinSetup.instructionText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (pinSetup.selectedLength != null) ext.accent else ext.textSecondary,
                        modifier = Modifier.testTag("onboarding_pin_instruction")
                    )
                    if (!pinSetup.warningMessage.isNullOrBlank()) {
                        Text(
                            text = pinSetup.warningMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusLeave
                        )
                    }
                    val chosenLength = pinSetup.selectedLength
                    PinKeypadWidget(
                        pinValue = pinSetup.activePin,
                        targetLength = chosenLength ?: 6,
                        minSubmitLength = chosenLength ?: 6,
                        showIndicators = chosenLength != null,
                        enabled = chosenLength != null,
                        errorMessage = pinSetup.errorMessage,
                        onPinChange = { value -> pinSetup = pinSetup.updateInput(value) },
                        onSubmit = {
                            val (nextState, saved) = pinSetup.advanceOrSave(onSetupPin)
                            pinSetup = nextState
                            if (saved) {
                                showPinEditor = false
                                pinSetup = PinSetupState()
                            }
                        },
                        submitLabel = pinSetup.submitLabel
                    )
                    if (securityState.pinConfigured) {
                        TextButton(
                            onClick = {
                                pinSetup = PinSetupState()
                                showPinEditor = false
                            },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .height(48.dp)
                                .testTag("onboarding_cancel_pin_change_button")
                        ) {
                            Text("Cancel", color = ext.textSecondary)
                        }
                    }
                }
            }
        }

        // 2. BIOMETRIC AUTHENTICATION
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val bioActive = securityState.biometricEnabled && bioReady
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = when {
                                bioActive -> StatusPresent
                                bioReady -> ext.accent
                                biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> StatusLeave
                                else -> ext.textSecondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "Biometrics",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                    }
                    StatusPill(
                        text = when {
                            bioActive -> "Enabled"
                            bioReady -> "Optional"
                            biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> "Not Enrolled"
                            else -> "Unavailable"
                        },
                        color = when {
                            bioActive -> StatusPresent
                            bioReady -> StatusLeave
                            biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> StatusLeave
                            else -> ext.textSecondary
                        }
                    )
                }

                when {
                    bioActive -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("onboarding_bio_active_row")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(18.dp))
                            Text(
                                "Strong biometric unlock verified and active. Your app PIN remains available as the fallback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusPresent
                            )
                        }
                    }

                    bioReady -> {
                        Text(
                            text = "Biometric hardware is ready. Verify now for faster unlock, or continue with your app PIN and enable biometrics later in Security settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                        Button(
                            onClick = onVerifyBiometric,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("onboarding_enable_biometric_button")
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Verify & Enable Biometrics")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAcknowledgeBiometricFallback(!securityState.biometricFallbackAcknowledged) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = securityState.biometricFallbackAcknowledged,
                                onCheckedChange = onAcknowledgeBiometricFallback,
                                colors = CheckboxDefaults.colors(checkedColor = ext.accent),
                                modifier = Modifier.testTag("onboarding_bio_fallback_checkbox")
                            )
                            Text(
                                text = "Continue with app PIN only for now (enable biometrics later in Security settings)",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }

                    biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> {
                        Text(
                            text = biometricStatus.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            modifier = Modifier.testTag("onboarding_bio_not_enrolled_text")
                        )
                        OutlinedButton(
                            onClick = onOpenBiometricSettings,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("onboarding_open_bio_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Device Biometric Settings")
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Optional: you can continue now using your app PIN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = com.attendx.nova.data.OnboardingValidation.BIOMETRICS_UNAVAILABLE_MESSAGE,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            modifier = Modifier.testTag("onboarding_bio_unavailable_text")
                        )
                    }
                }
            }
        }

        // 3. OPTIONAL PATTERN LOCK
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Pattern, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                        Text("Pattern Lock", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ext.textPrimary)
                    }
                    StatusPill(
                        text = if (securityState.patternConfigured) "Set" else "Optional",
                        color = if (securityState.patternConfigured) StatusPresent else ext.textSecondary
                    )
                }

                if (showPatternEditor) {
                    PatternLockPad(
                        selectedNodes = patternNodes,
                        onNodesChanged = { patternNodes = it; patternError = null },
                        onPatternFinished = { /* Save via button for accessibility */ }
                    )
                    if (!patternError.isNullOrBlank()) {
                        Text(patternError!!, style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showPatternEditor = false; patternNodes = emptyList(); patternError = null },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Cancel") }
                        Button(
                            onClick = {
                                val err = onSetPattern(patternNodes)
                                if (err != null) {
                                    patternError = err
                                } else {
                                    showPatternEditor = false
                                    patternNodes = emptyList()
                                    patternError = null
                                }
                            },
                            enabled = patternNodes.size >= 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("onboarding_save_pattern_button")
                        ) { Text("Save Pattern") }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showPatternEditor = true; patternNodes = emptyList(); patternError = null },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("onboarding_setup_pattern_button")
                        ) {
                            Text(if (securityState.patternConfigured) "Change Pattern" else "Add Pattern")
                        }
                        if (securityState.patternConfigured) {
                            TextButton(
                                onClick = onClearPattern,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Remove", color = StatusAbsent)
                            }
                        }
                    }
                }
            }
        }

        // 4. UNAVAILABLE CLOUD-DEPENDENT ITEMS (Transparent & honest)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UnavailableOptionRow(
                    icon = Icons.Rounded.Key,
                    title = "Passkey (WebAuthn / Credential Manager)",
                    reason = "Unavailable — requires a verified relying-party domain and Digital Asset Links backend."
                )
                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f))
                UnavailableOptionRow(
                    icon = Icons.Rounded.Security,
                    title = "Recovery Security Question",
                    reason = "Unavailable — requires approved server-side recovery verification; never stored in plaintext."
                )
            }
        }
    }
}

@Composable
private fun UnavailableOptionRow(
    icon: ImageVector,
    title: String,
    reason: String
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.75f),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ext.textSecondary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = ext.textPrimary, modifier = Modifier.weight(1f, fill = false))
                StatusPill("Unavailable", StatusLeave)
            }
            Text(reason, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
    }
}

private data class ConfettiPiece(
    val angleRad: Float,
    val speed: Float,
    val sizeW: Float,
    val sizeH: Float,
    val spin: Float,
    val color: Color
)

/**
 * Step 7 of 7 — Setup-complete celebration matching Reference Image 6:
 * Rounded translucent purple card, "Welcome!", glowing pink/violet circular checkmark,
 * "You're all set!", personalized message, Analytics/Students/Timetable pills,
 * violet-to-pink "Enter Dashboard >" CTA, and a brief non-blocking confetti/paper-cracker burst.
 */
@Composable
fun OnboardingDoneStep(
    repName: String,
    onEnterDashboard: () -> Unit
) {
    val animMode = LocalAnimationMode.current
    val firstName = remember(repName) { AuthProfilePrefillHelper.firstNameOrFallback(repName, "Class Rep") }

    var replayKey by remember { mutableIntStateOf(0) }
    val burstProgress = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val checkScale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.72f) }

    val confetti = remember(animMode) {
        val palette = listOf(
            Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFF60A5FA),
            Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFFE879F9)
        )
        val rng = Random(42)
        val count = if (animMode == AnimationMode.HIGH) 34 else 20
        List(count) { i ->
            val leftSide = i % 2 == 0
            val baseAngle = if (leftSide) (-0.95f..0.15f) else (2.98f..4.08f)
            val a = baseAngle.start + rng.nextFloat() * (baseAngle.endInclusive - baseAngle.start)
            ConfettiPiece(
                angleRad = a,
                speed = 0.55f + rng.nextFloat() * 0.75f,
                sizeW = 5f + rng.nextFloat() * 6f,
                sizeH = 3f + rng.nextFloat() * 4f,
                spin = (rng.nextFloat() - 0.5f) * 320f,
                color = palette[i % palette.size]
            )
        }
    }

    LaunchedEffect(replayKey, animMode) {
        if (animMode == AnimationMode.OFF) {
            burstProgress.snapTo(1f)
            checkScale.snapTo(1f)
        } else {
            burstProgress.snapTo(0f)
            checkScale.snapTo(0.74f)
            checkScale.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            burstProgress.animateTo(1f, tween(if (animMode == AnimationMode.HIGH) 1500 else 1100, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_done_step"),
        contentAlignment = Alignment.Center
    ) {
        // Non-blocking translucent purple glass card matching Reference Image 6
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4C2C72).copy(alpha = 0.88f),
                            Color(0xFF361D57).copy(alpha = 0.90f)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    text = "Welcome!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )

                // Large circular glowing checkmark badge (Image 6)
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .scale(checkScale.value),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(118.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFFC084FC).copy(alpha = 0.32f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF6B3E94), Color(0xFF7B3D86))
                                )
                            )
                            .border(1.5.dp, Color(0xFFD8A4F2).copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Setup complete",
                            tint = Color(0xFFF3A1DB),
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "You're all set!",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = buildAnnotatedString {
                            append("Welcome aboard, ")
                            withStyle(SpanStyle(color = Color(0xFFC79BFF), fontWeight = FontWeight.Bold)) {
                                append(firstName)
                            }
                            append("! Your ClassRep journey starts now.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFDCCFF0),
                        textAlign = TextAlign.Center
                    )
                }

                // Feature preview pills matching Image 6
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureChip(Icons.Rounded.Analytics, "Analytics")
                    FeatureChip(Icons.Rounded.Groups, "Students")
                    FeatureChip(Icons.Rounded.CalendarMonth, "Timetable")
                }

                Spacer(Modifier.height(4.dp))

                // Immediately usable violet-to-pink "Enter Dashboard >" button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF9F7AEA), Color(0xFFE972B9))
                            )
                        )
                        .clickable(onClick = onEnterDashboard)
                        .testTag("enter_dashboard_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Enter Dashboard",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (animMode != AnimationMode.OFF) {
                    TextButton(
                        onClick = { replayKey++ },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("replay_celebration_button")
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, tint = Color(0xFFDCCFF0), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Replay Celebration", style = MaterialTheme.typography.labelMedium, color = Color(0xFFDCCFF0))
                    }
                }
            }
        }

        // Brief non-blocking confetti/paper-cracker overlay (does not intercept touches)
        if (animMode != AnimationMode.OFF && burstProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize().matchParentSize()) {
                val t = burstProgress.value
                val fade = (1f - t).coerceIn(0f, 1f)
                val originLeft = Offset(size.width * 0.08f, size.height * 0.65f)
                val originRight = Offset(size.width * 0.92f, size.height * 0.65f)
                val gravity = 280f * t * t
                confetti.forEachIndexed { idx, piece ->
                    val origin = if (idx % 2 == 0) originLeft else originRight
                    val dist = piece.speed * size.width * 0.52f * t
                    val px = origin.x + cos(piece.angleRad) * dist
                    val py = origin.y + sin(piece.angleRad) * dist + gravity
                    rotate(degrees = piece.spin * t, pivot = Offset(px, py)) {
                        drawRect(
                            color = piece.color.copy(alpha = fade * 0.9f),
                            topLeft = Offset(px, py),
                            size = Size(piece.sizeW.dp.toPx(), piece.sizeH.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureChip(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFFD6BCFA), modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE9DDFF))
        }
    }
}
