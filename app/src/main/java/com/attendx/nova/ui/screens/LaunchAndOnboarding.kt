package com.attendx.nova.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendXDefaults
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.ui.components.AttendXBackground
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.ui.theme.ThemeMode
import kotlinx.coroutines.delay

@Composable
fun LaunchIntroScreen(
    onFinished: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val scale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.82f) }
    val alpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (animMode != AnimationMode.OFF) {
            alpha.animateTo(1f, tween(420))
            scale.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            delay(650)
        } else {
            delay(250)
        }
        onFinished()
    }

    AttendXBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .scale(scale.value)
                    .alpha(alpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.5.dp, ext.accent.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.attendx_logo),
                        contentDescription = stringResource(R.string.cd_attendx_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "ATTENDX NOVA",
                    style = MaterialTheme.typography.displayMedium.copy(
                        letterSpacing = 2.4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ext.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.textSecondary
                )
            }
            TextButton(
                onClick = onFinished,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .testTag("skip_splash_button")
            ) {
                Text("Skip", color = ext.textSecondary)
            }
        }
    }
}

private val OnboardingStepLabels = listOf(
    "Welcome",
    "Academic",
    "Security",
    "Timetable",
    "Preferences",
    "Review",
    "Done"
)

private enum class LegalModalType {
    TERMS,
    PRIVACY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingWizardScreen(
    initialProfile: ClassProfile,
    initialPreferences: AppPreferences,
    onComplete: (ClassProfile, AppPreferences, Boolean, Boolean) -> Unit,
    onSkip: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val totalSteps = OnboardingStepLabels.size // 7
    var step by remember { mutableIntStateOf(0) }

    // Step 1: Welcome & legal consent
    var acceptedTerms by remember { mutableStateOf(initialPreferences.termsAccepted) }
    var acceptedPrivacy by remember { mutableStateOf(initialPreferences.termsAccepted) }
    var activeLegalModal by remember { mutableStateOf<LegalModalType?>(null) }

    // Step 2: Academic profile
    var repName by remember { mutableStateOf(initialProfile.repName.takeIf { it != "Class Representative" } ?: "") }
    var institution by remember { mutableStateOf(initialProfile.institution) }
    var department by remember { mutableStateOf(initialProfile.department) }
    var section by remember { mutableStateOf(initialProfile.section.ifBlank { "Section A" }) }
    var semester by remember { mutableStateOf(initialProfile.semester.ifBlank { "Semester 1" }) }
    var year by remember { mutableStateOf(initialProfile.year.ifBlank { "1st Year" }) }
    var tutorName by remember { mutableStateOf(initialProfile.tutorName) }

    // Step 4: Timetable
    var useDefaultTimetable by remember { mutableStateOf(true) }
    val previewPeriods = remember {
        AttendXDefaults.defaultEightPeriodTimetable().filter { it.dayOfWeek == 1 }
    }

    // Step 5: Preferences
    var themeModeName by remember { mutableStateOf(initialPreferences.themeModeName) }
    var accentName by remember { mutableStateOf(initialPreferences.accentName) }
    var animationModeName by remember { mutableStateOf(initialPreferences.animationModeName) }
    var soundEnabled by remember { mutableStateOf(initialPreferences.soundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(initialPreferences.hapticsEnabled) }
    var lowThreshold by remember { mutableIntStateOf(initialPreferences.lowAttendanceThreshold) }

    // Step 7: Done celebration replay trigger
    var celebrationRun by remember { mutableIntStateOf(0) }

    BackHandler(enabled = step > 0) {
        step--
    }

    fun buildProfile(): ClassProfile = initialProfile.copy(
        repName = repName.trim().ifBlank { "Class Representative" },
        institution = institution.trim(),
        department = department.trim(),
        year = year.trim().ifBlank { "1st Year" },
        semester = semester.trim().ifBlank { "Semester 1" },
        section = section.trim().ifBlank { "Section A" },
        tutorName = tutorName.trim()
    )

    fun buildPreferences(): AppPreferences = initialPreferences.copy(
        themeModeName = themeModeName,
        accentName = accentName,
        animationModeName = animationModeName,
        soundEnabled = soundEnabled,
        hapticsEnabled = hapticsEnabled,
        lowAttendanceThreshold = lowThreshold.coerceIn(50, 95),
        onboardingCompleted = true,
        termsAccepted = acceptedTerms && acceptedPrivacy
    )

    val canAdvance = when (step) {
        0 -> acceptedTerms && acceptedPrivacy
        else -> true
    }

    AttendXBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top bar with Back, Step Counter, Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step-- },
                        modifier = Modifier.testTag("onboarding_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ext.textPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Step ${step + 1} of $totalSteps",
                        style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = ext.accent
                    )
                    Text(
                        text = OnboardingStepLabels[step],
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary
                    )
                }
                if (step < totalSteps - 1) {
                    TextButton(onClick = onSkip, modifier = Modifier.testTag("skip_onboarding_button")) {
                        Text("Skip", color = ext.textSecondary)
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // 7-Stage Numbered Stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OnboardingStepLabels.forEachIndexed { idx, label ->
                    val isDone = idx < step
                    val isActive = idx == step
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(
                                when {
                                    isActive -> ext.accentContainer
                                    isDone -> StatusPresent.copy(alpha = 0.16f)
                                    else -> ext.subtleFill
                                }
                            )
                            .border(
                                1.dp,
                                when {
                                    isActive -> ext.accent
                                    isDone -> StatusPresent.copy(alpha = 0.4f)
                                    else -> ext.glassBorder
                                },
                                CircleShape
                            )
                            .clickable(enabled = idx <= step) { step = idx }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("onboarding_step_${idx + 1}")
                    ) {
                        if (isDone) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = StatusPresent,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Text(
                                text = "${idx + 1}",
                                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (isActive) Color.White else ext.textSecondary
                            )
                        }
                        if (isActive) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> WelcomeStep(
                            acceptedTerms = acceptedTerms,
                            acceptedPrivacy = acceptedPrivacy,
                            onToggleTerms = { acceptedTerms = it },
                            onTogglePrivacy = { acceptedPrivacy = it },
                            onOpenTerms = { activeLegalModal = LegalModalType.TERMS },
                            onOpenPrivacy = { activeLegalModal = LegalModalType.PRIVACY },
                            onLoadSample = {
                                onComplete(
                                    initialProfile,
                                    buildPreferences().copy(termsAccepted = true),
                                    false,
                                    true
                                )
                            }
                        )

                        1 -> AcademicStep(
                            repName = repName,
                            institution = institution,
                            department = department,
                            year = year,
                            semester = semester,
                            section = section,
                            tutorName = tutorName,
                            onRepName = { repName = it },
                            onInstitution = { institution = it },
                            onDepartment = { department = it },
                            onYear = { year = it },
                            onSemester = { semester = it },
                            onSection = { section = it },
                            onTutorName = { tutorName = it }
                        )

                        2 -> SecurityHonestStep()

                        3 -> TimetableStep(
                            useDefaultTimetable = useDefaultTimetable,
                            previewPeriods = previewPeriods,
                            onSelectDefault = { useDefaultTimetable = it }
                        )

                        4 -> PreferencesStep(
                            themeModeName = themeModeName,
                            accentName = accentName,
                            animationModeName = animationModeName,
                            soundEnabled = soundEnabled,
                            hapticsEnabled = hapticsEnabled,
                            lowThreshold = lowThreshold,
                            onThemeMode = { themeModeName = it },
                            onAccent = { accentName = it },
                            onAnimationMode = { animationModeName = it },
                            onSound = { soundEnabled = it },
                            onHaptics = { hapticsEnabled = it },
                            onThreshold = { lowThreshold = it }
                        )

                        5 -> ReviewStep(
                            profile = buildProfile(),
                            useDefaultTimetable = useDefaultTimetable,
                            themeModeName = themeModeName,
                            accentName = accentName,
                            animationModeName = animationModeName,
                            lowThreshold = lowThreshold,
                            onJumpToStep = { step = it }
                        )

                        6 -> DoneStep(
                            profile = buildProfile(),
                            useDefaultTimetable = useDefaultTimetable,
                            replayKey = celebrationRun,
                            onReplay = { celebrationRun++ }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            PrimaryPillButton(
                text = when {
                    step == 0 && !canAdvance -> "Accept Terms & Privacy to Continue"
                    step < totalSteps - 2 -> "Continue"
                    step == totalSteps - 2 -> "Finish Setup"
                    else -> "Enter Dashboard"
                },
                enabled = canAdvance,
                icon = if (step < totalSteps - 1) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.CheckCircle,
                onClick = {
                    if (step < totalSteps - 1) {
                        step++
                    } else {
                        onComplete(buildProfile(), buildPreferences(), useDefaultTimetable, false)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_next_button")
            )
        }
    }

    if (activeLegalModal != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeLegalModal = null },
            sheetState = sheetState,
            containerColor = ext.glassSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val isTerms = activeLegalModal == LegalModalType.TERMS
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (isTerms) Icons.Rounded.Gavel else Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = if (isTerms) ext.accent else StatusPresent
                    )
                    Text(
                        text = if (isTerms) "Terms & Conditions" else "Privacy Policy",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.textPrimary
                    )
                }
                Text(
                    text = if (isTerms) {
                        "AttendX Nova is a local-first attendance tool for Class Representatives and faculty coordinators. You are responsible for ensuring roster entries are accurate, keeping your device locked, and exporting backups before clearing storage or ending a semester. The app is provided as-is; always verify official institutional submissions."
                    } else {
                        "All class rosters, faculty contacts, timetables, holidays, and attendance records stay on your Android device inside app-private storage. AttendX Nova has no mandatory sign-in, no embedded trackers, and no cloud backend configured in this build. Exported PDF/CSV/Markdown/JSON/TXT files are shared only when you trigger the Android Share Sheet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
                HorizontalDivider(color = ext.glassBorder)
                Text(
                    text = if (isTerms) {
                        "Deferred Features: Cloud sync, account sign-in, PIN/pattern/biometric lock, XLSX/PNG exports, and AI companions are not active in this release."
                    } else {
                        "Android Auto Backup: Scoped strictly to app preferences and records (attendx_nova_v2.xml); temporary export files stay in cache and are never uploaded automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
                PrimaryPillButton(
                    text = if (isTerms) "Accept & Close" else "Understood & Close",
                    onClick = {
                        if (isTerms) acceptedTerms = true else acceptedPrivacy = true
                        activeLegalModal = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    acceptedTerms: Boolean,
    acceptedPrivacy: Boolean,
    onToggleTerms: (Boolean) -> Unit,
    onTogglePrivacy: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onLoadSample: () -> Unit
) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, ext.accent.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.attendx_logo),
                contentDescription = stringResource(R.string.cd_attendx_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Welcome to AttendX Nova",
            style = MaterialTheme.typography.headlineLarge,
            color = ext.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Offline-first attendance, timetable, faculty directory, analytics, and report exports built for college class representatives.",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary,
            textAlign = TextAlign.Center
        )
    }

    GlassCard {
        Text("Local-First Consent", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleTerms(!acceptedTerms) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = acceptedTerms,
                onCheckedChange = onToggleTerms,
                colors = CheckboxDefaults.colors(checkedColor = ext.accentContainer),
                modifier = Modifier.testTag("accept_terms_checkbox")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("I accept the Terms & Conditions", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                TextButton(
                    onClick = onOpenTerms,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.testTag("read_terms_link")
                ) {
                    Text("Read Terms & Conditions", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onTogglePrivacy(!acceptedPrivacy) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = acceptedPrivacy,
                onCheckedChange = onTogglePrivacy,
                colors = CheckboxDefaults.colors(checkedColor = ext.accentContainer),
                modifier = Modifier.testTag("accept_privacy_checkbox")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("I have reviewed the Privacy Policy", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                TextButton(
                    onClick = onOpenPrivacy,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.testTag("read_privacy_link")
                ) {
                    Text("Read Privacy Policy", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                }
            }
        }
    }

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.accent)
            Column(modifier = Modifier.weight(1f)) {
                Text("Explore with Sample Class", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Text(
                    "Optional demo: loads 12 sample students, 6 faculty, timetable & 18 days of logs. Never loaded automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onLoadSample,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("load_sample_onboarding_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.accent)
        ) {
            Text("Load Sample Class")
        }
    }
}

@Composable
private fun AcademicStep(
    repName: String,
    institution: String,
    department: String,
    year: String,
    semester: String,
    section: String,
    tutorName: String,
    onRepName: (String) -> Unit,
    onInstitution: (String) -> Unit,
    onDepartment: (String) -> Unit,
    onYear: (String) -> Unit,
    onSemester: (String) -> Unit,
    onSection: (String) -> Unit,
    onTutorName: (String) -> Unit
) {
    val ext = LocalAttendXColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.School, contentDescription = null, tint = ext.accent)
        Text("Academic Details", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
    }
    Text("Shown on your dashboard header and exported PDF, CSV, Markdown, JSON, and TXT reports.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
    GlassCard(contentPadding = PaddingValues(16.dp)) {
        OutlinedTextField(value = repName, onValueChange = onRepName, label = { Text("Your Name (Class Rep)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = institution, onValueChange = onInstitution, label = { Text("College / Institution") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = department, onValueChange = onDepartment, label = { Text("Department (e.g. AI & DS, CSE)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = year, onValueChange = onYear, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = semester, onValueChange = onSemester, label = { Text("Semester") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = section, onValueChange = onSection, label = { Text("Section") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = tutorName, onValueChange = onTutorName, label = { Text("Class Tutor") }, singleLine = true, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SecurityHonestStep() {
    val ext = LocalAttendXColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusPresent)
        Text("Security & Storage", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
    }
    Text("AttendX Nova keeps your setup honest: only real, active protections are enabled in this local build.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)

    GlassCard(borderColor = StatusPresent.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Storage, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(20.dp))
                Text("Local-Only Storage", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            }
            StatusPill(text = "Active", color = StatusPresent, leadingDot = true)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Records stay in app-private storage (attendx_nova_v2.xml). You can export full JSON backups anytime from Settings and share them securely.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
    }

    GlassCard(borderColor = StatusLeave.copy(alpha = 0.38f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(20.dp))
                Text("App Lock (PIN / Pattern / Biometric)", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            }
            StatusPill(text = "Deferred", color = StatusLeave)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Not configured in this build. Use your Android device screen lock to protect access to student records.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
    }

    GlassCard(borderColor = StatusLeave.copy(alpha = 0.38f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(20.dp))
                Text("Cloud Sync & Account Sign-In", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            }
            StatusPill(text = "Deferred", color = StatusLeave)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "No backend server is connected. Your data never leaves this device unless you export or share it.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
    }
}

@Composable
private fun TimetableStep(
    useDefaultTimetable: Boolean,
    previewPeriods: List<com.attendx.nova.model.Period>,
    onSelectDefault: (Boolean) -> Unit
) {
    val ext = LocalAttendXColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ext.accent)
        Text("Timetable Setup", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
    }
    Text("Start with the standard 8-period college template (08:40–16:40, Mon–Sat) or configure periods later.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)

    GlassCard(
        borderColor = if (useDefaultTimetable) ext.accent else ext.glassBorder,
        onClick = { onSelectDefault(true) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Use 8-Period College Template", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            if (useDefaultTimetable) StatusPill(text = "Selected", color = ext.accent)
        }
        Spacer(Modifier.height(4.dp))
        Text("Mon–Sat • 08:40 to 16:40 • Includes Morning, Lunch & Afternoon breaks.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        Spacer(Modifier.height(10.dp))
        previewPeriods.forEach { p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = p.label,
                        style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (p.isBreak) StatusLeave else ext.accent,
                        modifier = Modifier.width(34.dp)
                    )
                    Text(
                        text = p.subject,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (p.isBreak) ext.textSecondary else ext.textPrimary
                    )
                }
                Text(
                    text = "${p.startTimeFormatted}–${p.endTimeFormatted}",
                    style = MonoNumericStyle.copy(fontSize = 11.sp),
                    color = ext.textSecondary
                )
            }
        }
    }

    GlassCard(
        borderColor = if (!useDefaultTimetable) ext.accent else ext.glassBorder,
        onClick = { onSelectDefault(false) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Skip — Set Up Later", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Text("Start with an empty schedule and add periods manually from the Schedule tab.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            }
            if (!useDefaultTimetable) StatusPill(text = "Selected", color = ext.accent)
        }
    }
}

@Composable
private fun PreferencesStep(
    themeModeName: String,
    accentName: String,
    animationModeName: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    lowThreshold: Int,
    onThemeMode: (String) -> Unit,
    onAccent: (String) -> Unit,
    onAnimationMode: (String) -> Unit,
    onSound: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onThreshold: (Int) -> Unit
) {
    val ext = LocalAttendXColors.current
    val previewAccent = AccentOption.entries.firstOrNull { it.name == accentName } ?: AccentOption.PURPLE
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Palette, contentDescription = null, tint = previewAccent.primary)
        Text("Preferences & Theme", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
    }

    GlassCard {
        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEach { mode ->
                val selected = themeModeName == mode.name
                val swatchBg = when (mode) {
                    ThemeMode.DARK -> Color(0xFF1A1128)
                    ThemeMode.LIGHT -> Color(0xFFF6F4FB)
                    ThemeMode.AMOLED -> Color.Black
                }
                val swatchFg = if (mode == ThemeMode.LIGHT) Color(0xFF1D152B) else Color.White
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(swatchBg)
                        .border(if (selected) 2.dp else 1.dp, if (selected) previewAccent.primary else ext.glassBorder, RoundedCornerShape(14.dp))
                        .clickable { onThemeMode(mode.name) }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(previewAccent.primary))
                    Spacer(Modifier.height(6.dp))
                    Text(mode.label, style = MaterialTheme.typography.labelSmall, color = swatchFg)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Accent Color", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            AccentOption.entries.forEach { opt ->
                val selected = accentName == opt.name
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onAccent(opt.name) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (selected) 34.dp else 28.dp)
                            .clip(CircleShape)
                            .background(opt.primary)
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = opt.label, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
            Text("Motion & Feedback", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AnimationMode.entries.forEach { mode ->
                val selected = animationModeName == mode.name
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) previewAccent.container else ext.subtleFill)
                        .border(1.dp, if (selected) previewAccent.primary else ext.glassBorder, RoundedCornerShape(12.dp))
                        .clickable { onAnimationMode(mode.name) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(mode.label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else ext.textPrimary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Sound feedback", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
            Switch(checked = soundEnabled, onCheckedChange = onSound)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Haptic feedback", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
            Switch(checked = hapticsEnabled, onCheckedChange = onHaptics)
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Low-Attendance Alert Threshold", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            Text("$lowThreshold%", style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = previewAccent.primary)
        }
        Slider(
            value = lowThreshold.toFloat(),
            onValueChange = { onThreshold(it.toInt()) },
            valueRange = 50f..95f
        )
    }

    GlassCard(borderColor = StatusOnDuty.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AI & Live2D Companions", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            StatusPill(text = "Deferred", color = StatusOnDuty)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Assistant and Live2D companion modules are intentionally deferred in this offline-first build.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
    }
}

@Composable
private fun ReviewStep(
    profile: ClassProfile,
    useDefaultTimetable: Boolean,
    themeModeName: String,
    accentName: String,
    animationModeName: String,
    lowThreshold: Int,
    onJumpToStep: (Int) -> Unit
) {
    val ext = LocalAttendXColors.current
    val accentLabel = AccentOption.entries.firstOrNull { it.name == accentName }?.label ?: accentName
    Text("Review Your Setup", style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
    Text("Verify your configuration before entering AttendX Nova. Tap Edit on any card to adjust.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)

    ReviewSectionCard(
        title = "Academic Profile",
        lines = listOf(
            "Representative: ${profile.repName}",
            "Institution: ${profile.institution.ifBlank { "Not specified" }}",
            "Class: ${profile.classLabel} • ${profile.year} • ${profile.semester}",
            "Tutor: ${profile.tutorName.ifBlank { "Not specified" }}"
        ),
        onEdit = { onJumpToStep(1) }
    )
    ReviewSectionCard(
        title = "Security & Storage",
        lines = listOf(
            "Local-only storage: Active",
            "App Lock (PIN / Pattern / Biometric): Deferred",
            "Cloud Sync: Deferred"
        ),
        onEdit = { onJumpToStep(2) }
    )
    ReviewSectionCard(
        title = "Timetable",
        lines = listOf(
            if (useDefaultTimetable) "Standard 8-period Mon–Sat template (08:40–16:40)" else "Skipped — configure manually in Schedule"
        ),
        onEdit = { onJumpToStep(3) }
    )
    ReviewSectionCard(
        title = "Preferences",
        lines = listOf(
            "Theme: $themeModeName • Accent: $accentLabel",
            "Motion: $animationModeName • Alert below $lowThreshold%"
        ),
        onEdit = { onJumpToStep(4) }
    )
}

@Composable
private fun ReviewSectionCard(
    title: String,
    lines: List<String>,
    onEdit: () -> Unit
) {
    val ext = LocalAttendXColors.current
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            TextButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Edit", style = MaterialTheme.typography.labelMedium, color = ext.accent)
            }
        }
        lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DoneStep(
    profile: ClassProfile,
    useDefaultTimetable: Boolean,
    replayKey: Int,
    onReplay: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val ringProgress = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val checkScale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.5f) }

    LaunchedEffect(replayKey, animMode) {
        if (animMode == AnimationMode.OFF) {
            ringProgress.snapTo(1f)
            checkScale.snapTo(1f)
        } else {
            ringProgress.snapTo(0f)
            checkScale.snapTo(0.5f)
            ringProgress.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            checkScale.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = StatusPresent.copy(alpha = 0.2f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = StatusPresent,
                    startAngle = -90f,
                    sweepAngle = 360f * ringProgress.value,
                    useCenter = false,
                    style = stroke
                )
            }
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Setup complete",
                tint = StatusPresent,
                modifier = Modifier
                    .size(54.dp)
                    .scale(checkScale.value)
            )
        }

        Text(
            text = "All Set, ${profile.repName.substringBefore(" ")}!",
            style = MaterialTheme.typography.displayMedium,
            color = ext.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Your local AttendX Nova workspace is ready for ${profile.classLabel}.",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary,
            textAlign = TextAlign.Center
        )

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Summary", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text("• Class: ${profile.classLabel} (${profile.semester})", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            Text("• Timetable: ${if (useDefaultTimetable) "8-period Mon–Sat template ready" else "Ready for custom periods"}", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            Text("• Storage: Local-first with JSON backups in Settings", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }

        TextButton(onClick = onReplay, modifier = Modifier.testTag("replay_done_animation_button")) {
            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Replay Animation", color = ext.textSecondary)
        }
    }
}
