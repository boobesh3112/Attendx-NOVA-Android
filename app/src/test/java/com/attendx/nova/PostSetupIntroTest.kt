package com.attendx.nova

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.EntryFlowRouter
import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.SecuritySetupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PostSetupIntroTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun resolveIntroFirstNamePrefersProfileThenAuthThenRep() {
        assertEquals("Asha", EntryFlowRouter.resolveIntroFirstName("  Asha   Raman  ", "Google User"))
        assertEquals("Priya", EntryFlowRouter.resolveIntroFirstName("Class Representative", "Priya Nair"))
        assertEquals("Boobesh", EntryFlowRouter.resolveIntroFirstName("", "Boobesh"))
        assertEquals("Rep", EntryFlowRouter.resolveIntroFirstName("", ""))
        assertEquals("Rep", EntryFlowRouter.resolveIntroFirstName("Class Representative", "Class Representative"))
        assertEquals("Rep", EntryFlowRouter.resolveIntroFirstName("   ", "   "))
    }

    @Test
    fun cyclingWordsMatchExactRequestedSequence() {
        assertEquals(
            listOf("Present", "Organized", "In Charge", "On Track", "Leading"),
            EntryFlowRouter.INTRO_CYCLING_WORDS
        )
    }

    @Test
    fun routerShowsPostSetupIntroOnlyOnceAfterNewSetupAndSurvivesRestart() {
        val session = AuthSession(isAuthenticated = true, mode = AuthMode.GOOGLE_FIREBASE, displayName = "Asha")
        val sec = SecuritySetupState(pinConfigured = true, pinLength = 4)

        // Ordinary launch for existing user (postSetupIntroPending = false) skips intro
        assertEquals(
            AppEntryStage.APP_LOCK,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = false, postSetupIntroPending = false)
        )
        assertEquals(
            AppEntryStage.DASHBOARD,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = true, postSetupIntroPending = false)
        )

        // Process recreation while post-setup intro is still pending does NOT repeat ONBOARDING
        assertEquals(
            AppEntryStage.APP_LOCK,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = false, postSetupIntroPending = true)
        )
        assertEquals(
            AppEntryStage.POST_SETUP_INTRO,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = true, postSetupIntroPending = true)
        )
    }

    @Test
    fun repositoryPersistsIntroFlagsAndDefaultsLegacyPrefsToFalse() {
        val repo = AttendXRepository(app)
        val prefsStore = app.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE)

        // Legacy JSON missing new intro flags must default both to false
        prefsStore.edit().putString("preferences", """{"onboardingCompleted":true,"onboardingStepIndex":6}""").commit()
        val legacyLoaded = repo.loadAll().preferences
        assertTrue(legacyLoaded.onboardingCompleted)
        assertFalse(legacyLoaded.postSetupIntroPending)
        assertFalse(legacyLoaded.postSetupIntroCompleted)

        // Saving pending flag round-trips accurately
        repo.savePreferences(AppPreferences(onboardingCompleted = true, onboardingStepIndex = 6, postSetupIntroPending = true, postSetupIntroCompleted = false))
        val pendingLoaded = repo.loadAll().preferences
        assertTrue(pendingLoaded.postSetupIntroPending)
        assertFalse(pendingLoaded.postSetupIntroCompleted)

        // Saving completed flag round-trips accurately
        repo.savePreferences(pendingLoaded.copy(postSetupIntroPending = false, postSetupIntroCompleted = true))
        val completedLoaded = repo.loadAll().preferences
        assertFalse(completedLoaded.postSetupIntroPending)
        assertTrue(completedLoaded.postSetupIntroCompleted)
    }
}
