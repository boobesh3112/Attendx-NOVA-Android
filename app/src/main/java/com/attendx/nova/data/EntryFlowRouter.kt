package com.attendx.nova.data

import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.SecuritySetupState

/**
 * Pure-JVM deterministic router controlling the AttendX Nova entry sequence:
 * INTRO -> WELCOME -> AUTH -> [MIGRATION_CONFIRM] -> ONBOARDING -> [APP_LOCK] -> DASHBOARD
 */
object EntryFlowRouter {

    fun stageAfterIntro(
        session: AuthSession,
        onboardingCompleted: Boolean,
        hasExistingLocalData: Boolean,
        migrationConfirmed: Boolean,
        security: SecuritySetupState,
        biometricReadyOnDevice: Boolean,
        sessionUnlockedInMemory: Boolean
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
            sessionUnlockedInMemory = sessionUnlockedInMemory
        )
    }

    fun stageAfterAuth(
        onboardingCompleted: Boolean,
        hasExistingLocalData: Boolean,
        migrationConfirmed: Boolean,
        security: SecuritySetupState,
        biometricReadyOnDevice: Boolean,
        sessionUnlockedInMemory: Boolean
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
