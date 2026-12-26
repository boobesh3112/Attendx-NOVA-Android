package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.AuthProfilePrefillHelper
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.OnboardingMissingRequirement
import com.attendx.nova.data.OnboardingValidation
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.fieldValidationSemantics
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.ui.theme.ThemeMode

private val STEP_LABELS = listOf("Start", "Info", "Secure", "Time", "Prefs", "Review", "Done")

/**
 * Full 7-stage onboarding wizard matching Reference Images 3 & 6 plus existing Stitch references.
 * Persists progress after each step so interrupted users resume cleanly where they left off.
 */
@Composable
fun OnboardingWizardScreen(
    initialStepIndex: Int,
    authSession: AuthSession,
    initialProfile: ClassProfile,
    initialPreferences: AppPreferences,
    securityState: SecuritySetupState,
    biometricStatus: BiometricHardwareStatus,
    existingPeriodsCount: Int,
    onStepChanged: (Int) -> Unit,
    onConsentChanged: (termsAccepted: Boolean, privacyAccepted: Boolean) -> Unit,
    onDraftProfileChanged: (ClassProfile) -> Unit,
    onDraftPreferencesChanged: (AppPreferences) -> Unit,
    onSetupPin: (pin: String, confirm: String, expectedLength: Int?) -> String?,
    onSetPattern: (List<Int>) -> String?,
    onClearPattern: () -> Unit,
    onVerifyBiometric: () -> Unit,
    onAcknowledgeBiometricFallback: (Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onBackToLogin: () -> Unit,
    onFinalizeSetup: (
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean
    ) -> Boolean,
    onComplete: (
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean
    ) -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current

    var step by remember { mutableIntStateOf(initialStepIndex.coerceIn(0, 6)) }
    var termsAccepted by remember { mutableStateOf(initialPreferences.termsAccepted) }
    var privacyAccepted by remember { mutableStateOf(initialPreferences.privacyAccepted) }

    var profile by remember { mutableStateOf(initialProfile) }
    var prefs by remember { mutableStateOf(initialPreferences.copy(onboardingStepIndex = initialStepIndex.coerceIn(0, 6))) }
    var useDefaultTimetable by remember { mutableStateOf(existingPeriodsCount == 0) }
    var academicError by remember { mutableStateOf<String?>(null) }
    var showAcademicYearModal by remember { mutableStateOf(false) }
    var policyDialog by remember { mutableStateOf<String?>(null) }

    val bioReady = biometricStatus == BiometricHardwareStatus.READY
    val securitySatisfied = securityState.isMandatoryRequirementSatisfied(bioReady)
    val consentSatisfied = termsAccepted && privacyAccepted
    val missingForCompletion = OnboardingValidation.missingRequirementsForCompletion(
        profile = profile,
        termsAccepted = termsAccepted,
        privacyAccepted = privacyAccepted,
        security = securityState,
        biometricStatus = biometricStatus
    )

    fun moveTo(nextStep: Int) {
        val clamped = nextStep.coerceIn(0, 6)
        step = clamped
        prefs = prefs.copy(
            onboardingStepIndex = clamped,
            termsAccepted = termsAccepted,
            privacyAccepted = privacyAccepted
        )
        onStepChanged(clamped)
    }

    val canAdvance = when (step) {
        0 -> consentSatisfied
        2 -> securitySatisfied
        5 -> missingForCompletion.isEmpty()
        else -> true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1F0C38), Color(0xFF17082C), Color(0xFF0E041C))
                )
            )
            .testTag("onboarding_wizard_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step < 6) {
                // Header + 7-node circular stepper (matching Reference Image 3)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (step == 0) "Create Account" else "Workspace Setup",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Step ${step + 1} of 7",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }

                SevenStageStepper(
                    currentStep = step,
                    onTapCompletedStep = { target ->
                        if (target < step) moveTo(target)
                    }
                )
            }

            // Scrollable stage content inside rounded glass panel (except Step 7 which brings its own card)
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (animMode == AnimationMode.OFF) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (targetState >= initialState) 1 else -1
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { dir * it / 8 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -dir * it / 8 })
                        }
                    },
                    label = "onboarding_step"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(vertical = 4.dp),
                        verticalArrangement = if (currentStep == 6) Arrangement.Center else Arrangement.Top
                    ) {
                        if (currentStep == 6) {
                            OnboardingDoneStep(
                                repName = profile.repName.ifBlank { authSession.displayName },
                                onEnterDashboard = {
                                    onComplete(profile, prefs.copy(termsAccepted = termsAccepted, privacyAccepted = privacyAccepted), useDefaultTimetable)
                                }
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = Color(0xFF281743).copy(alpha = 0.86f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    when (currentStep) {
                                        0 -> Step1WelcomeAndConsent(
                                            displayName = profile.repName.ifBlank { authSession.displayName },
                                            termsAccepted = termsAccepted,
                                            privacyAccepted = privacyAccepted,
                                            onTermsChanged = { checked ->
                                                termsAccepted = checked
                                                prefs = prefs.copy(termsAccepted = checked)
                                                onConsentChanged(checked, privacyAccepted)
                                            },
                                            onPrivacyChanged = { checked ->
                                                privacyAccepted = checked
                                                prefs = prefs.copy(privacyAccepted = checked)
                                                onConsentChanged(termsAccepted, checked)
                                            },
                                            onOpenTerms = { policyDialog = "terms" },
                                            onOpenPrivacy = { policyDialog = "privacy" }
                                        )

                                        1 -> Step2AcademicDetails(
                                            profile = profile,
                                            errorText = academicError,
                                            onChange = { updated ->
                                                profile = updated
                                                academicError = null
                                                onDraftProfileChanged(updated)
                                            },
                                            onOpenAcademicYear = { showAcademicYearModal = true }
                                        )

                                        2 -> OnboardingSecurityStep(
                                            securityState = securityState,
                                            biometricStatus = biometricStatus,
                                            onSetupPin = onSetupPin,
                                            onSetPattern = onSetPattern,
                                            onClearPattern = onClearPattern,
                                            onVerifyBiometric = onVerifyBiometric,
                                            onAcknowledgeBiometricFallback = onAcknowledgeBiometricFallback,
                                            onOpenBiometricSettings = onOpenBiometricSettings
                                        )

                                        3 -> Step4TimetableTemplate(
                                            existingPeriodsCount = existingPeriodsCount,
                                            useDefaultTimetable = useDefaultTimetable,
                                            onToggleTemplate = { useDefaultTimetable = it }
                                        )

                                        4 -> Step5PreferencesAndCompanion(
                                            prefs = prefs,
                                            onChange = { updated ->
                                                val safeUpdated = updated.copy(
                                                    onboardingStepIndex = step,
                                                    termsAccepted = termsAccepted,
                                                    privacyAccepted = privacyAccepted
                                                )
                                                prefs = safeUpdated
                                                onDraftPreferencesChanged(safeUpdated)
                                            }
                                        )

                                        5 -> Step6ReviewSummary(
                                            session = authSession,
                                            profile = profile,
                                            prefs = prefs,
                                            securityState = securityState,
                                            biometricStatus = biometricStatus,
                                            missingRequirements = missingForCompletion,
                                            useDefaultTimetable = useDefaultTimetable,
                                            onJumpToStep = { moveTo(it) }
                                        )
                                    }

                                    // Explain why Next / Finish Setup is disabled instead of failing silently
                                    val stepBlockerMessage = when {
                                        currentStep == 2 && !securityState.pinConfigured ->
                                            "Choose and confirm a 4-digit or 6-digit app PIN above to continue."
                                        currentStep == 2 && bioReady && !securityState.biometricEnabled && !securityState.biometricFallbackAcknowledged ->
                                            "Verify biometrics or check 'Continue with app PIN only for now' above to continue."
                                        currentStep == 5 && missingForCompletion.isNotEmpty() ->
                                            "Complete the required items highlighted above before finishing setup."
                                        else -> null
                                    }
                                    if (stepBlockerMessage != null) {
                                        AttendXInlineError(
                                            errorText = stepBlockerMessage,
                                            testTag = if (currentStep == 5) "onboarding_review_blocker" else "onboarding_security_blocker"
                                        )
                                    }

                                    // Back / Next footer bar (matches Image 3 button styling)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (currentStep == 0) onBackToLogin() else moveTo(currentStep - 1)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("onboarding_back_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Back", color = Color(0xFFD9C7F7))
                                        }

                                        Spacer(Modifier.weight(1f))

                                        val nextLabel = if (currentStep == 5) "Finish Setup" else "Next"
                                        Box(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (canAdvance) {
                                                        Brush.horizontalGradient(listOf(Color(0xFF9F7AEA), Color(0xFFE972B9)))
                                                    } else {
                                                        Brush.horizontalGradient(listOf(Color(0xFF56446E), Color(0xFF56446E)))
                                                    }
                                                )
                                                .clickable(enabled = canAdvance) {
                                                    if (currentStep == 1) {
                                                        val err = OnboardingValidation.validateAcademicStep(profile)
                                                        if (err != null) {
                                                            academicError = err
                                                            return@clickable
                                                        }
                                                    }
                                                    if (currentStep == 5) {
                                                        val saved = onFinalizeSetup(
                                                            profile,
                                                            prefs.copy(termsAccepted = termsAccepted, privacyAccepted = privacyAccepted),
                                                            useDefaultTimetable
                                                        )
                                                        if (saved) moveTo(6)
                                                        return@clickable
                                                    }
                                                    moveTo(currentStep + 1)
                                                }
                                                .padding(horizontal = 24.dp)
                                                .testTag("onboarding_next_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = nextLabel,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (canAdvance) Color.White else Color.White.copy(alpha = 0.55f)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = if (canAdvance) Color.White else Color.White.copy(alpha = 0.55f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (currentStep == 0) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Already have an account? ",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.textSecondary
                                            )
                                            Text(
                                                text = "Login",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color(0xFFB794F6),
                                                modifier = Modifier
                                                    .clickable(onClick = onBackToLogin)
                                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                                    .testTag("onboarding_login_link")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAcademicYearModal) {
        AcademicYearModal(
            initialStartYear = profile.academicYearStart,
            initialEndYear = profile.academicYearEnd,
            onDismiss = { showAcademicYearModal = false },
            onConfirm = { s, e ->
                val updated = profile.copy(academicYearStart = s, academicYearEnd = e)
                profile = updated
                onDraftProfileChanged(updated)
                showAcademicYearModal = false
            }
        )
    }

    if (policyDialog != null) {
        val isTerms = policyDialog == "terms"
        AttendXModalDialog(
            title = if (isTerms) "Terms & Conditions" else "Privacy Policy",
            severity = FeedbackSeverity.INFO,
            confirmLabel = "Close",
            onConfirm = { policyDialog = null },
            onDismiss = { policyDialog = null },
            onDismissAction = null,
            testTag = "onboarding_policy_modal"
        ) {
            Text(
                if (isTerms) {
                    "AttendX Nova helps Class Representatives track attendance locally on their Android device. " +
                        "You are responsible for ensuring student roster accuracy and following your institution's data guidelines. " +
                        "Local backups and exported reports are controlled solely by you."
                } else {
                    "AttendX Nova stores attendance records, schedules, faculty, and profile fields strictly on this device. " +
                        "Your PIN and optional lock pattern are hashed with PBKDF2-HMAC-SHA256 and random salts, and excluded from JSON exports and Android Auto Backup. " +
                        "No student data is sent to cloud servers unless you explicitly configure an approved backend."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
        }
    }
}

@Composable
private fun SevenStageStepper(
    currentStep: Int,
    onTapCompletedStep: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        STEP_LABELS.forEachIndexed { idx, label ->
            val active = idx == currentStep
            val done = idx < currentStep
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = done) { onTapCompletedStep(idx) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.5.dp)
                            .background(
                                when {
                                    idx == 0 -> Color.Transparent
                                    idx <= currentStep -> Color(0xFFB794F6)
                                    else -> Color.White.copy(alpha = 0.16f)
                                }
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> Color(0xFF7C4DFF)
                                    done -> Color(0xFF5B3B96)
                                    else -> Color.White.copy(alpha = 0.08f)
                                }
                            )
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = when {
                                    active -> Color(0xFFE9D8FD)
                                    done -> Color(0xFFB794F6)
                                    else -> Color.White.copy(alpha = 0.22f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Icon(Icons.Rounded.Check, contentDescription = "Completed", tint = Color.White, modifier = Modifier.size(14.dp))
                        } else {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else Color(0xFFB8ABC9)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.5.dp)
                            .background(
                                when {
                                    idx == STEP_LABELS.lastIndex -> Color.Transparent
                                    idx < currentStep -> Color(0xFFB794F6)
                                    else -> Color.White.copy(alpha = 0.16f)
                                }
                            )
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (active) Color(0xFFC49BFF) else Color(0xFF9F91B5),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun Step1WelcomeAndConsent(
    displayName: String,
    termsAccepted: Boolean,
    privacyAccepted: Boolean,
    onTermsChanged: (Boolean) -> Unit,
    onPrivacyChanged: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val firstName = remember(displayName) { AuthProfilePrefillHelper.firstNameOrFallback(displayName, "there") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF6B3FA0), Color(0xFF42216B)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.School, contentDescription = null, tint = Color(0xFFF6C453), modifier = Modifier.size(34.dp))
        }

        Text(
            text = "Welcome, $firstName!",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Let's set up your ClassRep account in a few quick steps. Please review and accept our policies to start.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFD5C8E8),
            textAlign = TextAlign.Center
        )

        PreviewPillRow(Icons.Rounded.School, "Academic details", Color(0xFFFBBF24))
        PreviewPillRow(Icons.Rounded.Lock, "Security setup", Color(0xFFFB923C))
        PreviewPillRow(Icons.Rounded.Palette, "Your preferences", Color(0xFFF472B6))

        // Unchecked-by-default explicit consent card (Reference Image 3)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "TERMS & PRIVACY POLICY *",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = Color(0xFFE9DDFF)
            )
            ConsentCheckboxRow(
                checked = termsAccepted,
                linkText = "Terms & Conditions",
                checkboxTag = "onboarding_terms_checkbox",
                onCheckedChange = onTermsChanged,
                onOpenLink = onOpenTerms
            )
            ConsentCheckboxRow(
                checked = privacyAccepted,
                linkText = "Privacy Policy",
                checkboxTag = "onboarding_privacy_checkbox",
                onCheckedChange = onPrivacyChanged,
                onOpenLink = onOpenPrivacy
            )
            if (!termsAccepted || !privacyAccepted) {
                Text(
                    text = "Check both boxes to continue.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
        }
    }
}

@Composable
private fun PreviewPillRow(icon: ImageVector, label: String, tint: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
    }
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    linkText: String,
    checkboxTag: String,
    onCheckedChange: (Boolean) -> Unit,
    onOpenLink: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = Color(0xFF9F7AEA),
                uncheckedColor = Color(0xFFB5A3CE)
            ),
            modifier = Modifier.testTag(checkboxTag)
        )
        Text("I agree to the ", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE5DBF5))
        Text(
            text = linkText,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline
            ),
            color = Color(0xFFA78BFA),
            modifier = Modifier
                .clickable(onClick = onOpenLink)
                .padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun Step2AcademicDetails(
    profile: ClassProfile,
    errorText: String?,
    onChange: (ClassProfile) -> Unit,
    onOpenAcademicYear: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val studyYears = listOf("1st Year", "2nd Year", "3rd Year", "4th Year")
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFFA855F7),
        unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color(0xFFD6BCFA),
        unfocusedLabelColor = ext.textSecondary
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Academic & Tutor Details", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
        Text("Fill in your class details. You can edit any of these later in Settings → Account.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)

        AttendXInlineError(errorText = errorText, testTag = "onboarding_academic_error")

        OutlinedTextField(
            value = profile.institution,
            onValueChange = { onChange(profile.copy(institution = it)) },
            label = { Text("College / Institution *") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("onb_college_input")
        )
        OutlinedTextField(
            value = profile.department,
            onValueChange = { onChange(profile.copy(department = it)) },
            label = { Text("Department *") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("onb_department_input")
        )
        OutlinedTextField(
            value = profile.branch,
            onValueChange = { onChange(profile.copy(branch = it)) },
            label = { Text("Branch / Specialization") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = profile.className,
                onValueChange = { onChange(profile.copy(className = it)) },
                label = { Text("Class Name *") },
                placeholder = { Text("e.g. AIDS102") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("onb_class_name_input")
            )
            OutlinedTextField(
                value = profile.section,
                onValueChange = { onChange(profile.copy(section = it)) },
                label = { Text("Section") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = profile.semester,
            onValueChange = { onChange(profile.copy(semester = it)) },
            label = { Text("Semester") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Separate Academic Year batch range picker (reusing existing modal)
        OutlinedButton(
            onClick = onOpenAcademicYear,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onb_academic_year_button")
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color(0xFFD6BCFA), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (profile.academicYearLabel.isNotBlank()) "Academic Year: ${profile.academicYearLabel}" else "Select Academic Year Batch",
                color = Color.White
            )
        }

        // Separate Study Year selector
        Text("Current Study Year", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            studyYears.forEach { yr ->
                val active = profile.year == yr
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) Color(0xFF7C4DFF) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (active) Color(0xFFD6BCFA) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .clickable { onChange(profile.copy(year = yr)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(yr.replace(" Year", ""), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))
        Text("Rep & Tutor Contact", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))

        val repPhoneError = if (profile.phone.isNotBlank()) ProfileValidation.validatePhone(profile.phone, label = "Class Rep phone") else null
        val tutorPhoneError = if (profile.tutorPhone.isNotBlank()) ProfileValidation.validatePhone(profile.tutorPhone, label = "Tutor phone") else null
        val tutorEmailError = if (profile.tutorEmail.isNotBlank()) ProfileValidation.validateEmail(profile.tutorEmail, required = false) else null

        Column {
            OutlinedTextField(
                value = profile.phone,
                onValueChange = { onChange(profile.copy(phone = ProfileValidation.filterPhoneInput(it))) },
                label = { Text("Class Rep Phone") },
                singleLine = true,
                isError = repPhoneError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .fieldValidationSemantics(repPhoneError)
            )
            AttendXInlineError(errorText = repPhoneError, testTag = "onb_rep_phone_error")
        }
        OutlinedTextField(
            value = profile.tutorName,
            onValueChange = { onChange(profile.copy(tutorName = it)) },
            label = { Text("Class Tutor Name") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Column {
            OutlinedTextField(
                value = profile.tutorPhone,
                onValueChange = { onChange(profile.copy(tutorPhone = ProfileValidation.filterPhoneInput(it))) },
                label = { Text("Tutor Phone") },
                singleLine = true,
                isError = tutorPhoneError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .fieldValidationSemantics(tutorPhoneError)
            )
            AttendXInlineError(errorText = tutorPhoneError, testTag = "onb_tutor_phone_error")
        }
        Column {
            OutlinedTextField(
                value = profile.tutorEmail,
                onValueChange = { onChange(profile.copy(tutorEmail = ProfileValidation.filterEmailInput(it))) },
                label = { Text("Tutor Email") },
                singleLine = true,
                isError = tutorEmailError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .fieldValidationSemantics(tutorEmailError)
            )
            AttendXInlineError(errorText = tutorEmailError, testTag = "onb_tutor_email_error")
        }
    }
}

@Composable
private fun Step4TimetableTemplate(
    existingPeriodsCount: Int,
    useDefaultTimetable: Boolean,
    onToggleTemplate: (Boolean) -> Unit
) {
    val ext = LocalAttendXColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Timetable Setup", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
        Text(
            text = if (existingPeriodsCount > 0) {
                "You already have $existingPeriodsCount timetable period(s) saved. They will be kept intact."
            } else {
                "Start with an 8-period Mon–Sat template (08:40–16:00) or build your schedule manually later."
            },
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
        if (existingPeriodsCount == 0) {
            OptionCard(
                title = "Use 8-Period Template",
                subtitle = "Pre-fills Mon–Sat periods & breaks you can edit anytime.",
                selected = useDefaultTimetable,
                onClick = { onToggleTemplate(true) }
            )
            OptionCard(
                title = "Start with Empty Timetable",
                subtitle = "Add your own custom subjects and timings in Schedule.",
                selected = !useDefaultTimetable,
                onClick = { onToggleTemplate(false) }
            )
        }
    }
}

@Composable
private fun Step5PreferencesAndCompanion(
    prefs: AppPreferences,
    onChange: (AppPreferences) -> Unit
) {
    val ext = LocalAttendXColors.current
    val selectedAccent = AccentOption.entries.firstOrNull { it.name == prefs.accentName } ?: AccentOption.PURPLE
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Preferences & Companion", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)

        Text("Theme Mode", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val active = prefs.themeModeName == mode.name
                ChipChoice(mode.label, active, { onChange(prefs.copy(themeModeName = mode.name)) }, Modifier.weight(1f), activeColor = selectedAccent.container)
            }
        }

        Text("Accent Color", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentOption.entries.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { acc ->
                        val active = prefs.accentName == acc.name
                        val shortName = when (acc) {
                            AccentOption.PURPLE -> "Violet"
                            AccentOption.BLUE -> "Blue"
                            AccentOption.GREEN -> "Emerald"
                            AccentOption.ORANGE -> "Sunset"
                            AccentOption.PINK -> "Pink"
                            AccentOption.TEAL -> "Teal"
                        }
                        AccentColorChoiceChip(
                            label = shortName,
                            color = acc.primary,
                            active = active,
                            onClick = { onChange(prefs.copy(accentName = acc.name)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onb_accent_${acc.name.lowercase()}")
                        )
                    }
                }
            }
        }

        Text("Animation Quality", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationMode.entries.forEach { mode ->
                val active = prefs.animationModeName == mode.name
                ChipChoice(mode.label, active, { onChange(prefs.copy(animationModeName = mode.name)) }, Modifier.weight(1f), activeColor = selectedAccent.container)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Sound Effects", color = Color.White)
            Switch(checked = prefs.soundEnabled, onCheckedChange = { onChange(prefs.copy(soundEnabled = it)) })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Haptic Feedback", color = Color.White)
            Switch(checked = prefs.hapticsEnabled, onCheckedChange = { onChange(prefs.copy(hapticsEnabled = it)) })
        }

        Column {
            Text("Low-Attendance Warning: ${prefs.lowAttendanceThreshold}%", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))
            Slider(
                value = prefs.lowAttendanceThreshold.toFloat(),
                onValueChange = { onChange(prefs.copy(lowAttendanceThreshold = it.toInt())) },
                valueRange = 50f..95f
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFE972B9), modifier = Modifier.size(18.dp))
            Text("AI Companion Style", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD6BCFA))
        }
        Text(
            "Select your floating assistant style. Cloud AI replies stay offline until a backend is configured.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompanionStyle.entries.take(3).forEach { style ->
                ChipChoice(
                    label = "${style.emoji} ${style.displayName}",
                    active = prefs.aiCompanionId == style.id,
                    onClick = { onChange(prefs.copy(aiCompanionId = style.id)) },
                    modifier = Modifier.weight(1f),
                    activeColor = Color(style.accentHex)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompanionStyle.entries.drop(3).forEach { style ->
                ChipChoice(
                    label = "${style.emoji} ${style.displayName}",
                    active = prefs.aiCompanionId == style.id,
                    onClick = { onChange(prefs.copy(aiCompanionId = style.id)) },
                    modifier = Modifier.weight(1f),
                    activeColor = Color(style.accentHex)
                )
            }
        }
    }
}

@Composable
private fun Step6ReviewSummary(
    session: AuthSession,
    profile: ClassProfile,
    prefs: AppPreferences,
    securityState: SecuritySetupState,
    biometricStatus: BiometricHardwareStatus,
    missingRequirements: List<OnboardingMissingRequirement>,
    useDefaultTimetable: Boolean,
    onJumpToStep: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Review & Confirm", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
        Text("Check your details before finishing. Sensitive credentials are never displayed.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5C8E8))

        if (missingRequirements.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF59E0B).copy(alpha = 0.14f))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .testTag("onboarding_review_missing_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Action needed before finishing",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFFCD34D)
                )
                missingRequirements.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.sectionTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = item.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFDE68A)
                            )
                        }
                        TextButton(
                            onClick = { onJumpToStep(item.targetStep) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("onboarding_fix_step_${item.targetStep}_button")
                        ) {
                            Text("Edit", color = Color(0xFFFCD34D), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        ReviewRow("Account", "${session.mode.label}\n${profile.repName} • ${profile.repEmail.ifBlank { "No email" }}", 0, onJumpToStep)
        ReviewRow("Academic", "${profile.institution.ifBlank { "—" }}\n${profile.classLabel} • ${profile.year} • ${profile.academicYearLabel.ifBlank { "Batch not set" }}", 1, onJumpToStep)
        val securitySummaryLine = OnboardingValidation.securityReviewSummaryLine(securityState, biometricStatus)
        val pinDetail = when {
            !securityState.pinConfigured -> "Set a 4-digit or 6-digit PIN"
            securityState.pinLength == 4 -> "4-digit PIN (hashed)"
            securityState.pinLength == 6 -> "6-digit PIN (hashed)"
            else -> "Legacy PIN (hashed)"
        }
        val patternLine = if (securityState.patternConfigured) "Set (hashed)" else "Not set"
        ReviewRow(
            "Security",
            "$securitySummaryLine\n$pinDetail • Pattern: $patternLine",
            2,
            onJumpToStep,
            testTag = "onboarding_review_security_row"
        )
        ReviewRow("Timetable", if (useDefaultTimetable) "8-period Mon–Sat template" else "Keep current / empty", 3, onJumpToStep)
        ReviewRow("Preferences", "${prefs.themeModeName} • ${prefs.animationModeName} • Companion: ${CompanionStyle.fromId(prefs.aiCompanionId).displayName}", 4, onJumpToStep)
    }
}

@Composable
private fun ReviewRow(
    title: String,
    detail: String,
    targetStep: Int,
    onEdit: (Int) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFFD6BCFA))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
        }
        TextButton(onClick = { onEdit(targetStep) }, modifier = Modifier.height(48.dp)) {
            Text("Edit", color = Color(0xFFE972B9))
        }
    }
}

@Composable
private fun OptionCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF7C4DFF).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Color(0xFFD6BCFA) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5C8E8))
        }
        if (selected) {
            StatusPill("Selected", StatusPresent)
        }
    }
}

@Composable
private fun AccentColorChoiceChip(
    label: String,
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) color.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) color else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (active) 1.5.dp else 1.dp,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (active) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun ChipChoice(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color(0xFF7C4DFF)
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) activeColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (active) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
    }
}
