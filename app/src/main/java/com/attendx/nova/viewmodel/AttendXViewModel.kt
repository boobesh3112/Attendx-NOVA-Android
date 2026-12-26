package com.attendx.nova.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.attendx.nova.data.AttendXDefaults
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.AuthProfilePrefillHelper
import com.attendx.nova.data.AuthService
import com.attendx.nova.data.BackupReminderFrequency
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.EntryFlowRouter
import com.attendx.nova.data.FacultyLinkSync
import com.attendx.nova.data.FirebaseConfigChecker
import com.attendx.nova.data.FirebaseGoogleAuthService
import com.attendx.nova.data.FirebaseNovaChatService
import com.attendx.nova.data.FirebasePhoneAndMfaService
import com.attendx.nova.data.LocalSecurityManager
import com.attendx.nova.data.MfaActionResult
import com.attendx.nova.data.NetworkMonitor
import com.attendx.nova.data.NetworkStatusState
import com.attendx.nova.data.NovaChatRepository
import com.attendx.nova.data.NovaChatUiState
import com.attendx.nova.data.OnboardingValidation
import com.attendx.nova.data.SmsCodeDispatchEvent
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.data.PersistedData
import com.attendx.nova.data.ReportExporter
import com.attendx.nova.data.StorageBreakdown
import com.attendx.nova.model.ActivityEntry
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.AuthTab
import com.attendx.nova.model.BackupHistoryEntry
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.LocalDataSummary
import com.attendx.nova.model.LoginHistoryEntry
import com.attendx.nova.model.MfaEnrollUiState
import com.attendx.nova.model.MfaFactorInfo
import com.attendx.nova.model.PasswordResetResult
import com.attendx.nova.model.PendingMfaChallengeState
import com.attendx.nova.model.Period
import com.attendx.nova.model.PhoneAuthUiState
import com.attendx.nova.model.PinRecoveryAuthResult
import com.attendx.nova.model.PinRecoveryMethod
import com.attendx.nova.model.PinRecoveryUiState
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.model.Student
import com.attendx.nova.data.PinRecoveryPolicy
import com.attendx.nova.ui.components.DismissedBannersState
import com.attendx.nova.ui.components.FeedbackActionType
import com.attendx.nova.ui.components.FeedbackMessage
import com.attendx.nova.ui.components.FeedbackPresentation
import com.attendx.nova.ui.components.FeedbackQueuePolicy
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.FeedbackSeverityMapper
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.ThemeMode
import com.attendx.nova.widget.WidgetDeepLink
import com.attendx.nova.widget.WidgetDeepLinkRoute
import com.attendx.nova.widget.WidgetPreferencesStore
import com.attendx.nova.widget.WidgetScheduler
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class AttendXUiState(
    val entryStage: AppEntryStage = AppEntryStage.INTRO,
    val authInitialTab: AuthTab = AuthTab.SIGN_IN,
    val authSession: AuthSession = AuthSession(),
    val authConfigStatus: AuthProviderConfigStatus = AuthProviderConfigStatus(false, false, emptyList()),
    val rememberedEmail: String = "",
    val migrationConfirmed: Boolean = false,
    val securityState: SecuritySetupState = SecuritySetupState(),
    val biometricStatus: BiometricHardwareStatus = BiometricHardwareStatus.UNKNOWN,
    val sessionUnlockedInMemory: Boolean = false,
    val currentTab: AppDestination = AppDestination.HOME,
    val secondaryRoute: SecondaryRoute = SecondaryRoute.NONE,
    val profile: ClassProfile = ClassProfile(),
    val preferences: AppPreferences = AppPreferences(),
    val students: List<Student> = emptyList(),
    val faculty: List<Faculty> = emptyList(),
    val periods: List<Period> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val sessions: List<AttendanceSession> = emptyList(),
    val activities: List<ActivityEntry> = emptyList(),
    val backupHistory: List<BackupHistoryEntry> = emptyList(),
    val loginHistory: List<LoginHistoryEntry> = emptyList(),
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedPeriodId: String = "daily",
    val draftEntries: Map<String, AttendanceStatus> = emptyMap(),
    val hasUnsavedDraft: Boolean = false,
    val snackbarMessage: String? = null,
    val lastDeletedHoliday: Holiday? = null,
    val lastDeletedStudent: Student? = null,
    val lastDeletedFaculty: Faculty? = null,
    val lastUnlinkedFacultyPeriodIds: List<String> = emptyList(),
    val lastSavedSessionKey: String? = null,
    val lastSavedSessionBackup: AttendanceSession? = null,
    val pendingRestoreData: PersistedData? = null,
    val isSampleLoaded: Boolean = false,
    val avatarVersion: Int = 0
) {
    val showSplash: Boolean get() = entryStage == AppEntryStage.INTRO
    val showOnboarding: Boolean get() = entryStage == AppEntryStage.ONBOARDING

    val localDataSummary: LocalDataSummary
        get() = LocalDataSummary(
            studentsCount = students.size,
            sessionsCount = sessions.size,
            periodsCount = periods.size,
            facultyCount = faculty.size,
            hasExistingData = students.isNotEmpty() || sessions.isNotEmpty() || faculty.isNotEmpty()
        )

    val resolvedOnboardingStep: Int
        get() = EntryFlowRouter.resolveOnboardingStartStep(
            savedStepIndex = preferences.onboardingStepIndex,
            onboardingCompleted = preferences.onboardingCompleted,
            termsAccepted = preferences.termsAccepted && preferences.privacyAccepted,
            security = securityState,
            biometricReadyOnDevice = biometricStatus == BiometricHardwareStatus.READY
        )

    val themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == preferences.themeModeName } ?: ThemeMode.DARK
    val accentOption: AccentOption
        get() = AccentOption.entries.firstOrNull { it.name == preferences.accentName } ?: AccentOption.PURPLE
    val animationMode: AnimationMode
        get() = AnimationMode.entries.firstOrNull { it.name == preferences.animationModeName } ?: AnimationMode.BALANCED

    val activeSession: AttendanceSession
        get() {
            val key = "${selectedDate}|$selectedPeriodId"
            return sessions.firstOrNull { it.sessionKey == key }
                ?: AttendanceSession(dateIso = selectedDate.toString(), periodId = selectedPeriodId)
        }

    val effectiveMarkEntries: Map<String, AttendanceStatus>
        get() = if (hasUnsavedDraft) draftEntries else activeSession.entries
}

class AttendXViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = AttendXRepository(application)
    private val securityManager = LocalSecurityManager(application)
    private val networkMonitor = NetworkMonitor(application)
    private val phoneMfaService = FirebasePhoneAndMfaService(
        appContext = application,
        isOnlineProvider = { networkMonitor.state.value.isOnline }
    )
    private val firebaseGoogleAuthService = FirebaseGoogleAuthService(
        appContext = application,
        isOnlineProvider = { networkMonitor.state.value.isOnline },
        onMfaChallenge = { resolver -> phoneMfaService.captureMfaResolver(resolver) }
    )
    private var authService: AuthService = firebaseGoogleAuthService
    private val novaChatRepo = NovaChatRepository(
        service = FirebaseNovaChatService(),
        isOnlineProvider = { networkMonitor.state.value.isOnline }
    )
    private val _state = MutableStateFlow(AttendXUiState())
    val state: StateFlow<AttendXUiState> = _state.asStateFlow()
    val networkStatus: StateFlow<NetworkStatusState> = networkMonitor.state
    val novaChatState: StateFlow<NovaChatUiState> = novaChatRepo.state

    private val _phoneAuthState = MutableStateFlow(PhoneAuthUiState())
    val phoneAuthState: StateFlow<PhoneAuthUiState> = _phoneAuthState.asStateFlow()

    private val _mfaChallengeState = MutableStateFlow<PendingMfaChallengeState?>(null)
    val mfaChallengeState: StateFlow<PendingMfaChallengeState?> = _mfaChallengeState.asStateFlow()

    private val _mfaEnrollState = MutableStateFlow(MfaEnrollUiState())
    val mfaEnrollState: StateFlow<MfaEnrollUiState> = _mfaEnrollState.asStateFlow()

    private val _pinRecoveryState = MutableStateFlow(PinRecoveryUiState())
    val pinRecoveryState: StateFlow<PinRecoveryUiState> = _pinRecoveryState.asStateFlow()

    private val _enrolledMfaFactors = MutableStateFlow<List<MfaFactorInfo>>(emptyList())
    val enrolledMfaFactors: StateFlow<List<MfaFactorInfo>> = _enrolledMfaFactors.asStateFlow()

    private val _firebaseUserSignedIn = MutableStateFlow(false)
    val firebaseUserSignedIn: StateFlow<Boolean> = _firebaseUserSignedIn.asStateFlow()

    private val feedbackQueue = FeedbackQueuePolicy(maxPending = 3)
    private val _currentFeedback = MutableStateFlow<FeedbackMessage?>(null)
    val currentFeedback: StateFlow<FeedbackMessage?> = _currentFeedback.asStateFlow()

    private val dismissedBanners = DismissedBannersState()
    private val _bannerRevision = MutableStateFlow(0)
    val bannerRevision: StateFlow<Int> = _bannerRevision.asStateFlow()

    private var phoneCountdownJob: Job? = null
    private var mfaChallengeCountdownJob: Job? = null
    private var mfaEnrollCountdownJob: Job? = null
    private var pinRecoveryCountdownJob: Job? = null

    @Volatile
    private var authChangedSinceInit = false

    private val widgetPrefs: WidgetPreferencesStore by lazy { WidgetPreferencesStore(getApplication<Application>()) }
    private var pendingWidgetDeepLink: WidgetDeepLink? = null

    init {
        val loaded = repo.loadAll()
        val session = repo.loadAuthSession()
        val remembered = repo.loadRememberedEmail().ifBlank { session.email }
        val migrationConfirmed = repo.isMigrationConfirmed()
        val security = securityManager.loadState()
        val authConfig = authService.configStatus()
        val today = LocalDate.now()
        val todaySession = loaded.sessions.firstOrNull { it.dateIso == today.toString() && it.periodId == "daily" }
        _state.value = AttendXUiState(
            entryStage = AppEntryStage.INTRO,
            authSession = session,
            authConfigStatus = authConfig,
            rememberedEmail = remembered,
            migrationConfirmed = migrationConfirmed,
            securityState = security,
            biometricStatus = BiometricHardwareStatus.UNKNOWN,
            sessionUnlockedInMemory = false,
            profile = loaded.profile,
            preferences = loaded.preferences,
            students = loaded.students,
            faculty = loaded.faculty,
            periods = loaded.periods,
            holidays = loaded.holidays,
            sessions = loaded.sessions,
            activities = loaded.activities,
            backupHistory = loaded.backupHistory,
            loginHistory = loaded.loginHistory,
            storageBreakdown = StorageBreakdown(),
            selectedDate = today,
            selectedPeriodId = "daily",
            draftEntries = todaySession?.entries ?: emptyMap(),
            hasUnsavedDraft = false
        )
        // Defer expensive Binder IPC, Firebase initialization, and filesystem scans off the main thread
        // so MainActivity's first SurfaceSyncGroup frame commits quickly.
        viewModelScope.launch(Dispatchers.IO) {
            val bioStatus = LocalSecurityManager.checkStrongBiometric(application)
            val storage = repo.measureStorage(application)
            val restoredGoogleSession = if (!authChangedSinceInit && authService === firebaseGoogleAuthService) {
                firebaseGoogleAuthService.currentFirebaseSession(rememberedDevice = true)
            } else {
                null
            }
            val signedInFirebase = phoneMfaService.isFirebaseUserSignedIn()
            val factors = if (signedInFirebase) phoneMfaService.getEnrolledSmsFactors() else emptyList()
            if (restoredGoogleSession != null && !authChangedSinceInit) {
                repo.saveAuthSession(restoredGoogleSession)
                val email = restoredGoogleSession.email.trim()
                if (email.isNotBlank()) repo.saveRememberedEmail(email)
            }
            _firebaseUserSignedIn.value = signedInFirebase
            _enrolledMfaFactors.value = factors
            _state.update { current ->
                val applyGoogle = restoredGoogleSession != null && !authChangedSinceInit
                current.copy(
                    biometricStatus = bioStatus,
                    storageBreakdown = storage,
                    authSession = if (applyGoogle) restoredGoogleSession!! else current.authSession,
                    rememberedEmail = if (applyGoogle && current.rememberedEmail.isBlank()) {
                        restoredGoogleSession!!.email
                    } else {
                        current.rememberedEmail
                    }
                )
            }
        }
        viewModelScope.launch {
            networkMonitor.state.collect { net ->
                novaChatRepo.updateConnectivity(net.isOnline)
            }
        }
        // Keep home-screen widgets locked on cold start whenever PIN protection is configured.
        widgetPrefs.setSessionUnlocked(_state.value.entryStage == AppEntryStage.DASHBOARD && !security.pinConfigured)
        WidgetScheduler.ensurePeriodicSync(application)
        WidgetScheduler.notifyDataChanged(application)
    }

    fun handleWidgetDeepLink(deepLink: WidgetDeepLink) {
        if (_state.value.entryStage == AppEntryStage.DASHBOARD) {
            applyWidgetDeepLink(deepLink)
        } else {
            // Never bypass PIN / biometric lock — defer navigation until DASHBOARD is active.
            pendingWidgetDeepLink = deepLink
        }
    }

    private fun flushPendingWidgetDeepLinkIfDashboard() {
        val pending = pendingWidgetDeepLink ?: return
        if (_state.value.entryStage == AppEntryStage.DASHBOARD) {
            applyWidgetDeepLink(pending)
        }
    }

    private fun applyWidgetDeepLink(link: WidgetDeepLink) {
        pendingWidgetDeepLink = null
        when (link.route) {
            WidgetDeepLinkRoute.HOME -> selectTab(AppDestination.HOME)
            WidgetDeepLinkRoute.MARK -> {
                if (link.dateIso.isNotBlank()) {
                    runCatching { LocalDate.parse(link.dateIso) }.getOrNull()?.let(::selectAttendanceDate)
                }
                if (link.periodId.isNotBlank()) {
                    selectAttendancePeriod(link.periodId)
                }
                selectTab(AppDestination.MARK)
            }
            WidgetDeepLinkRoute.SCHEDULE -> selectTab(AppDestination.SCHEDULE)
            WidgetDeepLinkRoute.REPORTS_WEEKLY,
            WidgetDeepLinkRoute.REPORTS_MONTHLY -> openSecondary(SecondaryRoute.REPORTS)
            WidgetDeepLinkRoute.WIDGET_SETTINGS -> openSecondary(SecondaryRoute.SETTINGS_WIDGETS)
        }
    }

    private fun notifyWidgetsChanged(sessionUnlockedOverride: Boolean? = null) {
        val unlocked = sessionUnlockedOverride ?: (_state.value.entryStage == AppEntryStage.DASHBOARD || _state.value.sessionUnlockedInMemory)
        widgetPrefs.setSessionUnlocked(unlocked)
        WidgetScheduler.notifyDataChanged(getApplication())
    }

    internal fun overrideAuthServiceForTesting(service: AuthService) {
        authChangedSinceInit = true
        authService = service
        _state.update { it.copy(authConfigStatus = service.configStatus()) }
    }

    fun startNetworkMonitor() {
        networkMonitor.start()
    }

    fun stopNetworkMonitor() {
        networkMonitor.stop()
    }

    fun refreshNetworkStatus() {
        networkMonitor.refresh()
        novaChatRepo.updateConnectivity(networkMonitor.state.value.isOnline)
    }

    override fun onCleared() {
        networkMonitor.stop()
        super.onCleared()
    }

    fun setNovaPrivacyAccepted(accepted: Boolean) {
        novaChatRepo.setPrivacyAccepted(accepted)
    }

    fun sendNovaMessage(text: String) {
        val companionId = _state.value.preferences.aiCompanionId
        viewModelScope.launch {
            novaChatRepo.sendUserMessage(text, companionId = companionId)
        }
    }

    fun retryNovaMessage(messageId: String) {
        val companionId = _state.value.preferences.aiCompanionId
        viewModelScope.launch {
            novaChatRepo.retryMessage(messageId, companionId = companionId)
        }
    }

    fun clearNovaConversation() {
        novaChatRepo.clearConversation()
    }

    // --- Entry Flow, Authentication & Local Security ---

    fun refreshBiometricStatus() {
        val bio = LocalSecurityManager.checkStrongBiometric(getApplication())
        _state.update { it.copy(biometricStatus = bio) }
    }

    fun onIntroFinished() {
        val s = _state.value
        val bio = LocalSecurityManager.checkStrongBiometric(getApplication())
        val next = EntryFlowRouter.stageAfterIntro(
            session = s.authSession,
            onboardingCompleted = s.preferences.onboardingCompleted,
            hasExistingLocalData = s.localDataSummary.hasExistingData,
            migrationConfirmed = s.migrationConfirmed,
            security = s.securityState,
            biometricReadyOnDevice = bio == BiometricHardwareStatus.READY,
            sessionUnlockedInMemory = s.sessionUnlockedInMemory,
            postSetupIntroPending = s.preferences.postSetupIntroPending && !s.preferences.postSetupIntroCompleted
        )
        _state.update { it.copy(entryStage = next, biometricStatus = bio) }
    }

    fun dismissSplash() = onIntroFinished()

    fun onWelcomeGetStarted() {
        _state.update { it.copy(entryStage = AppEntryStage.AUTH, authInitialTab = AuthTab.SIGN_IN) }
    }

    fun onAuthBack() {
        _state.update { it.copy(entryStage = AppEntryStage.WELCOME) }
    }

    fun returnToAuthFromOnboarding(tab: AuthTab = AuthTab.SIGN_IN) {
        _state.update { it.copy(entryStage = AppEntryStage.AUTH, authInitialTab = tab) }
    }

    suspend fun signInWithEmail(email: String, password: String, rememberDevice: Boolean): AuthResult {
        val result = authService.signInWithEmail(email, password, rememberDevice)
        if (result is AuthResult.Success) {
            if (rememberDevice) repo.saveRememberedEmail(email) else repo.saveRememberedEmail("")
            applyAuthenticatedSession(result.session, rememberedEmail = if (rememberDevice) email.trim() else "")
        }
        return result
    }

    suspend fun signUpWithEmail(fullName: String, email: String, password: String): AuthResult {
        val result = authService.signUpWithEmail(fullName, email, password)
        if (result is AuthResult.Success) {
            repo.saveRememberedEmail(email)
            applyAuthenticatedSession(result.session, rememberedEmail = email.trim())
        }
        return result
    }

    suspend fun authenticateWithGoogle(activityContext: Context, isSignUp: Boolean): AuthResult {
        val svc = authService
        val result = if (svc is FirebaseGoogleAuthService) {
            svc.signInWithGoogleInteractive(activityContext, isSignUp)
        } else {
            svc.signInWithGoogle(isSignUp)
        }
        when (result) {
            is AuthResult.Success -> {
                val email = result.session.email.trim()
                if (email.isNotBlank()) repo.saveRememberedEmail(email)
                applyAuthenticatedSession(result.session, rememberedEmail = email)
            }
            is AuthResult.MfaRequired -> {
                _mfaChallengeState.value = PendingMfaChallengeState(
                    factors = result.factors,
                    selectedFactorIndex = 0,
                    infoMessage = result.message
                )
            }
            else -> Unit
        }
        return result
    }

    suspend fun attemptSilentGoogleSignIn(activityContext: Context): AuthResult {
        if (_state.value.authSession.isAuthenticated) return AuthResult.Cancelled
        val svc = authService
        if (svc !is FirebaseGoogleAuthService) return AuthResult.Cancelled
        val result = svc.attemptAutoSignIn(activityContext)
        when (result) {
            is AuthResult.Success -> {
                val email = result.session.email.trim()
                if (email.isNotBlank()) repo.saveRememberedEmail(email)
                applyAuthenticatedSession(result.session, rememberedEmail = email)
            }
            is AuthResult.MfaRequired -> {
                _mfaChallengeState.value = PendingMfaChallengeState(
                    factors = result.factors,
                    selectedFactorIndex = 0,
                    infoMessage = result.message
                )
            }
            else -> Unit
        }
        return result
    }

    // --- Firebase Phone Authentication ---

    fun resetPhoneAuthState() {
        phoneCountdownJob?.cancel()
        _phoneAuthState.value = PhoneAuthUiState()
    }

    fun startPhoneVerification(activityContext: Context, e164Phone: String, isResend: Boolean = false) {
        _phoneAuthState.update {
            it.copy(
                phoneNumber = e164Phone.trim(),
                isBusy = true,
                errorMessage = null,
                infoMessage = if (isResend) "Resending SMS code…" else "Sending SMS verification code…"
            )
        }
        phoneMfaService.sendPhoneVerificationCode(
            context = activityContext,
            e164Phone = e164Phone,
            isResend = isResend,
            onEvent = { event ->
                when (event) {
                    is SmsCodeDispatchEvent.CodeSent -> {
                        _phoneAuthState.update {
                            it.copy(
                                verificationId = event.verificationId,
                                codeSent = true,
                                isBusy = false,
                                errorMessage = null,
                                infoMessage = "SMS code sent. Enter the 6-digit code below."
                            )
                        }
                        phoneCountdownJob?.cancel()
                        phoneCountdownJob = viewModelScope.launch {
                            for (sec in 60 downTo 0) {
                                _phoneAuthState.update { it.copy(resendSecondsLeft = sec) }
                                if (sec > 0) delay(1_000L)
                            }
                        }
                    }
                    is SmsCodeDispatchEvent.Failed -> {
                        _phoneAuthState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = event.message,
                                infoMessage = null
                            )
                        }
                    }
                    is SmsCodeDispatchEvent.AutoVerified -> Unit
                }
            },
            onAutoVerifiedCredential = { credential ->
                viewModelScope.launch {
                    val result = phoneMfaService.signInWithPhoneCredential(credential)
                    handlePhoneOrMfaAuthResult(result)
                }
            }
        )
    }

    suspend fun verifyPhoneSmsCode(smsCode: String): AuthResult {
        val current = _phoneAuthState.value
        _phoneAuthState.update { it.copy(isBusy = true, errorMessage = null) }
        val result = phoneMfaService.verifyPhoneSmsCode(current.verificationId, smsCode)
        handlePhoneOrMfaAuthResult(result)
        return result
    }

    private fun handlePhoneOrMfaAuthResult(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> {
                phoneCountdownJob?.cancel()
                _phoneAuthState.value = PhoneAuthUiState()
                _mfaChallengeState.value = null
                val email = result.session.email.trim()
                if (email.isNotBlank()) repo.saveRememberedEmail(email)
                applyAuthenticatedSession(result.session, rememberedEmail = _state.value.rememberedEmail)
            }
            is AuthResult.MfaRequired -> {
                phoneCountdownJob?.cancel()
                _phoneAuthState.value = PhoneAuthUiState()
                _mfaChallengeState.value = PendingMfaChallengeState(
                    factors = result.factors,
                    selectedFactorIndex = 0,
                    infoMessage = result.message
                )
            }
            is AuthResult.Offline -> {
                _phoneAuthState.update { it.copy(isBusy = false, errorMessage = result.message) }
                _mfaChallengeState.update { cur -> cur?.copy(isBusy = false, errorMessage = result.message) }
            }
            is AuthResult.NotConfigured -> {
                _phoneAuthState.update { it.copy(isBusy = false, errorMessage = result.message) }
                _mfaChallengeState.update { cur -> cur?.copy(isBusy = false, errorMessage = result.message) }
            }
            is AuthResult.AccountConflict -> {
                _phoneAuthState.update { it.copy(isBusy = false, errorMessage = result.message) }
                _mfaChallengeState.update { cur -> cur?.copy(isBusy = false, errorMessage = result.message) }
            }
            is AuthResult.Error -> {
                _phoneAuthState.update { it.copy(isBusy = false, errorMessage = result.message) }
                _mfaChallengeState.update { cur -> cur?.copy(isBusy = false, errorMessage = result.message) }
            }
            AuthResult.Cancelled -> {
                _phoneAuthState.update { it.copy(isBusy = false) }
                _mfaChallengeState.update { cur -> cur?.copy(isBusy = false) }
            }
        }
    }

    // --- SMS Multi-Factor Authentication (Sign-In Challenge & Enrollment) ---

    fun selectMfaChallengeFactor(index: Int) {
        _mfaChallengeState.update { cur ->
            cur?.copy(
                selectedFactorIndex = index.coerceIn(0, (cur.factors.size - 1).coerceAtLeast(0)),
                errorMessage = null
            )
        }
    }

    fun sendMfaChallengeCode(activityContext: Context, isResend: Boolean = false) {
        val current = _mfaChallengeState.value ?: return
        _mfaChallengeState.update {
            it?.copy(
                isBusy = true,
                errorMessage = null,
                infoMessage = if (isResend) "Resending 2FA SMS code…" else "Sending 2FA SMS code…"
            )
        }
        phoneMfaService.sendMfaChallengeCode(
            context = activityContext,
            factorIndex = current.selectedFactorIndex,
            isResend = isResend
        ) { event ->
            when (event) {
                is SmsCodeDispatchEvent.CodeSent -> {
                    _mfaChallengeState.update {
                        it?.copy(
                            verificationId = event.verificationId,
                            codeSent = true,
                            isBusy = false,
                            errorMessage = null,
                            infoMessage = "Enter the 6-digit SMS code to finish signing in."
                        )
                    }
                    mfaChallengeCountdownJob?.cancel()
                    mfaChallengeCountdownJob = viewModelScope.launch {
                        for (sec in 60 downTo 0) {
                            _mfaChallengeState.update { cur -> cur?.copy(resendSecondsLeft = sec) }
                            if (sec > 0) delay(1_000L)
                        }
                    }
                }
                is SmsCodeDispatchEvent.Failed -> {
                    _mfaChallengeState.update {
                        it?.copy(isBusy = false, errorMessage = event.message, infoMessage = null)
                    }
                }
                is SmsCodeDispatchEvent.AutoVerified -> Unit
            }
        }
    }

    suspend fun verifyMfaChallengeCode(smsCode: String): AuthResult {
        val current = _mfaChallengeState.value
            ?: return AuthResult.Error("Two-factor session expired. Please sign in again.")
        _mfaChallengeState.update { it?.copy(isBusy = true, errorMessage = null) }
        val result = phoneMfaService.resolveMfaChallenge(current.verificationId, smsCode)
        handlePhoneOrMfaAuthResult(result)
        return result
    }

    fun cancelMfaChallenge() {
        mfaChallengeCountdownJob?.cancel()
        phoneMfaService.clearPendingMfaChallenge()
        _mfaChallengeState.value = null
    }

    fun refreshMfaFactors() {
        viewModelScope.launch(Dispatchers.IO) {
            val signedIn = phoneMfaService.isFirebaseUserSignedIn()
            val factors = if (signedIn) phoneMfaService.getEnrolledSmsFactors() else emptyList()
            _firebaseUserSignedIn.value = signedIn
            _enrolledMfaFactors.value = factors
        }
    }

    fun resetMfaEnrollState() {
        mfaEnrollCountdownJob?.cancel()
        _mfaEnrollState.value = MfaEnrollUiState()
    }

    fun startMfaEnrollmentSms(activityContext: Context, e164Phone: String, isResend: Boolean = false) {
        _mfaEnrollState.update {
            it.copy(
                phoneNumber = e164Phone.trim(),
                isBusy = true,
                errorMessage = null,
                infoMessage = if (isResend) "Resending SMS code…" else "Sending verification code…"
            )
        }
        viewModelScope.launch {
            phoneMfaService.sendMfaEnrollmentCode(
                context = activityContext,
                e164Phone = e164Phone,
                isResend = isResend
            ) { event ->
                when (event) {
                    is SmsCodeDispatchEvent.CodeSent -> {
                        _mfaEnrollState.update {
                            it.copy(
                                verificationId = event.verificationId,
                                codeSent = true,
                                isBusy = false,
                                errorMessage = null,
                                infoMessage = "Enter the 6-digit SMS code to enable 2FA."
                            )
                        }
                        mfaEnrollCountdownJob?.cancel()
                        mfaEnrollCountdownJob = viewModelScope.launch {
                            for (sec in 60 downTo 0) {
                                _mfaEnrollState.update { cur -> cur.copy(resendSecondsLeft = sec) }
                                if (sec > 0) delay(1_000L)
                            }
                        }
                    }
                    is SmsCodeDispatchEvent.Failed -> {
                        _mfaEnrollState.update {
                            it.copy(isBusy = false, errorMessage = event.message, infoMessage = null)
                        }
                    }
                    is SmsCodeDispatchEvent.AutoVerified -> Unit
                }
            }
        }
    }

    fun completeMfaEnrollment(smsCode: String, displayName: String = "Primary Phone") {
        val current = _mfaEnrollState.value
        _mfaEnrollState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            when (val res = phoneMfaService.completeMfaEnrollment(current.verificationId, smsCode, displayName)) {
                is MfaActionResult.Success -> {
                    mfaEnrollCountdownJob?.cancel()
                    _enrolledMfaFactors.value = res.factors
                    _mfaEnrollState.value = MfaEnrollUiState()
                    val history = repo.appendLoginHistory(
                        LoginHistoryEntry(method = "SMS MFA", status = "Enrolled", detail = res.factors.lastOrNull()?.phoneNumberMasked.orEmpty())
                    )
                    _state.update { it.copy(loginHistory = history, snackbarMessage = res.message) }
                }
                is MfaActionResult.RecentLoginRequired -> {
                    _mfaEnrollState.update { it.copy(isBusy = false, errorMessage = res.message) }
                }
                is MfaActionResult.Error -> {
                    _mfaEnrollState.update { it.copy(isBusy = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun unenrollMfaFactor(factorUid: String) {
        viewModelScope.launch {
            when (val res = phoneMfaService.unenrollMfaFactor(factorUid)) {
                is MfaActionResult.Success -> {
                    _enrolledMfaFactors.value = res.factors
                    val history = repo.appendLoginHistory(
                        LoginHistoryEntry(method = "SMS MFA", status = "Removed")
                    )
                    _state.update { it.copy(loginHistory = history, snackbarMessage = res.message) }
                }
                is MfaActionResult.RecentLoginRequired -> {
                    _state.update { it.copy(snackbarMessage = res.message) }
                }
                is MfaActionResult.Error -> {
                    _state.update { it.copy(snackbarMessage = res.message) }
                }
            }
        }
    }

    suspend fun sendPasswordReset(email: String): PasswordResetResult {
        return authService.sendPasswordReset(email)
    }

    fun continueLocalOnly(displayName: String, email: String, rememberEmail: Boolean) {
        val cleanedName = displayName.trim().ifBlank { "Class Representative" }
        val cleanedEmail = email.trim()
        val session = AuthSession(
            isAuthenticated = true,
            mode = AuthMode.LOCAL_ONLY,
            userId = "local_${UUID.randomUUID().toString().take(8)}",
            displayName = cleanedName,
            email = cleanedEmail,
            rememberedDevice = rememberEmail,
            signedInAtMs = System.currentTimeMillis()
        )
        val savedEmail = if (rememberEmail) cleanedEmail else ""
        repo.saveRememberedEmail(savedEmail)
        applyAuthenticatedSession(session, rememberedEmail = savedEmail)
    }

    private fun applyAuthenticatedSession(session: AuthSession, rememberedEmail: String) {
        authChangedSinceInit = true
        repo.saveAuthSession(session)
        val s = _state.value
        val mergedProfile = AuthProfilePrefillHelper.mergeIntoProfile(s.profile, session)
        if (mergedProfile != s.profile) {
            repo.saveProfile(mergedProfile)
        }
        val history = repo.appendLoginHistory(
            LoginHistoryEntry(
                method = session.mode.label,
                status = "Signed In",
                detail = session.email.ifBlank { session.displayName }
            )
        )
        val bio = LocalSecurityManager.checkStrongBiometric(getApplication())
        val next = EntryFlowRouter.stageAfterAuth(
            onboardingCompleted = s.preferences.onboardingCompleted,
            hasExistingLocalData = s.localDataSummary.hasExistingData,
            migrationConfirmed = s.migrationConfirmed,
            security = s.securityState,
            biometricReadyOnDevice = bio == BiometricHardwareStatus.READY,
            sessionUnlockedInMemory = true,
            postSetupIntroPending = s.preferences.postSetupIntroPending && !s.preferences.postSetupIntroCompleted
        )
        _firebaseUserSignedIn.value = phoneMfaService.isFirebaseUserSignedIn()
        _enrolledMfaFactors.value = if (_firebaseUserSignedIn.value) {
            phoneMfaService.getEnrolledSmsFactors()
        } else {
            emptyList()
        }
        _state.update {
            it.copy(
                authSession = session,
                rememberedEmail = rememberedEmail,
                profile = mergedProfile,
                loginHistory = history,
                biometricStatus = bio,
                sessionUnlockedInMemory = true,
                entryStage = next
            )
        }
    }

    fun confirmLocalMigration() {
        repo.setMigrationConfirmed(true)
        val s = _state.value
        val bio = LocalSecurityManager.checkStrongBiometric(getApplication())
        val next = EntryFlowRouter.stageAfterAuth(
            onboardingCompleted = s.preferences.onboardingCompleted,
            hasExistingLocalData = s.localDataSummary.hasExistingData,
            migrationConfirmed = true,
            security = s.securityState,
            biometricReadyOnDevice = bio == BiometricHardwareStatus.READY,
            sessionUnlockedInMemory = s.sessionUnlockedInMemory,
            postSetupIntroPending = s.preferences.postSetupIntroPending && !s.preferences.postSetupIntroCompleted
        )
        _state.update { it.copy(migrationConfirmed = true, biometricStatus = bio, entryStage = next) }
        recordActivity("Confirmed local workspace", "${s.students.size} students • ${s.sessions.size} sessions preserved")
    }

    fun updateOnboardingStep(step: Int) {
        val clamped = step.coerceIn(0, 6)
        val updated = _state.value.preferences.copy(onboardingStepIndex = clamped)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun saveOnboardingConsent(termsAccepted: Boolean, privacyAccepted: Boolean) {
        val updated = _state.value.preferences.copy(
            termsAccepted = termsAccepted,
            privacyAccepted = privacyAccepted
        )
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun saveOnboardingDraftProfile(profile: ClassProfile) {
        repo.saveProfile(profile)
        _state.update { it.copy(profile = profile) }
    }

    fun saveOnboardingDraftPreferences(prefs: AppPreferences) {
        val current = _state.value.preferences
        val merged = prefs.copy(
            onboardingStepIndex = current.onboardingStepIndex,
            termsAccepted = current.termsAccepted,
            privacyAccepted = current.privacyAccepted,
            onboardingCompleted = current.onboardingCompleted
        )
        repo.savePreferences(merged)
        _state.update { it.copy(preferences = merged) }
    }

    fun setupPin(pin: String, confirm: String): String? =
        setupPin(pin, confirm, expectedLength = null)

    fun setupPin(pin: String, confirm: String, expectedLength: Int?): String? {
        val err = securityManager.setPin(pin, confirm, expectedLength = expectedLength)
        if (err == null) {
            val updated = securityManager.loadState()
            val lengthLabel = updated.pinLength?.let { "$it-digit " } ?: ""
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(
                    method = "App PIN",
                    status = "Updated",
                    detail = "${lengthLabel}salted PBKDF2 verifier saved"
                )
            )
            _state.update {
                it.copy(
                    securityState = updated,
                    loginHistory = history,
                    sessionUnlockedInMemory = true,
                    snackbarMessage = "App PIN saved securely"
                )
            }
        }
        return err
    }

    /** Verifies the user's current PIN before allowing length/value changes in Settings. */
    fun verifyCurrentPinForChange(currentPin: String): Boolean {
        val (ok, updated) = securityManager.verifyPin(currentPin)
        val detail = when {
            ok -> "Current PIN verified"
            updated.isLockedOut() -> "Lockout active (${updated.lockoutRemainingSeconds()}s)"
            else -> "Incorrect current PIN"
        }
        val history = repo.appendLoginHistory(
            LoginHistoryEntry(method = "App PIN", status = if (ok) "Verified" else "Failed", detail = detail)
        )
        _state.update { it.copy(securityState = updated, loginHistory = history) }
        return ok
    }

    /** Atomically replaces an existing PIN after re-verifying the current PIN. */
    fun changePinWithVerification(
        currentPin: String,
        newPin: String,
        confirm: String,
        expectedLength: Int
    ): String? {
        val err = securityManager.changePinWithVerification(
            currentPin = currentPin,
            newPin = newPin,
            confirm = confirm,
            expectedLength = expectedLength
        )
        val updated = securityManager.loadState()
        if (err == null) {
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(
                    method = "App PIN",
                    status = "Changed",
                    detail = "${updated.pinLength ?: expectedLength}-digit salted PBKDF2 verifier saved"
                )
            )
            _state.update {
                it.copy(
                    securityState = updated,
                    loginHistory = history,
                    snackbarMessage = "App PIN updated securely"
                )
            }
        } else {
            _state.update { it.copy(securityState = updated) }
        }
        return err
    }

    fun preparePinRecovery() {
        pinRecoveryCountdownJob?.cancel()
        val s = _state.value
        val availability = PinRecoveryPolicy.resolve(s.authSession, s.authConfigStatus)
        val refreshedSec = securityManager.loadState()
        _state.update { it.copy(securityState = refreshedSec) }
        val throttleMsg = if (refreshedSec.isRecoveryLockedOut()) {
            "Too many failed recovery attempts. Try again in ${refreshedSec.recoveryLockoutRemainingSeconds()}s."
        } else null
        _pinRecoveryState.value = PinRecoveryUiState(
            availability = availability,
            isIdentityVerified = false,
            errorMessage = throttleMsg
        )
    }

    fun cancelPinRecovery() {
        pinRecoveryCountdownJob?.cancel()
        phoneMfaService.clearTransientTokens()
        _pinRecoveryState.value = PinRecoveryUiState(
            availability = PinRecoveryPolicy.resolve(_state.value.authSession, _state.value.authConfigStatus)
        )
    }

    fun startGooglePinRecovery(context: Context) {
        val sec = securityManager.loadState()
        if (sec.isRecoveryLockedOut()) {
            _state.update { it.copy(securityState = sec) }
            _pinRecoveryState.update {
                it.copy(errorMessage = "Too many failed verification attempts. Try again in ${sec.recoveryLockoutRemainingSeconds()}s.")
            }
            return
        }
        val uid = _state.value.authSession.userId
        _pinRecoveryState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = firebaseGoogleAuthService.reauthenticateGoogleForRecovery(context, uid)
            handleRecoveryAuthResult(result, "Google")
        }
    }

    fun sendPhonePinRecoveryCode(context: Context, isResend: Boolean) {
        val sec = securityManager.loadState()
        if (sec.isRecoveryLockedOut()) {
            _state.update { it.copy(securityState = sec) }
            _pinRecoveryState.update {
                it.copy(errorMessage = "Too many failed verification attempts. Try again in ${sec.recoveryLockoutRemainingSeconds()}s.")
            }
            return
        }
        val uid = _state.value.authSession.userId
        _pinRecoveryState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
        phoneMfaService.sendRecoveryVerificationCode(
            context = context,
            expectedUid = uid,
            isResend = isResend,
            onEvent = { event ->
                when (event) {
                    is SmsCodeDispatchEvent.CodeSent -> {
                        _pinRecoveryState.update {
                            it.copy(
                                isBusy = false,
                                codeSent = true,
                                verificationId = event.verificationId,
                                infoMessage = "Verification code sent to your linked phone number.",
                                errorMessage = null,
                                resendSecondsLeft = 60
                            )
                        }
                        pinRecoveryCountdownJob?.cancel()
                        pinRecoveryCountdownJob = viewModelScope.launch {
                            for (secLeft in 59 downTo 0) {
                                delay(1000L)
                                _pinRecoveryState.update { it.copy(resendSecondsLeft = secLeft) }
                            }
                        }
                    }
                    is SmsCodeDispatchEvent.Failed -> {
                        _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = event.message) }
                    }
                    is SmsCodeDispatchEvent.AutoVerified -> Unit
                }
            }
        )
    }

    fun verifyPhonePinRecoveryCode(smsCode: String) {
        val sec = securityManager.loadState()
        if (sec.isRecoveryLockedOut()) {
            _state.update { it.copy(securityState = sec) }
            _pinRecoveryState.update {
                it.copy(errorMessage = "Too many failed verification attempts. Try again in ${sec.recoveryLockoutRemainingSeconds()}s.")
            }
            return
        }
        val uid = _state.value.authSession.userId
        val vid = _pinRecoveryState.value.verificationId
        _pinRecoveryState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            val result = phoneMfaService.verifyRecoverySmsCode(uid, vid, smsCode)
            handleRecoveryAuthResult(result, "SMS")
        }
    }

    private fun handleRecoveryAuthResult(result: PinRecoveryAuthResult, providerLabel: String) {
        when (result) {
            is PinRecoveryAuthResult.Verified -> {
                val updatedSec = securityManager.recordRecoveryAttemptResult(verified = true)
                val history = repo.appendLoginHistory(
                    LoginHistoryEntry(method = "PIN Recovery", status = "Verified", detail = "$providerLabel identity confirmed")
                )
                _state.update { it.copy(securityState = updatedSec, loginHistory = history) }
                _pinRecoveryState.update {
                    it.copy(
                        isBusy = false,
                        isIdentityVerified = true,
                        errorMessage = null,
                        infoMessage = "Identity verified. Choose your new 4-digit or 6-digit PIN."
                    )
                }
            }
            PinRecoveryAuthResult.Cancelled -> {
                _pinRecoveryState.update {
                    it.copy(isBusy = false, infoMessage = "Verification cancelled. Your existing PIN is unchanged.")
                }
            }
            is PinRecoveryAuthResult.Offline -> {
                _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = result.message) }
            }
            is PinRecoveryAuthResult.SessionExpired -> {
                val history = repo.appendLoginHistory(
                    LoginHistoryEntry(method = "PIN Recovery", status = "Expired", detail = "$providerLabel session expired")
                )
                _state.update { it.copy(loginHistory = history) }
                _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = result.message) }
            }
            is PinRecoveryAuthResult.Unavailable -> {
                _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = result.message) }
            }
            is PinRecoveryAuthResult.Throttled -> {
                val updatedSec = securityManager.recordRecoveryAttemptResult(verified = false)
                _state.update { it.copy(securityState = updatedSec) }
                _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = result.message) }
            }
            is PinRecoveryAuthResult.Failed -> {
                val updatedSec = securityManager.recordRecoveryAttemptResult(verified = false)
                val lockSuffix = if (updatedSec.isRecoveryLockedOut()) {
                    " Try again in ${updatedSec.recoveryLockoutRemainingSeconds()}s."
                } else ""
                val history = repo.appendLoginHistory(
                    LoginHistoryEntry(method = "PIN Recovery", status = "Failed", detail = "$providerLabel verification failed")
                )
                _state.update { it.copy(securityState = updatedSec, loginHistory = history) }
                _pinRecoveryState.update { it.copy(isBusy = false, errorMessage = result.message + lockSuffix) }
            }
        }
    }

    /** Completes local PIN reset strictly after verified in-memory identity reauthentication. */
    fun completeRecoveredPinReset(newPin: String, confirm: String, expectedLength: Int): String? {
        val recovery = _pinRecoveryState.value
        if (!recovery.isIdentityVerified) {
            return "Verify your identity before resetting your PIN."
        }
        val err = securityManager.resetPinAfterRecovery(
            newPin = newPin,
            confirm = confirm,
            expectedLength = expectedLength
        )
        val updated = securityManager.loadState()
        if (err == null) {
            val providerLabel = when (recovery.availability.method) {
                PinRecoveryMethod.GOOGLE_REAUTH -> "Google"
                PinRecoveryMethod.PHONE_SMS_REAUTH -> "SMS"
                PinRecoveryMethod.NONE -> "Verified Provider"
            }
            pinRecoveryCountdownJob?.cancel()
            phoneMfaService.clearTransientTokens()
            _pinRecoveryState.value = PinRecoveryUiState(
                availability = PinRecoveryPolicy.resolve(_state.value.authSession, _state.value.authConfigStatus)
            )
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(
                    method = "PIN Recovery",
                    status = "Reset",
                    detail = "${updated.pinLength ?: expectedLength}-digit PIN updated via $providerLabel"
                )
            )
            val next = nextStageAfterUnlock(_state.value.preferences)
            _state.update {
                it.copy(
                    securityState = updated,
                    loginHistory = history,
                    sessionUnlockedInMemory = true,
                    entryStage = next,
                    snackbarMessage = "App PIN reset securely. Your attendance data is unchanged."
                )
            }
        } else {
            _state.update { it.copy(securityState = updated) }
        }
        return err
    }

    fun setPattern(nodes: List<Int>): String? {
        val err = securityManager.setPattern(nodes)
        if (err == null) {
            val updated = securityManager.loadState()
            _state.update { it.copy(securityState = updated, snackbarMessage = "Lock pattern saved") }
        }
        return err
    }

    fun clearPattern() {
        val updated = securityManager.clearPattern()
        _state.update { it.copy(securityState = updated, snackbarMessage = "Lock pattern removed") }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        val currentBio = LocalSecurityManager.checkStrongBiometric(getApplication())
        if (enabled && currentBio != BiometricHardwareStatus.READY) {
            _state.update {
                it.copy(
                    biometricStatus = currentBio,
                    snackbarMessage = OnboardingValidation.BIOMETRICS_UNAVAILABLE_MESSAGE
                )
            }
            return
        }
        val updated = securityManager.setBiometricEnabled(enabled)
        val history = repo.appendLoginHistory(
            LoginHistoryEntry(
                method = "Biometrics",
                status = if (enabled) "Enabled" else "Disabled",
                detail = "BIOMETRIC_STRONG"
            )
        )
        _state.update {
            it.copy(
                biometricStatus = currentBio,
                securityState = updated,
                loginHistory = history,
                snackbarMessage = if (enabled) "Biometric unlock enabled" else "Biometric unlock disabled"
            )
        }
    }

    fun acknowledgeBiometricFallback(acknowledged: Boolean) {
        val updated = securityManager.acknowledgeBiometricFallback(acknowledged)
        _state.update { it.copy(securityState = updated) }
    }

    fun verifyUnlockPin(pin: String): Boolean {
        val (ok, updated) = securityManager.verifyPin(pin)
        if (ok) {
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(method = "PIN Unlock", status = "Unlocked")
            )
            val s = _state.value
            val next = nextStageAfterUnlock(s.preferences)
            _state.update {
                it.copy(
                    securityState = updated,
                    loginHistory = history,
                    sessionUnlockedInMemory = true,
                    entryStage = next
                )
            }
            notifyWidgetsChanged(sessionUnlockedOverride = true)
            flushPendingWidgetDeepLinkIfDashboard()
        } else {
            val detail = if (updated.isLockedOut()) "Lockout active (${updated.lockoutRemainingSeconds()}s)" else "Incorrect attempt"
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(method = "PIN Unlock", status = "Failed", detail = detail)
            )
            _state.update { it.copy(securityState = updated, loginHistory = history) }
        }
        return ok
    }

    fun verifyUnlockPattern(nodes: List<Int>): Boolean {
        val (ok, updated) = securityManager.verifyPattern(nodes)
        if (ok) {
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(method = "Pattern Unlock", status = "Unlocked")
            )
            val s = _state.value
            val next = nextStageAfterUnlock(s.preferences)
            _state.update {
                it.copy(
                    securityState = updated,
                    loginHistory = history,
                    sessionUnlockedInMemory = true,
                    entryStage = next
                )
            }
            notifyWidgetsChanged(sessionUnlockedOverride = true)
            flushPendingWidgetDeepLinkIfDashboard()
        } else {
            val history = repo.appendLoginHistory(
                LoginHistoryEntry(method = "Pattern Unlock", status = "Failed")
            )
            _state.update { it.copy(securityState = updated, loginHistory = history) }
        }
        return ok
    }

    fun markBiometricUnlocked() {
        val history = repo.appendLoginHistory(
            LoginHistoryEntry(method = "Biometric Unlock", status = "Unlocked")
        )
        val s = _state.value
        val next = nextStageAfterUnlock(s.preferences)
        _state.update {
            it.copy(
                loginHistory = history,
                sessionUnlockedInMemory = true,
                entryStage = next
            )
        }
        notifyWidgetsChanged(sessionUnlockedOverride = true)
        flushPendingWidgetDeepLinkIfDashboard()
    }

    private fun nextStageAfterUnlock(preferences: AppPreferences): AppEntryStage = when {
        !preferences.onboardingCompleted -> AppEntryStage.ONBOARDING
        preferences.postSetupIntroPending && !preferences.postSetupIntroCompleted -> AppEntryStage.POST_SETUP_INTRO
        else -> AppEntryStage.DASHBOARD
    }

    fun signOutKeepLocalData() {
        authChangedSinceInit = true
        val svc = authService
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            runCatching {
                if (svc is FirebaseGoogleAuthService) {
                    svc.signOutWithCredentialManager(appContext)
                } else {
                    svc.signOut()
                }
            }
        }
        phoneCountdownJob?.cancel()
        mfaChallengeCountdownJob?.cancel()
        mfaEnrollCountdownJob?.cancel()
        pinRecoveryCountdownJob?.cancel()
        phoneMfaService.clearTransientTokens()
        _phoneAuthState.value = PhoneAuthUiState()
        _mfaChallengeState.value = null
        _mfaEnrollState.value = MfaEnrollUiState()
        _pinRecoveryState.value = PinRecoveryUiState()
        _enrolledMfaFactors.value = emptyList()
        _firebaseUserSignedIn.value = false
        repo.clearAuthSession()
        val history = repo.appendLoginHistory(
            LoginHistoryEntry(method = "Sign Out", status = "Signed Out", detail = "Local data preserved")
        )
        _state.update {
            it.copy(
                authSession = AuthSession(),
                sessionUnlockedInMemory = false,
                entryStage = AppEntryStage.AUTH,
                authInitialTab = AuthTab.SIGN_IN,
                secondaryRoute = SecondaryRoute.NONE,
                currentTab = AppDestination.HOME,
                loginHistory = history,
                snackbarMessage = "Signed out. Local records remain saved on this device."
            )
        }
        pendingWidgetDeepLink = null
        notifyWidgetsChanged(sessionUnlockedOverride = false)
    }

    fun finalizeOnboarding(
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean
    ): Boolean = persistOnboardingCompletion(
        profile = profile,
        preferences = preferences,
        useDefaultTimetable = useDefaultTimetable,
        advanceToDashboard = false
    )

    fun completeOnboarding(
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean
    ) {
        persistOnboardingCompletion(
            profile = profile,
            preferences = preferences,
            useDefaultTimetable = useDefaultTimetable,
            advanceToDashboard = true
        )
    }

    private fun persistOnboardingCompletion(
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean,
        advanceToDashboard: Boolean
    ): Boolean {
        val s = _state.value
        val missing = OnboardingValidation.missingRequirementsForCompletion(
            profile = profile,
            termsAccepted = preferences.termsAccepted,
            privacyAccepted = preferences.privacyAccepted,
            security = s.securityState,
            biometricStatus = s.biometricStatus
        )
        if (missing.isNotEmpty()) {
            _state.update { it.copy(snackbarMessage = missing.first().message) }
            return false
        }
        repo.saveProfile(profile)
        val introAlreadyCompleted = s.preferences.postSetupIntroCompleted
        val introPending = !introAlreadyCompleted
        val newPrefs = preferences.copy(
            onboardingCompleted = true,
            onboardingStepIndex = 6,
            postSetupIntroPending = introPending,
            postSetupIntroCompleted = introAlreadyCompleted
        )
        repo.savePreferences(newPrefs)
        repo.setMigrationConfirmed(true)
        val newPeriods = if (useDefaultTimetable && s.periods.isEmpty()) {
            AttendXDefaults.defaultEightPeriodTimetable().also { repo.savePeriods(it) }
        } else {
            s.periods
        }
        val nextStage = when {
            !advanceToDashboard -> s.entryStage
            introPending -> AppEntryStage.POST_SETUP_INTRO
            else -> AppEntryStage.DASHBOARD
        }
        _state.update {
            it.copy(
                entryStage = nextStage,
                migrationConfirmed = true,
                sessionUnlockedInMemory = true,
                profile = profile,
                preferences = newPrefs,
                periods = newPeriods,
                snackbarMessage = if (nextStage == AppEntryStage.DASHBOARD) {
                    "Workspace ready for ${profile.classLabel}"
                } else {
                    it.snackbarMessage
                }
            )
        }
        if (nextStage == AppEntryStage.DASHBOARD) {
            recordActivity("Completed setup", "${profile.classLabel}${if (useDefaultTimetable && s.periods.isEmpty()) " • 8-period template" else ""}")
        }
        return true
    }

    /**
     * Completes the one-time post-setup intro experience and enters the Home dashboard.
     * Idempotent so repeated taps or process recreation never duplicate activity logs or re-run setup.
     */
    fun completePostSetupIntro() {
        val s = _state.value
        if (s.entryStage == AppEntryStage.DASHBOARD && s.preferences.postSetupIntroCompleted) {
            return
        }
        val updatedPrefs = s.preferences.copy(
            onboardingCompleted = true,
            onboardingStepIndex = 6,
            postSetupIntroPending = false,
            postSetupIntroCompleted = true
        )
        repo.savePreferences(updatedPrefs)
        _state.update {
            it.copy(
                entryStage = AppEntryStage.DASHBOARD,
                sessionUnlockedInMemory = true,
                preferences = updatedPrefs,
                snackbarMessage = "Workspace ready for ${s.profile.classLabel}"
            )
        }
        if (!s.preferences.postSetupIntroCompleted) {
            recordActivity("Completed setup", s.profile.classLabel)
        }
        notifyWidgetsChanged(sessionUnlockedOverride = true)
        flushPendingWidgetDeepLinkIfDashboard()
    }

    fun loadSampleClass() {
        val sample = AttendXDefaults.buildSampleClass()
        val newPrefs = _state.value.preferences.copy(onboardingCompleted = true)
        repo.saveProfile(sample.profile)
        repo.savePreferences(newPrefs)
        repo.saveStudents(sample.students)
        repo.saveFaculty(sample.faculty)
        repo.savePeriods(sample.periods)
        repo.saveSessions(sample.sessions)
        val today = LocalDate.now()
        val todayEntries = sample.sessions.firstOrNull { it.dateIso == today.toString() }?.entries ?: emptyMap()
        _state.update {
            it.copy(
                entryStage = AppEntryStage.DASHBOARD,
                profile = sample.profile,
                preferences = newPrefs,
                students = sample.students,
                faculty = sample.faculty,
                periods = sample.periods,
                sessions = sample.sessions,
                selectedDate = today,
                selectedPeriodId = "daily",
                draftEntries = todayEntries,
                hasUnsavedDraft = false,
                isSampleLoaded = true,
                snackbarMessage = "Sample class loaded (12 students, 18 days)"
            )
        }
        recordActivity("Loaded sample class", "12 students • 6 faculty • 18 days")
        notifyWidgetsChanged()
    }

    fun selectTab(tab: AppDestination) {
        _state.update { it.copy(currentTab = tab, secondaryRoute = SecondaryRoute.NONE) }
    }

    fun openSecondary(route: SecondaryRoute) {
        if (route == SecondaryRoute.SETTINGS_STORAGE) {
            refreshStorage()
        }
        _state.update { it.copy(secondaryRoute = route) }
    }

    fun closeSecondary() {
        _state.update { it.copy(secondaryRoute = SecondaryRoute.NONE) }
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun emitFeedback(
        text: String,
        severity: FeedbackSeverity = FeedbackSeverityMapper.fromMessageText(text),
        presentation: FeedbackPresentation = FeedbackPresentation.TOAST,
        actionLabel: String? = null,
        actionType: FeedbackActionType = FeedbackActionType.NONE,
        dedupeKey: String = ""
    ) {
        val msg = FeedbackMessage(
            text = text,
            severity = severity,
            presentation = presentation,
            actionLabel = actionLabel,
            actionType = actionType,
            dedupeKey = dedupeKey
        )
        val shown = feedbackQueue.enqueue(msg)
        _currentFeedback.value = shown
    }

    fun dismissCurrentFeedback() {
        _currentFeedback.value = feedbackQueue.dismissCurrent()
    }

    fun performFeedbackAction(actionType: FeedbackActionType) {
        dismissCurrentFeedback()
        when (actionType) {
            FeedbackActionType.UNDO_HOLIDAY -> undoDeleteHoliday()
            FeedbackActionType.UNDO_STUDENT -> undoDeleteStudent()
            FeedbackActionType.UNDO_FACULTY -> undoDeleteFaculty()
            FeedbackActionType.UNDO_ATTENDANCE -> undoLastAttendanceSave()
            FeedbackActionType.RETRY_NETWORK -> {
                refreshNetworkStatus()
                emitFeedback("Checking network connection…", FeedbackSeverity.INFO, dedupeKey = "net_check")
            }
            FeedbackActionType.OPEN_EXPORT -> openSecondary(SecondaryRoute.EXPORT)
            FeedbackActionType.NONE -> Unit
        }
    }

    fun isBannerVisible(bannerId: String, conditionActive: Boolean, conditionSignature: String): Boolean =
        dismissedBanners.isVisible(bannerId, conditionActive, conditionSignature)

    fun dismissBanner(bannerId: String, conditionSignature: String) {
        dismissedBanners.dismiss(bannerId, conditionSignature)
        _bannerRevision.update { it + 1 }
    }

    // --- Profile & Preferences ---
    fun updateProfile(profile: ClassProfile, avatarChanged: Boolean = false) {
        repo.saveProfile(profile)
        _state.update {
            it.copy(
                profile = profile,
                avatarVersion = if (avatarChanged) it.avatarVersion + 1 else it.avatarVersion
            )
        }
        emitFeedback("Profile updated", FeedbackSeverity.SUCCESS, dedupeKey = "profile_updated")
        recordActivity("Updated class profile", profile.classLabel)
        notifyWidgetsChanged()
    }

    fun setThemeMode(mode: ThemeMode) {
        val updated = _state.value.preferences.copy(themeModeName = mode.name)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
        notifyWidgetsChanged()
    }

    fun setAccentOption(accent: AccentOption) {
        val updated = _state.value.preferences.copy(accentName = accent.name)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
        notifyWidgetsChanged()
    }

    fun setAnimationMode(mode: AnimationMode) {
        val updated = _state.value.preferences.copy(animationModeName = mode.name)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun toggleSound(enabled: Boolean) {
        val updated = _state.value.preferences.copy(soundEnabled = enabled)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun toggleHaptics(enabled: Boolean) {
        val updated = _state.value.preferences.copy(hapticsEnabled = enabled)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun toggleVoiceAlerts(enabled: Boolean) {
        val updated = _state.value.preferences.copy(voiceAlertsEnabled = enabled)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun setLowThreshold(threshold: Int) {
        val updated = _state.value.preferences.copy(lowAttendanceThreshold = threshold.coerceIn(50, 95))
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
        notifyWidgetsChanged()
    }

    fun updatePreferences(transform: AppPreferences.() -> AppPreferences) {
        val updated = _state.value.preferences.transform()
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
        notifyWidgetsChanged()
    }

    fun setAiCompanion(style: CompanionStyle) {
        updatePreferences { copy(aiCompanionId = style.id) }
        emitFeedback(
            text = if (style.isEnabled) "${style.displayName} selected as companion"
            else "Floating assistant hidden",
            severity = FeedbackSeverity.INFO,
            dedupeKey = "ai_companion"
        )
    }

    fun setBackupReminder(frequency: BackupReminderFrequency) {
        updatePreferences { copy(backupReminderFrequency = frequency.id) }
        emitFeedback(
            text = "Backup reminder set to ${frequency.label}",
            severity = FeedbackSeverity.INFO,
            dedupeKey = "backup_reminder"
        )
    }

    fun refreshStorage() {
        val measured = repo.measureStorage(getApplication())
        _state.update { it.copy(storageBreakdown = measured) }
    }

    fun clearExportCache() {
        val freed = repo.clearExportCache(getApplication())
        val updated = repo.measureStorage(getApplication())
        val formatted = com.attendx.nova.data.StorageCalculator.formatByteSize(freed)
        _state.update { it.copy(storageBreakdown = updated) }
        emitFeedback(
            text = "Cleared export cache ($formatted freed)",
            severity = FeedbackSeverity.SUCCESS,
            dedupeKey = "cache_clear"
        )
    }

    // --- Attendance Marking ---
    fun selectAttendanceDate(date: LocalDate) {
        val current = _state.value
        val existing = current.sessions.firstOrNull { it.sessionKey == "$date|${current.selectedPeriodId}" }
        _state.update {
            it.copy(
                selectedDate = date,
                draftEntries = existing?.entries ?: emptyMap(),
                hasUnsavedDraft = false
            )
        }
    }

    fun selectAttendancePeriod(periodId: String) {
        val current = _state.value
        val existing = current.sessions.firstOrNull { it.sessionKey == "${current.selectedDate}|$periodId" }
        _state.update {
            it.copy(
                selectedPeriodId = periodId,
                draftEntries = existing?.entries ?: emptyMap(),
                hasUnsavedDraft = false
            )
        }
    }

    fun markStudent(studentId: String, status: AttendanceStatus) {
        val current = _state.value
        if (current.activeSession.isLocked) {
            emitFeedback(
                text = "Session is locked. Unlock to edit.",
                severity = FeedbackSeverity.WARNING,
                dedupeKey = "session_locked"
            )
            return
        }
        val base = (if (current.hasUnsavedDraft) current.draftEntries else current.activeSession.entries).toMutableMap()
        if (status == AttendanceStatus.UNMARKED) base.remove(studentId) else base[studentId] = status
        _state.update { it.copy(draftEntries = base, hasUnsavedDraft = true) }
    }

    fun markAll(status: AttendanceStatus) {
        val current = _state.value
        if (current.activeSession.isLocked) {
            emitFeedback("Session is locked. Unlock to edit.", FeedbackSeverity.WARNING, dedupeKey = "session_locked")
            return
        }
        val updated = current.students.associate { it.id to status }
        _state.update {
            it.copy(
                draftEntries = updated,
                hasUnsavedDraft = true
            )
        }
        emitFeedback(
            text = "Marked all ${current.students.size} as ${status.label}",
            severity = FeedbackSeverity.INFO,
            dedupeKey = "mark_all"
        )
    }

    fun saveAttendanceSession(lock: Boolean) {
        val current = _state.value
        val key = "${current.selectedDate}|${current.selectedPeriodId}"
        val previous = current.sessions.firstOrNull { it.sessionKey == key }
        val entries = (if (current.hasUnsavedDraft) current.draftEntries else current.activeSession.entries)
            .filterValues { it != AttendanceStatus.UNMARKED }
        val newSession = AttendanceSession(
            dateIso = current.selectedDate.toString(),
            periodId = current.selectedPeriodId,
            entries = entries,
            isLocked = lock,
            savedAt = System.currentTimeMillis()
        )
        val updatedSessions = current.sessions.filterNot { it.sessionKey == key } + newSession
        repo.saveSessions(updatedSessions)
        _state.update {
            it.copy(
                sessions = updatedSessions,
                draftEntries = entries,
                hasUnsavedDraft = false,
                lastSavedSessionKey = key,
                lastSavedSessionBackup = previous
            )
        }
        emitFeedback(
            text = if (lock) "Attendance saved & locked" else "Draft saved (${entries.size} marked)",
            severity = FeedbackSeverity.SUCCESS,
            presentation = FeedbackPresentation.SNACKBAR,
            actionLabel = "Undo",
            actionType = FeedbackActionType.UNDO_ATTENDANCE,
            dedupeKey = "att_save"
        )
        recordActivity(
            title = if (lock) "Locked attendance" else "Saved attendance",
            subtitle = "${current.selectedDate} • ${newSession.presentCount}P ${newSession.absentCount}A ${newSession.onDutyCount}OD"
        )
        notifyWidgetsChanged()
    }

    fun undoLastAttendanceSave() {
        val current = _state.value
        val key = current.lastSavedSessionKey ?: return
        val backup = current.lastSavedSessionBackup
        val restoredSessions = current.sessions.filterNot { it.sessionKey == key } +
            listOfNotNull(backup)
        repo.saveSessions(restoredSessions)
        _state.update {
            it.copy(
                sessions = restoredSessions,
                draftEntries = backup?.entries ?: emptyMap(),
                hasUnsavedDraft = false,
                lastSavedSessionKey = null,
                lastSavedSessionBackup = null
            )
        }
        emitFeedback("Reverted last attendance save", FeedbackSeverity.INFO, dedupeKey = "att_undo")
        notifyWidgetsChanged()
    }

    fun unlockAttendanceSession() {
        val current = _state.value
        val key = "${current.selectedDate}|${current.selectedPeriodId}"
        val existing = current.activeSession
        val unlocked = existing.copy(isLocked = false)
        val updatedSessions = current.sessions.filterNot { it.sessionKey == key } + unlocked
        repo.saveSessions(updatedSessions)
        _state.update {
            it.copy(
                sessions = updatedSessions,
                draftEntries = unlocked.entries,
                hasUnsavedDraft = false
            )
        }
        emitFeedback("Session unlocked for editing", FeedbackSeverity.INFO, dedupeKey = "att_unlock")
        notifyWidgetsChanged()
    }

    // --- Students CRUD ---
    fun upsertStudent(student: Student): String? {
        val trimmedName = student.name.trim()
        val trimmedRoll = student.rollNumber.trim()
        if (trimmedName.isBlank()) return "Student name is required."
        if (trimmedRoll.isBlank()) return "Roll number is required."
        val duplicate = _state.value.students.any {
            it.id != student.id && it.rollNumber.equals(trimmedRoll, ignoreCase = true)
        }
        if (duplicate) return "Roll number $trimmedRoll already exists."
        if (student.email.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(student.email.trim()).matches()) {
            return "Enter a valid email address."
        }

        val cleaned = student.copy(
            name = trimmedName,
            rollNumber = trimmedRoll.uppercase(),
            registerNumber = student.registerNumber.trim().uppercase(),
            phone = student.phone.trim(),
            email = student.email.trim()
        )
        val exists = _state.value.students.any { it.id == cleaned.id }
        val updated = if (exists) {
            _state.value.students.map { if (it.id == cleaned.id) cleaned else it }
        } else {
            _state.value.students + cleaned
        }.sortedBy { it.rollNumber }
        repo.saveStudents(updated)
        _state.update { it.copy(students = updated) }
        emitFeedback(
            text = if (exists) "Updated ${cleaned.name}" else "Added ${cleaned.name}",
            severity = FeedbackSeverity.SUCCESS,
            dedupeKey = "student_save"
        )
        recordActivity(if (exists) "Updated student" else "Added student", "${cleaned.name} (${cleaned.rollNumber})")
        return null
    }

    fun toggleStudentFavorite(studentId: String) {
        val updated = _state.value.students.map {
            if (it.id == studentId) it.copy(isFavorite = !it.isFavorite) else it
        }
        repo.saveStudents(updated)
        _state.update { it.copy(students = updated) }
    }

    fun deleteStudent(studentId: String) {
        val target = _state.value.students.firstOrNull { it.id == studentId } ?: return
        val updated = _state.value.students.filterNot { it.id == studentId }
        repo.saveStudents(updated)
        _state.update { it.copy(students = updated, lastDeletedStudent = target) }
        emitFeedback(
            text = "Removed ${target.name} from roster",
            severity = FeedbackSeverity.WARNING,
            presentation = FeedbackPresentation.SNACKBAR,
            actionLabel = "Undo",
            actionType = FeedbackActionType.UNDO_STUDENT,
            dedupeKey = "student_delete"
        )
        recordActivity("Removed student", target.rollNumber)
    }

    fun undoDeleteStudent() {
        val s = _state.value.lastDeletedStudent ?: return
        if (_state.value.students.any { it.id == s.id }) return
        val updated = (_state.value.students + s).sortedBy { it.rollNumber }
        repo.saveStudents(updated)
        _state.update { it.copy(students = updated, lastDeletedStudent = null) }
        emitFeedback("Restored ${s.name}", FeedbackSeverity.SUCCESS, dedupeKey = "student_restore")
    }

    // --- Faculty CRUD ---
    fun upsertFaculty(faculty: Faculty): String? {
        val name = faculty.name.trim()
        if (name.isBlank()) return "Faculty name is required."
        if (faculty.email.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(faculty.email.trim()).matches()) {
            return "Enter a valid email address."
        }
        val cleaned = faculty.copy(name = name, email = faculty.email.trim(), phone = faculty.phone.trim())
        val exists = _state.value.faculty.any { it.id == cleaned.id }
        val updated = if (exists) {
            _state.value.faculty.map { if (it.id == cleaned.id) cleaned else it }
        } else {
            _state.value.faculty + cleaned
        }.sortedBy { it.name }
        repo.saveFaculty(updated)
        val syncResult = if (exists) {
            FacultyLinkSync.syncOnFacultyUpdated(_state.value.periods, cleaned)
        } else null
        val updatedPeriods = if (syncResult != null && syncResult.affectedCount > 0) {
            repo.savePeriods(syncResult.periods)
            syncResult.periods
        } else {
            _state.value.periods
        }
        val msg = when {
            exists && (syncResult?.affectedCount ?: 0) > 0 ->
                "Updated ${cleaned.name} • Synced ${syncResult!!.affectedCount} period(s)"
            exists -> "Updated ${cleaned.name}"
            else -> "Added ${cleaned.name}"
        }
        _state.update { it.copy(faculty = updated, periods = updatedPeriods) }
        emitFeedback(msg, FeedbackSeverity.SUCCESS, dedupeKey = "faculty_save")
        return null
    }

    fun toggleFacultyFavorite(facultyId: String) {
        val updated = _state.value.faculty.map {
            if (it.id == facultyId) it.copy(isFavorite = !it.isFavorite) else it
        }
        repo.saveFaculty(updated)
        _state.update { it.copy(faculty = updated) }
    }

    fun deleteFaculty(facultyId: String) {
        val target = _state.value.faculty.firstOrNull { it.id == facultyId } ?: return
        val linkedIds = _state.value.periods.filter { it.facultyId == facultyId }.map { it.id }
        val updated = _state.value.faculty.filterNot { it.id == facultyId }
        repo.saveFaculty(updated)
        val unlinkResult = FacultyLinkSync.unlinkOnFacultyDeleted(_state.value.periods, facultyId)
        val updatedPeriods = if (unlinkResult.affectedCount > 0) {
            repo.savePeriods(unlinkResult.periods)
            unlinkResult.periods
        } else {
            _state.value.periods
        }
        val msg = if (unlinkResult.affectedCount > 0) {
            "Removed ${target.name} • Kept ${unlinkResult.affectedCount} period(s)"
        } else {
            "Removed ${target.name}"
        }
        _state.update {
            it.copy(
                faculty = updated,
                periods = updatedPeriods,
                lastDeletedFaculty = target,
                lastUnlinkedFacultyPeriodIds = linkedIds
            )
        }
        emitFeedback(
            text = msg,
            severity = FeedbackSeverity.WARNING,
            presentation = FeedbackPresentation.SNACKBAR,
            actionLabel = "Undo",
            actionType = FeedbackActionType.UNDO_FACULTY,
            dedupeKey = "faculty_delete"
        )
    }

    fun undoDeleteFaculty() {
        val target = _state.value.lastDeletedFaculty ?: return
        val relinkIds = _state.value.lastUnlinkedFacultyPeriodIds.toSet()
        val updatedFaculty = (_state.value.faculty + target).sortedBy { it.name }
        repo.saveFaculty(updatedFaculty)
        val updatedPeriods = if (relinkIds.isNotEmpty()) {
            val relinked = _state.value.periods.map { p ->
                if (p.id in relinkIds) p.copy(facultyId = target.id, facultyName = target.name) else p
            }
            repo.savePeriods(relinked)
            relinked
        } else {
            _state.value.periods
        }
        _state.update {
            it.copy(
                faculty = updatedFaculty,
                periods = updatedPeriods,
                lastDeletedFaculty = null,
                lastUnlinkedFacultyPeriodIds = emptyList()
            )
        }
        emitFeedback("Restored ${target.name}", FeedbackSeverity.SUCCESS, dedupeKey = "faculty_restore")
    }

    // --- Timetable Periods CRUD ---
    fun upsertPeriod(period: Period): String? {
        if (period.subject.isBlank()) return "Subject or break name is required."
        if (period.endMinutes <= period.startMinutes) return "End time must be after start time."
        val overlap = _state.value.periods.any { existing ->
            existing.id != period.id &&
                existing.dayOfWeek == period.dayOfWeek &&
                period.startMinutes < existing.endMinutes &&
                period.endMinutes > existing.startMinutes
        }
        if (overlap) return "Overlaps with another period on this day."

        val cleanedPeriod = period.copy(
            subject = period.subject.trim(),
            code = period.code.trim(),
            facultyName = if (period.isBreak) "" else period.facultyName.trim(),
            facultyId = if (period.isBreak) "" else period.facultyId.trim(),
            room = period.room.trim(),
            colorHex = PeriodPalette.normalizeHex(period.colorHex)
        )
        val exists = _state.value.periods.any { it.id == cleanedPeriod.id }
        val updated = (if (exists) {
            _state.value.periods.map { if (it.id == cleanedPeriod.id) cleanedPeriod else it }
        } else {
            _state.value.periods + cleanedPeriod
        }).sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
        repo.savePeriods(updated)
        _state.update { it.copy(periods = updated) }
        emitFeedback(
            text = if (exists) "Updated ${cleanedPeriod.subject}" else "Added ${cleanedPeriod.subject}",
            severity = FeedbackSeverity.SUCCESS,
            dedupeKey = "period_save"
        )
        notifyWidgetsChanged()
        return null
    }

    fun deletePeriod(periodId: String) {
        val updated = _state.value.periods.filterNot { it.id == periodId }
        repo.savePeriods(updated)
        _state.update { it.copy(periods = updated) }
        emitFeedback("Period removed", FeedbackSeverity.INFO, dedupeKey = "period_delete")
        notifyWidgetsChanged()
    }

    // --- Holidays CRUD ---
    fun upsertHoliday(holiday: Holiday): String? {
        if (holiday.name.isBlank()) return "Holiday name is required."
        if (AttendanceAnalytics.parseDate(holiday.dateIso) == null) return "Use YYYY-MM-DD date format."
        val exists = _state.value.holidays.any { it.id == holiday.id }
        val updated = (if (exists) {
            _state.value.holidays.map { if (it.id == holiday.id) holiday else it }
        } else {
            _state.value.holidays + holiday
        }).sortedBy { it.dateIso }
        repo.saveHolidays(updated)
        _state.update { it.copy(holidays = updated) }
        emitFeedback(
            text = if (exists) "Updated holiday" else "Added ${holiday.name}",
            severity = FeedbackSeverity.SUCCESS,
            dedupeKey = "holiday_save"
        )
        notifyWidgetsChanged()
        return null
    }

    fun deleteHoliday(holidayId: String) {
        val target = _state.value.holidays.firstOrNull { it.id == holidayId } ?: return
        val updated = _state.value.holidays.filterNot { it.id == holidayId }
        repo.saveHolidays(updated)
        _state.update {
            it.copy(
                holidays = updated,
                lastDeletedHoliday = target
            )
        }
        emitFeedback(
            text = "Deleted ${target.name}",
            severity = FeedbackSeverity.WARNING,
            presentation = FeedbackPresentation.SNACKBAR,
            actionLabel = "Undo",
            actionType = FeedbackActionType.UNDO_HOLIDAY,
            dedupeKey = "holiday_delete"
        )
        notifyWidgetsChanged()
    }

    fun undoDeleteHoliday() {
        val h = _state.value.lastDeletedHoliday ?: return
        val updated = (_state.value.holidays + h).sortedBy { it.dateIso }
        repo.saveHolidays(updated)
        _state.update { it.copy(holidays = updated, lastDeletedHoliday = null) }
        emitFeedback("Restored ${h.name}", FeedbackSeverity.SUCCESS, dedupeKey = "holiday_restore")
        notifyWidgetsChanged()
    }

    // --- Export, Backup & Restore ---
    fun copyReportToClipboard(format: ExportFormat, scope: ExportScope, note: String) {
        val s = _state.value
        val text = ReportExporter.buildTextContent(
            if (format == ExportFormat.PDF) ExportFormat.TXT else format,
            scope, s.profile, s.students, s.sessions, note
        )
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("AttendX Report", text))
        emitFeedback("${format.label} report copied to clipboard", FeedbackSeverity.INFO, dedupeKey = "report_copy")
    }

    fun shareExportReport(format: ExportFormat, scope: ExportScope, note: String) {
        val s = _state.value
        val ctx = getApplication<Application>()
        try {
            val file = ReportExporter.exportToFile(ctx, format, scope, s.profile, s.students, s.sessions, note)
            val shared = ReportExporter.shareFile(ctx, file, format.mimeType, "AttendX Nova Report (${scope.label})")
            if (!shared) {
                emitFeedback(
                    text = "No app available to open ${format.label} report",
                    severity = FeedbackSeverity.WARNING,
                    dedupeKey = "export_no_app"
                )
            } else {
                emitFeedback("${format.label} report ready to share", FeedbackSeverity.SUCCESS, dedupeKey = "export_ready")
                recordActivity("Exported ${format.label} report", scope.label)
            }
        } catch (e: Exception) {
            emitFeedback(
                text = "Export failed: ${e.message ?: "unknown error"}",
                severity = FeedbackSeverity.ERROR,
                dedupeKey = "export_fail"
            )
        }
    }

    fun exportBackupJson(): String {
        val s = _state.value
        return repo.buildBackupJson(
            PersistedData(
                profile = s.profile,
                preferences = s.preferences,
                students = s.students,
                faculty = s.faculty,
                periods = s.periods,
                holidays = s.holidays,
                sessions = s.sessions,
                activities = s.activities
            )
        )
    }

    fun shareBackupFile() {
        val ctx = getApplication<Application>()
        try {
            val json = exportBackupJson()
            val dir = java.io.File(ctx.cacheDir, "exports").apply { mkdirs() }
            val file = java.io.File(dir, "attendx_backup_${LocalDate.now()}.json")
            file.writeText(json, Charsets.UTF_8)
            val jsonBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
            val nowMs = System.currentTimeMillis()
            val updatedPrefs = _state.value.preferences.copy(lastBackupAtMs = nowMs)
            repo.savePreferences(updatedPrefs)
            _state.update { it.copy(preferences = updatedPrefs) }
            recordBackupEvent(
                action = "BACKUP",
                studentsCount = _state.value.students.size,
                sessionsCount = _state.value.sessions.size,
                sizeBytes = jsonBytes,
                timestampMs = nowMs
            )
            refreshStorage()
            val shared = ReportExporter.shareFile(ctx, file, "application/json", "AttendX Nova Backup")
            if (!shared) {
                emitFeedback(
                    text = "Backup saved locally (${file.name}), no share app found",
                    severity = FeedbackSeverity.WARNING,
                    dedupeKey = "backup_no_app"
                )
            } else {
                emitFeedback("Backup exported (${file.name})", FeedbackSeverity.SUCCESS, dedupeKey = "backup_ok")
            }
            recordActivity("Created backup", "${_state.value.students.size} students • ${_state.value.sessions.size} sessions")
        } catch (e: Exception) {
            emitFeedback("Backup failed: ${e.message ?: "unknown error"}", FeedbackSeverity.ERROR, dedupeKey = "backup_fail")
        }
    }

    fun previewRestoreJson(raw: String): String? {
        val parsed = repo.parseBackupJson(raw)
        return parsed.fold(
            onSuccess = { data ->
                _state.update { it.copy(pendingRestoreData = data) }
                null
            },
            onFailure = { err -> err.message ?: "Invalid backup JSON." }
        )
    }

    fun dismissRestorePreview() {
        _state.update { it.copy(pendingRestoreData = null) }
    }

    fun applyPendingRestore() {
        val data = _state.value.pendingRestoreData ?: return
        val committed = repo.saveAllForRestore(data)
        if (!committed) {
            _state.update { it.copy(pendingRestoreData = null) }
            emitFeedback(
                text = "Restore failed while writing local storage. Current data unchanged.",
                severity = FeedbackSeverity.ERROR,
                dedupeKey = "restore_fail"
            )
            return
        }
        val today = LocalDate.now()
        val todayEntries = data.sessions.firstOrNull { it.dateIso == today.toString() && it.periodId == "daily" }?.entries ?: emptyMap()
        _state.update {
            it.copy(
                profile = data.profile,
                students = data.students,
                faculty = data.faculty,
                periods = data.periods,
                holidays = data.holidays,
                sessions = data.sessions,
                pendingRestoreData = null,
                selectedDate = today,
                selectedPeriodId = "daily",
                draftEntries = todayEntries,
                hasUnsavedDraft = false
            )
        }
        emitFeedback(
            text = "Restored ${data.students.size} students & ${data.sessions.size} sessions",
            severity = FeedbackSeverity.SUCCESS,
            dedupeKey = "restore_ok"
        )
        recordBackupEvent(
            action = "RESTORE",
            studentsCount = data.students.size,
            sessionsCount = data.sessions.size,
            sizeBytes = repo.buildBackupJson(data).toByteArray(Charsets.UTF_8).size.toLong()
        )
        refreshStorage()
        recordActivity("Restored backup", "${data.students.size} students • ${data.sessions.size} sessions")
        notifyWidgetsChanged()
    }

    fun endSemesterResetSessions() {
        repo.clearAllSessionData()
        _state.update {
            it.copy(
                sessions = emptyList(),
                draftEntries = emptyMap(),
                hasUnsavedDraft = false,
                activities = listOf(ActivityEntry(title = "Started new semester", subtitle = "Attendance logs archived/cleared"))
            )
        }
        notifyWidgetsChanged()
        emitFeedback("Attendance sessions cleared for new semester", FeedbackSeverity.SUCCESS, dedupeKey = "end_semester")
        refreshStorage()
    }

    private fun recordBackupEvent(
        action: String,
        studentsCount: Int,
        sessionsCount: Int,
        sizeBytes: Long,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val entry = BackupHistoryEntry(
            id = UUID.randomUUID().toString(),
            action = action,
            format = "JSON",
            studentsCount = studentsCount,
            sessionsCount = sessionsCount,
            sizeBytes = sizeBytes,
            timestampMs = timestampMs
        )
        val updated = (listOf(entry) + _state.value.backupHistory).take(30)
        repo.saveBackupHistory(updated)
        _state.update { it.copy(backupHistory = updated) }
    }

    private fun recordActivity(title: String, subtitle: String) {
        val entry = ActivityEntry(id = UUID.randomUUID().toString(), title = title, subtitle = subtitle)
        val updated = (listOf(entry) + _state.value.activities).take(40)
        repo.saveActivities(updated)
        _state.update { it.copy(activities = updated) }
    }
}
