package com.attendx.nova.data

import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.SecuritySetupState

/**
 * Pure-JVM deterministic router controlling the AttendX Nova entry sequence:
 * INTRO -> WELCOME -> AUTH -> [MIGRATION_CONFIRM] -> ONBOARDING -> [APP_LOCK] -> [POST_SETUP_INTRO] -> DASHBOARD
 */
object EntryFlowRouter {

    const val INTRO_FALLBACK_NAME = "Rep"
    val INTRO_CYCLING_WORDS = listOf("Present", "Organized", "In Charge", "On Track", "Leading")

    /**
     * Resolves the user's first name for the post-setup intro experience, checking the stored
     * profile name first, then the authenticated display name, falling back cleanly to "Rep".
     */
    fun resolveIntroFirstName(profileName: String, authDisplayName: String): String {
        val fromProfile = AuthProfilePrefillHelper.firstNameOrFallback(profileName, fallback = "")
        if (fromProfile.isNotBlank()) return fromProfile
        val fromAuth = AuthProfilePrefillHelper.firstNameOrFallback(authDisplayName, fallback = "")
        if (fromAuth.isNotBlank()) return fromAuth
        return INTRO_FALLBACK_NAME
    }

    fun stageAfterIntro(
        session: AuthSession,
        onboardingCompleted: Boolean,
        hasExistingLocalData: Boolean,
        migrationConfirmed: Boolean,
        security: SecuritySetupState,
        biometricReadyOnDevice: Boolean,
        sessionUnlockedInMemory: Boolean,
        postSetupIntroPending: Boolean = false
    ): AppEntryStage {
        if (!session.isAuthenticated) {
            return AppEntryStage.WELCOME
        }
        return stageAfterAuth(
            onboardingCompleted = onboardingCompleted,
            hasExistingLocalData = hasExistingLocalData,
            migrationConfirmed = migrationConfirmed,
            security = security,
            biometricReadyOnDevice = biometricReadyOnDevice,
            sessionUnlockedInMemory = sessionUnlockedInMemory,
            postSetupIntroPending = postSetupIntroPending
        )
    }

    fun stageAfterAuth(
        onboardingCompleted: Boolean,
        hasExistingLocalData: Boolean,
        migrationConfirmed: Boolean,
        security: SecuritySetupState,
        biometricReadyOnDevice: Boolean,
        sessionUnlockedInMemory: Boolean,
        postSetupIntroPending: Boolean = false
    ): AppEntryStage {
        // Never silently merge or overwrite an existing local-only workspace after sign-in.
        if (hasExistingLocalData && !migrationConfirmed) {
            return AppEntryStage.MIGRATION_CONFIRM
        }
        if (!onboardingCompleted) {
            return AppEntryStage.ONBOARDING
        }
        // Returning authenticated user with active local lock must unlock before Dashboard.
        if (security.pinConfigured && !sessionUnlockedInMemory) {
            return AppEntryStage.APP_LOCK
        }
        // Returning user who completed legacy onboarding without mandatory PIN yet goes to Security setup.
        if (!security.isMandatoryRequirementSatisfied(biometricReadyOnDevice)) {
            return AppEntryStage.ONBOARDING
        }
        if (postSetupIntroPending) {
            return AppEntryStage.POST_SETUP_INTRO
        }
        return AppEntryStage.DASHBOARD
    }

    /**
     * Resolves the resume step index (0..6) inside the 7-stage onboarding wizard.
     * - Legacy users who already finished profile/timetable but lack mandatory PIN resume at Step 3 (index 2).
     * - New or interrupted users resume at their persisted step clamped to 0..6.
     */
    fun resolveOnboardingStartStep(
        savedStepIndex: Int,
        onboardingCompleted: Boolean,
        termsAccepted: Boolean,
        security: SecuritySetupState,
        biometricReadyOnDevice: Boolean
    ): Int {
        if (onboardingCompleted && !security.isMandatoryRequirementSatisfied(biometricReadyOnDevice)) {
            return 2 // Step 3: Security
        }
        val clamped = savedStepIndex.coerceIn(0, 6)
        if (!termsAccepted && clamped > 0) return 0
        return clamped
    }
}

data class OnboardingMissingRequirement(
    val sectionTitle: String,
    val message: String,
    val targetStep: Int
)

/**
 * Single source of truth for onboarding validation and review summary copy across
 * Step 3 (Security), Step 6 (Review & Confirm), and AttendXViewModel completion.
 */
object OnboardingValidation {

    const val BIOMETRICS_UNAVAILABLE_MESSAGE =
        "Biometrics aren’t available on this device. You can continue using your app PIN."

    fun validateAcademicStep(profile: ClassProfile): String? {
        if (profile.institution.isBlank()) return "College / Institution name is required."
        if (profile.department.isBlank()) return "Department is required."
        if (profile.className.isBlank()) return "Class name (e.g. AIDS102) is required."
        ProfileValidation.validateAcademicYearRange(profile.academicYearStart, profile.academicYearEnd)
            ?.takeIf { profile.academicYearStart > 0 || profile.academicYearEnd > 0 }
            ?.let { return it }
        ProfileValidation.validatePhone(profile.phone, label = "Class Rep phone")?.let { return it }
        ProfileValidation.validatePhone(profile.tutorPhone, label = "Tutor phone")?.let { return it }
        ProfileValidation.validateEmail(profile.tutorEmail, required = false)?.let { return "Tutor email: $it" }
        return null
    }

    fun missingRequirementsForCompletion(
        profile: ClassProfile,
        termsAccepted: Boolean,
        privacyAccepted: Boolean,
        security: SecuritySetupState,
        biometricStatus: BiometricHardwareStatus
    ): List<OnboardingMissingRequirement> {
        val missing = mutableListOf<OnboardingMissingRequirement>()
        if (!termsAccepted || !privacyAccepted) {
            val detail = when {
                !termsAccepted && !privacyAccepted -> "Accept the Terms & Conditions and Privacy Policy."
                !termsAccepted -> "Accept the Terms & Conditions."
                else -> "Accept the Privacy Policy."
            }
            missing += OnboardingMissingRequirement(
                sectionTitle = "Policies",
                message = detail,
                targetStep = 0
            )
        }
        validateAcademicStep(profile)?.let { academicError ->
            missing += OnboardingMissingRequirement(
                sectionTitle = "Academic Details",
                message = academicError,
                targetStep = 1
            )
        }
        val bioReady = biometricStatus == BiometricHardwareStatus.READY
        when {
            !security.pinConfigured -> {
                missing += OnboardingMissingRequirement(
                    sectionTitle = "Security",
                    message = "Choose and confirm a 4-digit or 6-digit app PIN.",
                    targetStep = 2
                )
            }
            bioReady && !security.biometricEnabled && !security.biometricFallbackAcknowledged -> {
                missing += OnboardingMissingRequirement(
                    sectionTitle = "Security",
                    message = "Verify biometrics or choose to continue with your app PIN only.",
                    targetStep = 2
                )
            }
        }
        return missing
    }

    fun securityBiometricLabel(
        security: SecuritySetupState,
        biometricStatus: BiometricHardwareStatus
    ): String {
        val bioReady = biometricStatus == BiometricHardwareStatus.READY
        return when {
            security.biometricEnabled && bioReady -> "Enabled"
            security.biometricEnabled && biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> "Not Enrolled (PIN fallback)"
            security.biometricEnabled -> "Unavailable (PIN fallback)"
            bioReady -> "Skipped (PIN fallback)"
            biometricStatus == BiometricHardwareStatus.NOT_ENROLLED -> "Not Enrolled"
            else -> "Unavailable"
        }
    }

    fun securityReviewSummaryLine(
        security: SecuritySetupState,
        biometricStatus: BiometricHardwareStatus
    ): String {
        val pinStatus = if (security.pinConfigured) "Configured" else "Missing"
        val bioLabel = securityBiometricLabel(security, biometricStatus)
        return "PIN: $pinStatus · Biometrics: $bioLabel"
    }
}

