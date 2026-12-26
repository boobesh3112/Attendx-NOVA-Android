package com.attendx.nova

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.attendx.nova.data.BackNavigationResult
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.BiometricPromptOutcome
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.LifecycleShakeEffect
import com.attendx.nova.data.LocalSecurityManager
import com.attendx.nova.data.NavigationHelper
import com.attendx.nova.data.ShakeAction
import com.attendx.nova.data.configureAppCheck
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.AppLockScreen
import com.attendx.nova.ui.components.AttendXBackground
import com.attendx.nova.ui.components.AttendXBottomDock
import com.attendx.nova.ui.components.NovaChatFab
import com.attendx.nova.ui.components.NovaChatSheet
import com.attendx.nova.ui.screens.AttendanceCalendarScreen
import com.attendx.nova.ui.screens.AuthScreen
import com.attendx.nova.ui.screens.ClassRepWelcomeScreen
import com.attendx.nova.ui.screens.EditProfileSheet
import com.attendx.nova.ui.screens.ExportCenterScreen
import com.attendx.nova.ui.screens.FacultyScreen
import com.attendx.nova.ui.screens.HolidayCalendarScreen
import com.attendx.nova.ui.screens.HomeDashboardScreen
import com.attendx.nova.ui.screens.LocalMigrationScreen
import com.attendx.nova.ui.screens.MarkAttendanceScreen
import com.attendx.nova.ui.screens.MoreHubScreen
import com.attendx.nova.ui.screens.OnboardingWizardScreen
import com.attendx.nova.ui.screens.StepIntoAttendXIntroScreen
import com.attendx.nova.ui.screens.PrivacyPolicyScreen
import com.attendx.nova.ui.screens.ReportsAnalyticsScreen
import com.attendx.nova.ui.screens.SettingsAboutScreen
import com.attendx.nova.ui.screens.SettingsAccountScreen
import com.attendx.nova.ui.screens.SettingsAiCompanionScreen
import com.attendx.nova.ui.screens.SettingsAppearanceScreen
import com.attendx.nova.ui.screens.SettingsDataBackupScreen
import com.attendx.nova.ui.screens.SettingsNotificationsScreen
import com.attendx.nova.ui.screens.SettingsScreen
import com.attendx.nova.ui.screens.SettingsSecurityScreen
import com.attendx.nova.ui.screens.SettingsStorageScreen
import com.attendx.nova.ui.screens.StudentsScreen
import com.attendx.nova.ui.screens.TermsConditionsScreen
import com.attendx.nova.ui.screens.TimetableScreen
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.AttendXNovaTheme
import com.attendx.nova.ui.theme.ThemeMode
import com.attendx.nova.viewmodel.AttendXViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            AttendXRootApp()
        }
    }
}

@Composable
private fun AttendXRootApp(viewModel: AttendXViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val novaChatState by viewModel.novaChatState.collectAsStateWithLifecycle()
    val phoneAuthState by viewModel.phoneAuthState.collectAsStateWithLifecycle()
    val mfaChallengeState by viewModel.mfaChallengeState.collectAsStateWithLifecycle()
    val mfaEnrollState by viewModel.mfaEnrollState.collectAsStateWithLifecycle()
    val enrolledMfaFactors by viewModel.enrolledMfaFactors.collectAsStateWithLifecycle()
    val firebaseUserSignedIn by viewModel.firebaseUserSignedIn.collectAsStateWithLifecycle()
    var showNovaChat by remember { mutableStateOf(false) }
    var showMarkEditProfile by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(viewModel) {
        viewModel.startNetworkMonitor()
        onDispose { viewModel.stopNetworkMonitor() }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (state.lastDeletedHoliday != null && msg.startsWith("Deleted ")) "Undo" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoDeleteHoliday()
        }
        viewModel.clearSnackbar()
    }

    val activeCompanion = remember(state.preferences.aiCompanionId) {
        CompanionStyle.fromId(state.preferences.aiCompanionId)
    }
    val activeShakeAction = remember(state.preferences.shakeAction) {
        ShakeAction.fromId(state.preferences.shakeAction)
    }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val systemAnimScale = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
    }
    val effectiveMode = if (systemAnimScale <= 0f) AnimationMode.OFF else state.animationMode

    fun openBiometricSettings() {
        runCatching { context.startActivity(LocalSecurityManager.biometricEnrollmentIntent()) }
    }

    fun triggerBiometricEnrollVerify() {
        val act = activity ?: return
        LocalSecurityManager.launchBiometricPrompt(
            activity = act,
            title = "Enable Biometric Unlock",
            subtitle = "Confirm your biometric to unlock AttendX Nova"
        ) { outcome ->
            if (outcome is BiometricPromptOutcome.Succeeded) {
                viewModel.setBiometricEnabled(true)
            }
        }
    }

    fun triggerBiometricUnlock() {
        val act = activity ?: return
        LocalSecurityManager.launchBiometricPrompt(
            activity = act,
            title = "Unlock AttendX Nova",
            subtitle = "Authenticate to access attendance records"
        ) { outcome ->
            if (outcome is BiometricPromptOutcome.Succeeded) {
                viewModel.markBiometricUnlocked()
            }
        }
    }

    LifecycleShakeEffect(
        enabled = state.entryStage == AppEntryStage.DASHBOARD &&
            state.preferences.shakeGestureEnabled && activeShakeAction != ShakeAction.NONE,
        sensitivity = state.preferences.shakeSensitivity,
        baselineOffsetG = state.preferences.shakeBaselineOffset,
        onShakeTriggered = {
            when (activeShakeAction) {
                ShakeAction.OPEN_MARK -> viewModel.selectTab(AppDestination.MARK)
                ShakeAction.OPEN_SCHEDULE -> viewModel.selectTab(AppDestination.SCHEDULE)
                ShakeAction.REFRESH_STATUS -> viewModel.refreshNetworkStatus()
                ShakeAction.NONE -> Unit
            }
        }
    )

    AttendXNovaTheme(
        themeMode = state.themeMode,
        accentOption = state.accentOption,
        animationMode = effectiveMode,
        animatedIconsEnabled = state.preferences.animatedIconsEnabled,
        dynamicThemeEnabled = state.preferences.dynamicThemeEnabled
    ) {
        when (state.entryStage) {
            AppEntryStage.INTRO -> {
                StepIntoAttendXIntroScreen(onFinished = viewModel::onIntroFinished)
            }

            AppEntryStage.WELCOME -> {
                ClassRepWelcomeScreen(onGetStarted = viewModel::onWelcomeGetStarted)
            }

            AppEntryStage.AUTH -> {
                BackHandler(onBack = viewModel::onAuthBack)
                AuthScreen(
                    initialTab = state.authInitialTab,
                    rememberedEmail = state.rememberedEmail,
                    configStatus = state.authConfigStatus,
                    isOnline = networkStatus.isOnline,
                    onBack = viewModel::onAuthBack,
                    onSignInEmail = viewModel::signInWithEmail,
                    onSignUpEmail = viewModel::signUpWithEmail,
                    onGoogleAuth = viewModel::authenticateWithGoogle,
                    onAttemptSilentSignIn = viewModel::attemptSilentGoogleSignIn,
                    onSendPasswordReset = viewModel::sendPasswordReset,
                    phoneAuthState = phoneAuthState,
                    mfaChallengeState = mfaChallengeState,
                    onStartPhoneVerification = viewModel::startPhoneVerification,
                    onVerifyPhoneCode = viewModel::verifyPhoneSmsCode,
                    onResetPhoneAuth = viewModel::resetPhoneAuthState,
                    onSelectMfaFactor = viewModel::selectMfaChallengeFactor,
                    onSendMfaCode = viewModel::sendMfaChallengeCode,
                    onVerifyMfaCode = viewModel::verifyMfaChallengeCode,
                    onCancelMfaChallenge = viewModel::cancelMfaChallenge
                )
            }

            AppEntryStage.MIGRATION_CONFIRM -> {
                BackHandler(onBack = viewModel::signOutKeepLocalData)
                LocalMigrationScreen(
                    session = state.authSession,
                    summary = state.localDataSummary,
                    onKeepAndContinue = viewModel::confirmLocalMigration,
                    onSwitchAccount = viewModel::signOutKeepLocalData
                )
            }

            AppEntryStage.ONBOARDING -> {
                OnboardingWizardScreen(
                    initialStepIndex = state.resolvedOnboardingStep,
                    authSession = state.authSession,
                    initialProfile = state.profile,
                    initialPreferences = state.preferences,
                    securityState = state.securityState,
                    biometricStatus = state.biometricStatus,
                    existingPeriodsCount = state.periods.size,
                    onStepChanged = viewModel::updateOnboardingStep,
                    onConsentChanged = viewModel::saveOnboardingConsent,
                    onDraftProfileChanged = viewModel::saveOnboardingDraftProfile,
                    onDraftPreferencesChanged = viewModel::saveOnboardingDraftPreferences,
                    onSetupPin = viewModel::setupPin,
                    onSetPattern = viewModel::setPattern,
                    onClearPattern = viewModel::clearPattern,
                    onVerifyBiometric = ::triggerBiometricEnrollVerify,
                    onAcknowledgeBiometricFallback = viewModel::acknowledgeBiometricFallback,
                    onOpenBiometricSettings = ::openBiometricSettings,
                    onBackToLogin = { viewModel.returnToAuthFromOnboarding() },
                    onComplete = viewModel::completeOnboarding
                )
            }

            AppEntryStage.APP_LOCK -> {
                AppLockScreen(
                    displayName = state.profile.repName.ifBlank { state.authSession.displayName.ifBlank { "Class Rep" } },
                    securityState = state.securityState,
                    biometricAvailable = state.biometricStatus == BiometricHardwareStatus.READY,
                    onVerifyPin = viewModel::verifyUnlockPin,
                    onVerifyPattern = viewModel::verifyUnlockPattern,
                    onTriggerBiometric = ::triggerBiometricUnlock,
                    onSignOutKeepData = viewModel::signOutKeepLocalData
                )
            }

            AppEntryStage.DASHBOARD -> {
                BackHandler(enabled = NavigationHelper.resolveBackNavigation(state.currentTab, state.secondaryRoute) != BackNavigationResult.EXIT_APP) {
                    when (NavigationHelper.resolveBackNavigation(state.currentTab, state.secondaryRoute)) {
                        BackNavigationResult.CLOSE_SECONDARY -> viewModel.closeSecondary()
                        BackNavigationResult.RETURN_TO_HOME -> viewModel.selectTab(AppDestination.HOME)
                        BackNavigationResult.EXIT_APP -> Unit
                    }
                }

                AttendXBackground {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.padding(bottom = 84.dp)
                            )
                        },
                        bottomBar = {
                            AttendXBottomDock(
                                selectedTab = state.currentTab,
                                secondaryRoute = state.secondaryRoute,
                                onSelect = viewModel::selectTab
                            )
                        }
                    ) { innerPadding ->
                        val screenPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = innerPadding.calculateBottomPadding() + 22.dp
                        )
                        val density = LocalDensity.current
                        val enterMs = when (effectiveMode) {
                            AnimationMode.HIGH -> 320
                            AnimationMode.BALANCED -> 220
                            AnimationMode.OFF -> 0
                        }
                        val exitMs = when (effectiveMode) {
                            AnimationMode.HIGH -> 200
                            AnimationMode.BALANCED -> 160
                            AnimationMode.OFF -> 0
                        }
                        val enterOffsetPx = with(density) { 14.dp.roundToPx() }
                        val exitOffsetPx = with(density) { 10.dp.roundToPx() }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxSize()
                            ) {
                                val routeKey = if (state.secondaryRoute != SecondaryRoute.NONE) {
                                    "sec:${state.secondaryRoute.name}"
                                } else {
                                    "tab:${state.currentTab.name}"
                                }
                                AnimatedContent(
                                    targetState = routeKey,
                                    transitionSpec = {
                                        when (effectiveMode) {
                                            AnimationMode.HIGH -> (
                                                fadeIn(tween(enterMs)) +
                                                    slideInVertically(tween(enterMs)) { enterOffsetPx }
                                                ) togetherWith (
                                                fadeOut(tween(exitMs)) +
                                                    slideOutVertically(tween(exitMs)) { -exitOffsetPx }
                                                )
                                            AnimationMode.BALANCED -> fadeIn(tween(enterMs)) togetherWith fadeOut(tween(exitMs))
                                            AnimationMode.OFF -> fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                        }
                                    },
                                    label = "attendx_route"
                                ) { key ->
                                    when {
                                        key == "sec:STUDENTS" -> StudentsScreen(
                                            state = state,
                                            onBack = viewModel::closeSecondary,
                                            onUpsertStudent = viewModel::upsertStudent,
                                            onToggleFavorite = viewModel::toggleStudentFavorite,
                                            onDeleteStudent = viewModel::deleteStudent,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:FACULTY" -> FacultyScreen(
                                            state = state,
                                            onBack = viewModel::closeSecondary,
                                            onUpsertFaculty = viewModel::upsertFaculty,
                                            onToggleFavorite = viewModel::toggleFacultyFavorite,
                                            onDeleteFaculty = viewModel::deleteFaculty,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:CALENDAR" -> AttendanceCalendarScreen(
                                            state = state,
                                            onBack = viewModel::closeSecondary,
                                            onJumpToMarkDate = { date ->
                                                viewModel.selectAttendanceDate(date)
                                                viewModel.selectTab(AppDestination.MARK)
                                            },
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:HOLIDAYS" -> HolidayCalendarScreen(
                                            state = state,
                                            onBack = viewModel::closeSecondary,
                                            onUpsertHoliday = viewModel::upsertHoliday,
                                            onDeleteHoliday = viewModel::deleteHoliday,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:EXPORT" -> ExportCenterScreen(
                                            state = state,
                                            onBack = viewModel::closeSecondary,
                                            onCopy = viewModel::copyReportToClipboard,
                                            onShare = viewModel::shareExportReport,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:PRIVACY_POLICY" -> PrivacyPolicyScreen(
                                            onBack = viewModel::closeSecondary,
                                            onOpenTerms = { viewModel.openSecondary(SecondaryRoute.TERMS_CONDITIONS) },
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:TERMS_CONDITIONS" -> TermsConditionsScreen(
                                            onBack = viewModel::closeSecondary,
                                            onOpenPrivacy = { viewModel.openSecondary(SecondaryRoute.PRIVACY_POLICY) },
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:HOME" -> HomeDashboardScreen(
                                            state = state,
                                            networkStatus = networkStatus,
                                            onRecheckNetwork = viewModel::refreshNetworkStatus,
                                            onNavigateTab = viewModel::selectTab,
                                            onOpenSecondary = viewModel::openSecondary,
                                            onUpdateProfile = viewModel::updateProfile,
                                            onLoadSampleClass = viewModel::loadSampleClass,
                                            onMarkPeriod = { periodId ->
                                                viewModel.selectAttendancePeriod(periodId)
                                                viewModel.selectTab(AppDestination.MARK)
                                            },
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:MARK" -> MarkAttendanceScreen(
                                            state = state,
                                            onSelectDate = viewModel::selectAttendanceDate,
                                            onSelectPeriod = viewModel::selectAttendancePeriod,
                                            onMarkStudent = viewModel::markStudent,
                                            onMarkAll = viewModel::markAll,
                                            onSaveSession = viewModel::saveAttendanceSession,
                                            onUnlockSession = viewModel::unlockAttendanceSession,
                                            onOpenStudents = { viewModel.openSecondary(SecondaryRoute.STUDENTS) },
                                            onOpenExport = { viewModel.openSecondary(SecondaryRoute.EXPORT) },
                                            onOpenEditProfile = { showMarkEditProfile = true },
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:SCHEDULE" -> TimetableScreen(
                                            state = state,
                                            onUpsertPeriod = viewModel::upsertPeriod,
                                            onDeletePeriod = viewModel::deletePeriod,
                                            onOpenFaculty = { viewModel.openSecondary(SecondaryRoute.FACULTY) },
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:REPORTS" -> ReportsAnalyticsScreen(
                                            state = state,
                                            onOpenSecondary = viewModel::openSecondary,
                                            onBack = viewModel::closeSecondary,
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:MORE" -> MoreHubScreen(
                                            state = state,
                                            onOpenSecondary = viewModel::openSecondary,
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:SETTINGS" -> SettingsScreen(
                                            state = state,
                                            onUpdateProfile = viewModel::updateProfile,
                                            onOpenSecondary = viewModel::openSecondary,
                                            onGoHome = { viewModel.selectTab(AppDestination.HOME) },
                                            onSignOutKeepData = viewModel::signOutKeepLocalData,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_ACCOUNT" -> SettingsAccountScreen(
                                            profile = state.profile,
                                            avatarVersion = state.avatarVersion,
                                            onBack = viewModel::closeSecondary,
                                            onUpdateProfile = viewModel::updateProfile,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_SECURITY" -> SettingsSecurityScreen(
                                            securityState = state.securityState,
                                            biometricStatus = state.biometricStatus,
                                            loginHistory = state.loginHistory,
                                            autoLogoutTimeout = state.preferences.autoLogoutTimeout,
                                            onSetupPin = viewModel::setupPin,
                                            onSetPattern = viewModel::setPattern,
                                            onClearPattern = viewModel::clearPattern,
                                            onToggleBiometric = { enable ->
                                                if (enable) triggerBiometricEnrollVerify() else viewModel.setBiometricEnabled(false)
                                            },
                                            onOpenBiometricSettings = ::openBiometricSettings,
                                            firebaseUserSignedIn = firebaseUserSignedIn,
                                            enrolledMfaFactors = enrolledMfaFactors,
                                            mfaEnrollState = mfaEnrollState,
                                            onRefreshMfaFactors = viewModel::refreshMfaFactors,
                                            onStartMfaEnrollSms = viewModel::startMfaEnrollmentSms,
                                            onCompleteMfaEnroll = viewModel::completeMfaEnrollment,
                                            onResetMfaEnroll = viewModel::resetMfaEnrollState,
                                            onUnenrollMfaFactor = viewModel::unenrollMfaFactor,
                                            onBack = viewModel::closeSecondary,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_APPEARANCE" -> SettingsAppearanceScreen(
                                            themeMode = state.themeMode,
                                            accentOption = state.accentOption,
                                            animationMode = state.animationMode,
                                            preferences = state.preferences,
                                            onBack = viewModel::closeSecondary,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetAccent = viewModel::setAccentOption,
                                            onSetAnimationMode = viewModel::setAnimationMode,
                                            onUpdatePreferences = viewModel::updatePreferences,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_NOTIFICATIONS" -> SettingsNotificationsScreen(
                                            preferences = state.preferences,
                                            onBack = viewModel::closeSecondary,
                                            onUpdatePreferences = viewModel::updatePreferences,
                                            onOpenVoiceSuite = { viewModel.openSecondary(SecondaryRoute.SETTINGS_APPEARANCE) },
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_AI_COMPANION" -> SettingsAiCompanionScreen(
                                            selectedCompanionId = state.preferences.aiCompanionId,
                                            backendConfigured = novaChatState.backendConfigured,
                                            onBack = viewModel::closeSecondary,
                                            onSelectCompanion = viewModel::setAiCompanion,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_DATA_BACKUP" -> {
                                            val estBytes = remember(state.students.size, state.sessions.size, state.periods.size, state.faculty.size) {
                                                viewModel.exportBackupJson().toByteArray(Charsets.UTF_8).size.toLong()
                                            }
                                            SettingsDataBackupScreen(
                                                state = state,
                                                estimatedBackupBytes = estBytes,
                                                onBack = viewModel::closeSecondary,
                                                onOpenTimetable = { viewModel.selectTab(AppDestination.SCHEDULE) },
                                                onShareBackup = viewModel::shareBackupFile,
                                                onPreviewRestore = viewModel::previewRestoreJson,
                                                onApplyRestore = viewModel::applyPendingRestore,
                                                onDismissRestore = viewModel::dismissRestorePreview,
                                                onSetBackupReminder = viewModel::setBackupReminder,
                                                onEndSemesterReset = viewModel::endSemesterResetSessions,
                                                contentPadding = screenPadding
                                            )
                                        }

                                        key == "sec:SETTINGS_STORAGE" -> SettingsStorageScreen(
                                            breakdown = state.storageBreakdown,
                                            onBack = viewModel::closeSecondary,
                                            onRefresh = viewModel::refreshStorage,
                                            onClearExportCache = viewModel::clearExportCache,
                                            contentPadding = screenPadding
                                        )

                                        key == "sec:SETTINGS_ABOUT" -> SettingsAboutScreen(
                                            onBack = viewModel::closeSecondary,
                                            onOpenSecondary = viewModel::openSecondary,
                                            contentPadding = screenPadding
                                        )
                                    }
                                }

                                // Dock-safe floating Nova Chat button (hidden while sheet is open, on Mark, or when companion == None)
                                if (activeCompanion.isEnabled && !showNovaChat && state.secondaryRoute == SecondaryRoute.NONE && state.currentTab != AppDestination.MARK) {
                                    NovaChatFab(
                                        isOffline = novaChatState.isOffline,
                                        backendConfigured = novaChatState.backendConfigured,
                                        companion = activeCompanion,
                                        onClick = { showNovaChat = true },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(
                                                end = 16.dp,
                                                bottom = innerPadding.calculateBottomPadding() + 14.dp
                                            )
                                    )
                                }
                            }
                        }

                        if (showNovaChat) {
                            NovaChatSheet(
                                state = novaChatState,
                                companion = activeCompanion,
                                onAcceptPrivacy = viewModel::setNovaPrivacyAccepted,
                                onSendMessage = viewModel::sendNovaMessage,
                                onRetryMessage = viewModel::retryNovaMessage,
                                onClearConversation = viewModel::clearNovaConversation,
                                onMinimize = { showNovaChat = false },
                                onDismiss = { showNovaChat = false }
                            )
                        }

                        if (showMarkEditProfile) {
                            EditProfileSheet(
                                profile = state.profile,
                                avatarVersion = state.avatarVersion,
                                onDismiss = { showMarkEditProfile = false },
                                onSave = { updated, avatarChanged ->
                                    viewModel.updateProfile(updated, avatarChanged)
                                    showMarkEditProfile = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
