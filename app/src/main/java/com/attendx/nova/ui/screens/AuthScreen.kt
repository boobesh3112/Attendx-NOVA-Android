package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.attendx.nova.ui.components.AttendXInlineError
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.fieldValidationSemantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.PasswordPolicyValidator
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.data.SignUpPasswordFeedbackPolicy
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthTab
import com.attendx.nova.model.PasswordResetResult
import com.attendx.nova.model.PendingMfaChallengeState
import com.attendx.nova.model.PhoneAuthUiState
import com.attendx.nova.ui.components.AuthAssistantMascot
import com.attendx.nova.ui.components.MascotMood
import com.attendx.nova.ui.components.MotionPolicy
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.rememberSystemAnimatorScale
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import android.content.Context
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Separate Sign In and Sign Up screen matching Reference Images 4 & 5, adapted cleanly to
 * portrait Android phones and side-by-side on wide screens.
 * Never fakes cloud/Google sign-in success or saves plaintext passwords.
 */
@Composable
fun AuthScreen(
    initialTab: AuthTab,
    rememberedEmail: String,
    configStatus: AuthProviderConfigStatus,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSignInEmail: suspend (email: String, password: String, remember: Boolean) -> AuthResult,
    onSignUpEmail: suspend (fullName: String, email: String, password: String) -> AuthResult,
    onGoogleAuth: suspend (context: Context, isSignUp: Boolean) -> AuthResult,
    onAttemptSilentSignIn: (suspend (context: Context) -> AuthResult)? = null,
    onSendPasswordReset: suspend (email: String) -> PasswordResetResult,
    phoneAuthState: PhoneAuthUiState = PhoneAuthUiState(),
    mfaChallengeState: PendingMfaChallengeState? = null,
    onStartPhoneVerification: (context: Context, phoneE164: String, isResend: Boolean) -> Unit = { _, _, _ -> },
    onVerifyPhoneCode: suspend (smsCode: String) -> AuthResult = { AuthResult.Cancelled },
    onResetPhoneAuth: () -> Unit = {},
    onSelectMfaFactor: (Int) -> Unit = {},
    onSendMfaCode: (context: Context, isResend: Boolean) -> Unit = { _, _ -> },
    onVerifyMfaCode: suspend (smsCode: String) -> AuthResult = { AuthResult.Cancelled },
    onCancelMfaChallenge: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val keyboardController = LocalSoftwareKeyboardController.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var attemptedSilentSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(configStatus.googleSignInConfigured, isOnline) {
        if (!attemptedSilentSignIn && configStatus.googleSignInConfigured && isOnline && onAttemptSilentSignIn != null) {
            attemptedSilentSignIn = true
            val result = onAttemptSilentSignIn(context)
            if (result is AuthResult.Success) {
                // Navigation advances automatically via ViewModel session update.
            }
        }
    }

    // Sign In fields
    var signInEmail by remember(rememberedEmail) { mutableStateOf(rememberedEmail) }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }
    var rememberDevice by remember(rememberedEmail) { mutableStateOf(rememberedEmail.isNotBlank()) }
    var signInAttempted by remember { mutableStateOf(false) }

    // Sign Up fields
    var fullName by remember { mutableStateOf("") }
    var signUpEmail by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var signUpAttempted by remember { mutableStateOf(false) }

    // Feedback / focus state
    var isLoading by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<AuthBannerMessage?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var showPhoneDialog by remember { mutableStateOf(false) }
    var mascotMood by remember { mutableStateOf(MascotMood.IDLE) }

    val signInEmailFocus = remember { FocusRequester() }
    val signInPasswordFocus = remember { FocusRequester() }
    val signUpNameFocus = remember { FocusRequester() }
    val signUpEmailFocus = remember { FocusRequester() }
    val signUpPasswordFocus = remember { FocusRequester() }
    val signUpConfirmFocus = remember { FocusRequester() }
    @OptIn(ExperimentalFoundationApi::class)
    val signUpPasswordBringIntoView = remember { BringIntoViewRequester() }
    @OptIn(ExperimentalFoundationApi::class)
    val signUpConfirmBringIntoView = remember { BringIntoViewRequester() }
    var signUpPasswordFocused by remember { mutableStateOf(false) }
    var signUpConfirmFocused by remember { mutableStateOf(false) }

    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val revealEnter = when (animMode) {
        AnimationMode.OFF -> EnterTransition.None
        AnimationMode.BALANCED -> fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            expandVertically(tween(220, easing = FastOutSlowInEasing))
        AnimationMode.HIGH -> fadeIn(tween(240, easing = FastOutSlowInEasing)) +
            expandVertically(tween(280, easing = FastOutSlowInEasing))
    }
    val revealExit = when (animMode) {
        AnimationMode.OFF -> ExitTransition.None
        AnimationMode.BALANCED -> fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(180, easing = FastOutSlowInEasing))
        AnimationMode.HIGH -> fadeOut(tween(160, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(220, easing = FastOutSlowInEasing))
    }

    val passwordFeedback = remember(signUpPassword, confirmPassword, signUpAttempted) {
        SignUpPasswordFeedbackPolicy.evaluate(signUpPassword, confirmPassword, signUpAttempted)
    }
    val passwordPolicy = passwordFeedback.policy

    val signInEmailError = if (signInAttempted || signInEmail.isNotEmpty()) {
        ProfileValidation.validateEmail(signInEmail, required = true)
    } else null
    val signInPasswordError = if (signInAttempted && signInPassword.isBlank()) {
        "Password is required."
    } else null

    val fullNameError = if (signUpAttempted || fullName.isNotEmpty()) {
        ProfileValidation.validateFullName(fullName)
    } else null
    val signUpEmailError = if (signUpAttempted || signUpEmail.isNotEmpty()) {
        ProfileValidation.validateEmail(signUpEmail, required = true)
    } else null
    val signUpPasswordError = passwordFeedback.passwordError
    val confirmPasswordError = passwordFeedback.confirmError

    @OptIn(ExperimentalFoundationApi::class)
    LaunchedEffect(signUpPasswordFocused, passwordFeedback.showStrengthMeter) {
        if (signUpPasswordFocused) {
            delay(80)
            runCatching { signUpPasswordBringIntoView.bringIntoView() }
        }
    }
    @OptIn(ExperimentalFoundationApi::class)
    LaunchedEffect(signUpConfirmFocused, passwordFeedback.showRequirementsPanel, passwordFeedback.showMatchRow) {
        if (signUpConfirmFocused) {
            delay(80)
            runCatching { signUpConfirmBringIntoView.bringIntoView() }
        }
    }

    fun updateMoodForPassword(focused: Boolean, visible: Boolean) {
        mascotMood = when {
            focused && !visible -> MascotMood.HIDE_EYES
            focused && visible -> MascotMood.PEEK
            else -> MascotMood.IDLE
        }
    }

    fun handleAuthResult(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> {
                feedbackBanner = null
            }
            AuthResult.Cancelled -> {
                feedbackBanner = AuthBannerMessage(
                    text = "Sign-in was cancelled. You can try again anytime.",
                    color = StatusLeave
                )
            }
            is AuthResult.Offline -> {
                feedbackBanner = AuthBannerMessage(
                    text = result.message,
                    color = StatusLeave
                )
            }
            is AuthResult.NotConfigured -> {
                if (result.missingItems.isNotEmpty()) {
                    Log.w("AuthScreen", "Auth configuration missing: ${result.missingItems.joinToString("; ")}")
                }
                feedbackBanner = AuthBannerMessage(
                    text = result.message,
                    color = StatusLeave
                )
            }
            is AuthResult.AccountConflict -> {
                feedbackBanner = AuthBannerMessage(
                    text = result.message,
                    color = StatusAbsent
                )
            }
            is AuthResult.MfaRequired -> {
                showPhoneDialog = false
                feedbackBanner = AuthBannerMessage(
                    text = result.message,
                    color = StatusLeave
                )
            }
            is AuthResult.Error -> {
                feedbackBanner = AuthBannerMessage(
                    text = result.message,
                    color = StatusAbsent
                )
            }
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            keyboardController?.hide()
            scrollState.animateScrollTo(0)
        }
    }

    fun submitSignIn() {
        signInAttempted = true
        val emailErr = ProfileValidation.validateEmail(signInEmail, required = true)
        if (emailErr != null || signInPassword.isBlank()) {
            feedbackBanner = AuthBannerMessage(
                emailErr ?: "Password is required.",
                StatusAbsent
            )
            if (emailErr != null) runCatching { signInEmailFocus.requestFocus() }
            else runCatching { signInPasswordFocus.requestFocus() }
            return
        }
        keyboardController?.hide()
        scope.launch {
            isLoading = true
            try {
                val result = onSignInEmail(signInEmail.trim(), signInPassword, rememberDevice)
                handleAuthResult(result)
            } finally {
                isLoading = false
            }
        }
    }

    fun submitSignUp() {
        signUpAttempted = true
        val nameErr = ProfileValidation.validateFullName(fullName)
        val emailErr = ProfileValidation.validateEmail(signUpEmail, required = true)
        val submitFeedback = SignUpPasswordFeedbackPolicy.evaluate(
            password = signUpPassword,
            confirmation = confirmPassword,
            submitted = true
        )
        val errMsg = nameErr ?: emailErr ?: when {
            signUpPassword.isEmpty() ->
                "Password is required. Use 8–16 characters with an uppercase letter, number, and special symbol."
            !submitFeedback.policy.let { it.lengthValid && it.hasUppercase && it.hasNumber && it.hasSpecial } ->
                "Password must be 8–16 characters with an uppercase letter, number, and special symbol."
            !submitFeedback.policy.matchesConfirmation ->
                "Passwords do not match."
            else -> null
        }
        if (errMsg != null) {
            feedbackBanner = AuthBannerMessage(errMsg, StatusAbsent)
            when {
                nameErr != null -> runCatching { signUpNameFocus.requestFocus() }
                emailErr != null -> runCatching { signUpEmailFocus.requestFocus() }
                submitFeedback.passwordError != null -> runCatching { signUpPasswordFocus.requestFocus() }
                else -> runCatching { signUpConfirmFocus.requestFocus() }
            }
            return
        }
        keyboardController?.hide()
        scope.launch {
            isLoading = true
            try {
                val result = onSignUpEmail(fullName.trim(), signUpEmail.trim(), signUpPassword)
                handleAuthResult(result)
            } finally {
                isLoading = false
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color(0xFF1F1035),
        unfocusedContainerColor = Color(0xFF1C0D2F),
        focusedBorderColor = Color(0xFFA855F7),
        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color(0xFFD2BBFF),
        unfocusedLabelColor = Color(0xFFB5A3D1),
        focusedPlaceholderColor = Color(0xFF8C7AA8),
        unfocusedPlaceholderColor = Color(0xFF8C7AA8),
        errorBorderColor = StatusAbsent,
        errorLabelColor = StatusAbsent,
        errorSupportingTextColor = Color(0xFFFFA4A4),
        errorContainerColor = Color(0xFF2B1033)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF471290), Color(0xFF5D1AA6), Color(0xFF390E72))
                )
            )
            .testTag("auth_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back and connectivity/config chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White
                    )
                }
                StatusPill(
                    text = when {
                        !isOnline -> "Offline"
                        configStatus.googleSignInConfigured -> "Google Sign-In Ready"
                        configStatus.firebaseConfigured -> "Firebase Ready"
                        else -> "Auth Not Configured"
                    },
                    color = when {
                        !isOnline -> StatusLeave
                        configStatus.googleSignInConfigured || configStatus.firebaseConfigured -> StatusPresent
                        else -> StatusLeave
                    },
                    icon = if (!isOnline || (!configStatus.googleSignInConfigured && !configStatus.firebaseConfigured)) {
                        Icons.Rounded.CloudOff
                    } else {
                        Icons.Rounded.CheckCircle
                    }
                )
            }

            Spacer(Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                val wideLayout = maxWidth >= 600.dp

                val authCard: @Composable (Modifier) -> Unit = { cardModifier ->
                    Column(
                        modifier = cardModifier
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF230A3E).copy(alpha = 0.94f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (activeTab == AuthTab.SIGN_IN) "Welcome Back" else "Create Account",
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = if (activeTab == AuthTab.SIGN_IN) {
                                    "Login to your account"
                                } else {
                                    "Join ClassRep Attendance Manager"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD2BBFF).copy(alpha = 0.85f)
                            )
                        }

                        // Segmented Sign In / Sign Up buttons (matching Images 4 & 5)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AuthSegmentButton(
                                label = "Sign In",
                                selected = activeTab == AuthTab.SIGN_IN,
                                onClick = {
                                    activeTab = AuthTab.SIGN_IN
                                    feedbackBanner = null
                                    signUpAttempted = false
                                    keyboardController?.hide()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_sign_in")
                            )
                            AuthSegmentButton(
                                label = "Sign Up",
                                selected = activeTab == AuthTab.SIGN_UP,
                                onClick = {
                                    activeTab = AuthTab.SIGN_UP
                                    feedbackBanner = null
                                    signInAttempted = false
                                    keyboardController?.hide()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_sign_up")
                            )
                        }

                        AnimatedVisibility(visible = feedbackBanner != null) {
                            feedbackBanner?.let { banner ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(banner.color.copy(alpha = 0.14f))
                                        .border(1.dp, banner.color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (banner.color == StatusAbsent) Icons.Rounded.ErrorOutline else Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = banner.color,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = banner.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "auth_tab_content"
                        ) { tab ->
                            if (tab == AuthTab.SIGN_IN) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    // Primary working sign-in methods first so users can sign in in one tap
                                    GoogleAuthButton(
                                        text = "Sign in with Google",
                                        enabled = !isLoading,
                                        onClick = {
                                            keyboardController?.hide()
                                            scope.launch {
                                                isLoading = true
                                                try {
                                                    val result = onGoogleAuth(context, false)
                                                    handleAuthResult(result)
                                                } finally {
                                                    isLoading = false
                                                }
                                            }
                                        },
                                        testTag = "google_signin_button"
                                    )
                                    PhoneAuthButton(
                                        text = "Sign in with Phone (SMS)",
                                        enabled = !isLoading,
                                        onClick = {
                                            keyboardController?.hide()
                                            onResetPhoneAuth()
                                            showPhoneDialog = true
                                        },
                                        testTag = "phone_signin_button"
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
                                        Text(
                                            text = "or with email",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB5A3D1)
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
                                    }

                                    Text(
                                        text = "Email sign-in isn't active in this build. Use Google or Phone (SMS) above to sign in right away.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD2BBFF).copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Column {
                                        OutlinedTextField(
                                            value = signInEmail,
                                            onValueChange = { signInEmail = ProfileValidation.filterEmailInput(it) },
                                            label = { Text("Email Address") },
                                            placeholder = { Text("your@email.com") },
                                            singleLine = true,
                                            isError = signInEmailError != null,
                                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            trailingIcon = if (signInEmail.isNotEmpty() && signInEmailError == null) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Valid email",
                                                        tint = StatusPresent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else null,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Next
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { runCatching { signInPasswordFocus.requestFocus() } }
                                            ),
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signInEmailFocus)
                                                .fieldValidationSemantics(signInEmailError)
                                                .onFocusChanged { if (it.isFocused) mascotMood = MascotMood.LOOK_RIGHT else mascotMood = MascotMood.IDLE }
                                                .testTag("signin_email_input")
                                        )
                                        AttendXInlineError(errorText = signInEmailError, testTag = "signin_email_error")
                                    }
                                    Column {
                                        OutlinedTextField(
                                            value = signInPassword,
                                            onValueChange = { signInPassword = it },
                                            label = { Text("Password") },
                                            singleLine = true,
                                            isError = signInPasswordError != null,
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            visualTransformation = if (signInPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = { submitSignIn() }
                                            ),
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        signInPasswordVisible = !signInPasswordVisible
                                                        updateMoodForPassword(true, signInPasswordVisible)
                                                    },
                                                    modifier = Modifier.testTag("signin_password_toggle")
                                                ) {
                                                    Icon(
                                                        imageVector = if (signInPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = if (signInPasswordVisible) "Hide password" else "Show password",
                                                        tint = Color(0xFFD2BBFF)
                                                    )
                                                }
                                            },
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signInPasswordFocus)
                                                .fieldValidationSemantics(signInPasswordError)
                                                .onFocusChanged { updateMoodForPassword(it.isFocused, signInPasswordVisible) }
                                                .testTag("signin_password_input")
                                        )
                                        AttendXInlineError(errorText = signInPasswordError, testTag = "signin_password_error")
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { rememberDevice = !rememberDevice }
                                                .padding(end = 6.dp)
                                        ) {
                                            Checkbox(
                                                checked = rememberDevice,
                                                onCheckedChange = { rememberDevice = it },
                                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF8B5CF6))
                                            )
                                            Text(
                                                text = "Remember email",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White
                                            )
                                        }
                                        TextButton(
                                            onClick = { showForgotDialog = true },
                                            modifier = Modifier.testTag("forgot_password_button")
                                        ) {
                                            Text("Forgot Password?", color = Color(0xFFD2BBFF), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }

                                    Button(
                                        onClick = { submitSignIn() },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF8B2EE5)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("signin_submit_button")
                                    ) {
                                        if (isLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF8B2EE5)
                                            )
                                        } else {
                                            Text("Login", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    // Primary working sign-up methods first so users never hit a dead end
                                    GoogleAuthButton(
                                        text = "Sign up with Google",
                                        enabled = !isLoading,
                                        onClick = {
                                            keyboardController?.hide()
                                            scope.launch {
                                                isLoading = true
                                                try {
                                                    val result = onGoogleAuth(context, true)
                                                    handleAuthResult(result)
                                                } finally {
                                                    isLoading = false
                                                }
                                            }
                                        },
                                        testTag = "google_signup_button"
                                    )
                                    PhoneAuthButton(
                                        text = "Continue with Phone (SMS)",
                                        enabled = !isLoading,
                                        onClick = {
                                            keyboardController?.hide()
                                            onResetPhoneAuth()
                                            showPhoneDialog = true
                                        },
                                        testTag = "phone_signup_button"
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
                                        Text(
                                            text = "or with email",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB5A3D1)
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
                                    }

                                    Text(
                                        text = "Email sign-up isn't active in this build. Use Google or Phone (SMS) above to create your account right away.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD2BBFF).copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Column {
                                        OutlinedTextField(
                                            value = fullName,
                                            onValueChange = { fullName = it },
                                            label = { Text("Full Name") },
                                            placeholder = { Text("Enter your full name") },
                                            singleLine = true,
                                            isError = fullNameError != null,
                                            leadingIcon = { Icon(Icons.Rounded.PersonOutline, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            keyboardActions = KeyboardActions(
                                                onNext = { runCatching { signUpEmailFocus.requestFocus() } }
                                            ),
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signUpNameFocus)
                                                .fieldValidationSemantics(fullNameError)
                                                .onFocusChanged { if (it.isFocused) mascotMood = MascotMood.LOOK_RIGHT else mascotMood = MascotMood.IDLE }
                                                .testTag("signup_name_input")
                                        )
                                        AttendXInlineError(errorText = fullNameError, testTag = "signup_name_error")
                                    }
                                    Column {
                                        OutlinedTextField(
                                            value = signUpEmail,
                                            onValueChange = { signUpEmail = ProfileValidation.filterEmailInput(it) },
                                            label = { Text("Email Address") },
                                            placeholder = { Text("you@college.edu") },
                                            singleLine = true,
                                            isError = signUpEmailError != null,
                                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            trailingIcon = if (signUpEmail.isNotEmpty() && signUpEmailError == null) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Valid email",
                                                        tint = StatusPresent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else null,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Next
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { runCatching { signUpPasswordFocus.requestFocus() } }
                                            ),
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signUpEmailFocus)
                                                .fieldValidationSemantics(signUpEmailError)
                                                .onFocusChanged { if (it.isFocused) mascotMood = MascotMood.LOOK_RIGHT else mascotMood = MascotMood.IDLE }
                                                .testTag("signup_email_input")
                                        )
                                        AttendXInlineError(errorText = signUpEmailError, testTag = "signup_email_error")
                                    }
                                    @OptIn(ExperimentalFoundationApi::class)
                                    Column(
                                        modifier = Modifier.bringIntoViewRequester(signUpPasswordBringIntoView)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Password", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE9DDFF))
                                            Text(
                                                text = "${signUpPassword.length} / ${PasswordPolicyValidator.MAX_LENGTH}",
                                                style = MonoNumericStyle.copy(fontSize = 11.sp),
                                                color = if (signUpPassword.length > PasswordPolicyValidator.MAX_LENGTH) StatusAbsent else Color(0xFFB5A3D1)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = signUpPassword,
                                            onValueChange = { if (it.length <= 24) signUpPassword = it },
                                            placeholder = { Text("8–16 characters") },
                                            singleLine = true,
                                            isError = signUpPasswordError != null,
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Next
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { runCatching { signUpConfirmFocus.requestFocus() } }
                                            ),
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        signUpPasswordVisible = !signUpPasswordVisible
                                                        updateMoodForPassword(signUpPasswordFocused, signUpPasswordVisible)
                                                    },
                                                    modifier = Modifier.testTag("signup_password_toggle")
                                                ) {
                                                    Icon(
                                                        imageVector = if (signUpPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = if (signUpPasswordVisible) "Hide password" else "Show password",
                                                        tint = Color(0xFFD2BBFF)
                                                    )
                                                }
                                            },
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signUpPasswordFocus)
                                                .fieldValidationSemantics(signUpPasswordError)
                                                .onFocusChanged {
                                                    signUpPasswordFocused = it.isFocused
                                                    updateMoodForPassword(it.isFocused, signUpPasswordVisible)
                                                }
                                                .testTag("signup_password_input")
                                        )
                                        AttendXInlineError(errorText = signUpPasswordError, testTag = "signup_password_error")

                                        // Strength meter stays hidden when Password is empty; expands smoothly without phantom spacing
                                        AnimatedVisibility(
                                            visible = passwordFeedback.showStrengthMeter,
                                            enter = revealEnter,
                                            exit = revealExit,
                                            modifier = Modifier.testTag("password_strength_meter")
                                        ) {
                                            val targetStrengthColor = when (passwordPolicy.strengthScore) {
                                                4 -> StatusPresent
                                                3 -> Color(0xFF84CC16)
                                                2 -> StatusLeave
                                                1 -> StatusAbsent
                                                else -> Color.White.copy(alpha = 0.2f)
                                            }
                                            val strengthAnimMs = when (animMode) {
                                                AnimationMode.OFF -> 0
                                                AnimationMode.BALANCED -> 200
                                                AnimationMode.HIGH -> 280
                                            }
                                            val animatedFill by animateFloatAsState(
                                                targetValue = (passwordPolicy.strengthScore / 4f).coerceIn(0f, 1f),
                                                animationSpec = tween(durationMillis = strengthAnimMs, easing = FastOutSlowInEasing),
                                                label = "password_strength_fill"
                                            )
                                            val animatedStrengthColor by animateColorAsState(
                                                targetValue = targetStrengthColor,
                                                animationSpec = tween(durationMillis = strengthAnimMs, easing = FastOutSlowInEasing),
                                                label = "password_strength_color"
                                            )
                                            Column(
                                                modifier = Modifier.padding(top = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Password Strength", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD2BBFF))
                                                    Text(
                                                        passwordPolicy.strengthLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = animatedStrengthColor
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.14f))
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(animatedFill)
                                                            .height(5.dp)
                                                            .clip(CircleShape)
                                                            .background(animatedStrengthColor)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    @OptIn(ExperimentalFoundationApi::class)
                                    Column(
                                        modifier = Modifier.bringIntoViewRequester(signUpConfirmBringIntoView)
                                    ) {
                                        OutlinedTextField(
                                            value = confirmPassword,
                                            onValueChange = { if (it.length <= 24) confirmPassword = it },
                                            label = { Text("Confirm Password") },
                                            placeholder = { Text("Confirm your password") },
                                            singleLine = true,
                                            isError = confirmPasswordError != null,
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFD2BBFF)) },
                                            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = { submitSignUp() }
                                            ),
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        confirmPasswordVisible = !confirmPasswordVisible
                                                        updateMoodForPassword(signUpConfirmFocused, confirmPasswordVisible)
                                                    },
                                                    modifier = Modifier.testTag("signup_confirm_toggle")
                                                ) {
                                                    Icon(
                                                        imageVector = if (confirmPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = if (confirmPasswordVisible) "Hide confirmation" else "Show confirmation",
                                                        tint = Color(0xFFD2BBFF)
                                                    )
                                                }
                                            },
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(signUpConfirmFocus)
                                                .fieldValidationSemantics(confirmPasswordError)
                                                .onFocusChanged {
                                                    signUpConfirmFocused = it.isFocused
                                                    updateMoodForPassword(it.isFocused, confirmPasswordVisible)
                                                }
                                                .testTag("signup_confirm_input")
                                        )
                                        AttendXInlineError(errorText = confirmPasswordError, testTag = "signup_confirm_error")

                                        // Requirements panel appears only once Password is non-empty; hides again if cleared
                                        AnimatedVisibility(
                                            visible = passwordFeedback.showRequirementsPanel,
                                            enter = revealEnter,
                                            exit = revealExit,
                                            modifier = Modifier.testTag("password_requirements_panel")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 10.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0xFF190A2D))
                                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                                    .padding(12.dp)
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Text(
                                                        "Requirements:",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = Color.White
                                                    )
                                                    RequirementCheckRow("8–16 characters", passwordPolicy.lengthValid, animMode)
                                                    RequirementCheckRow("1 uppercase letter", passwordPolicy.hasUppercase, animMode)
                                                    RequirementCheckRow("1 number", passwordPolicy.hasNumber, animMode)
                                                    RequirementCheckRow("1 special symbol", passwordPolicy.hasSpecial, animMode)
                                                }
                                                AnimatedVisibility(
                                                    visible = passwordFeedback.showMatchRow,
                                                    enter = revealEnter,
                                                    exit = revealExit,
                                                    modifier = Modifier.testTag("password_match_row")
                                                ) {
                                                    Box(modifier = Modifier.padding(top = 5.dp)) {
                                                        RequirementCheckRow("Passwords match", passwordPolicy.matchesConfirmation, animMode)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { submitSignUp() },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF8B2EE5)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("signup_submit_button")
                                    ) {
                                        if (isLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF8B2EE5)
                                            )
                                        } else {
                                            Text("Create Account", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuthAssistantMascot(
                            mood = mascotMood,
                            greetingText = if (activeTab == AuthTab.SIGN_IN) "Hello! 👋" else null,
                            size = 160.dp
                        )
                        authCard(Modifier.weight(1f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuthAssistantMascot(
                            mood = mascotMood,
                            greetingText = if (activeTab == AuthTab.SIGN_IN) "Hello! 👋" else null,
                            size = 104.dp
                        )
                        authCard(Modifier.fillMaxWidth())
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showForgotDialog) {
        ForgotPasswordDialog(
            initialEmail = signInEmail,
            onDismiss = { showForgotDialog = false },
            onSendReset = onSendPasswordReset
        )
    }

    if (showPhoneDialog && mfaChallengeState == null) {
        PhoneSignInDialog(
            state = phoneAuthState,
            onDismiss = {
                onResetPhoneAuth()
                showPhoneDialog = false
            },
            onSendCode = { phone, resend -> onStartPhoneVerification(context, phone, resend) },
            onVerifyCode = { code ->
                scope.launch {
                    val result = onVerifyPhoneCode(code)
                    if (result is AuthResult.Success || result is AuthResult.MfaRequired) {
                        showPhoneDialog = false
                    }
                }
            },
            onChangeNumber = onResetPhoneAuth
        )
    }

    mfaChallengeState?.let { challenge ->
        MfaChallengeDialog(
            state = challenge,
            onSelectFactor = onSelectMfaFactor,
            onSendCode = { resend -> onSendMfaCode(context, resend) },
            onVerifyCode = { code ->
                scope.launch {
                    onVerifyMfaCode(code)
                }
            },
            onCancel = onCancelMfaChallenge
        )
    }
}

private data class AuthBannerMessage(
    val text: String,
    val color: Color,
    val details: List<String> = emptyList()
)

@Composable
private fun AuthSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFF7B289B).copy(alpha = 0.85f) else Color(0xFF2D164A),
        border = BorderStroke(1.dp, if (selected) Color(0xFFD98BFF) else Color.White.copy(alpha = 0.14f)),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else Color(0xFFCBB6E8)
            )
        }
    }
}

@Composable
private fun GoogleAuthButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF2C174A),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "G",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF4285F4)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
        }
    }
}

@Composable
private fun PhoneAuthButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF281244),
        border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = Color(0xFFD2BBFF),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
        }
    }
}

@Composable
private fun RequirementCheckRow(label: String, satisfied: Boolean, animMode: AnimationMode) {
    val animMs = when (animMode) {
        AnimationMode.OFF -> 0
        AnimationMode.BALANCED -> 160
        AnimationMode.HIGH -> 220
    }
    val iconColor by animateColorAsState(
        targetValue = if (satisfied) StatusPresent else Color(0xFF7D6B99),
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "req_icon_color"
    )
    val textColor by animateColorAsState(
        targetValue = if (satisfied) StatusPresent else Color(0xFFB5A3D1),
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "req_text_color"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Icon(
            imageVector = if (satisfied) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = if (satisfied) "Requirement met" else "Requirement not met",
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
    }
}

@Composable
private fun ForgotPasswordDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSendReset: suspend (String) -> PasswordResetResult
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(initialEmail) }
    var attempted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PasswordResetResult?>(null) }
    val emailError = if (attempted || email.isNotEmpty()) ProfileValidation.validateEmail(email, required = true) else null

    AttendXModalDialog(
        title = "Reset Password",
        severity = FeedbackSeverity.INFO,
        confirmLabel = if (busy) "Sending..." else "Send Reset Email",
        confirmEnabled = !busy,
        dismissLabel = "Close",
        onConfirm = {
            attempted = true
            if (ProfileValidation.validateEmail(email, required = true) != null) return@AttendXModalDialog
            scope.launch {
                busy = true
                try {
                    result = onSendReset(email.trim())
                } finally {
                    busy = false
                }
            }
        },
        onDismiss = onDismiss,
        testTag = "reset_password_modal"
    ) {
        Text(
            "Enter the email address associated with your account to request a password reset link.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD2BBFF)
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = ProfileValidation.filterEmailInput(it); result = null },
            label = { Text("Email Address") },
            singleLine = true,
            isError = emailError != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .fieldValidationSemantics(emailError)
        )
        AttendXInlineError(errorText = emailError, testTag = "reset_password_email_error")
        result?.let { r ->
            Text(
                text = r.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (r.sent) StatusPresent else StatusLeave
            )
        }
    }
}
