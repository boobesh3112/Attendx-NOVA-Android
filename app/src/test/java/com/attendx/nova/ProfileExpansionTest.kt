package com.attendx.nova

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.BackupCodec
import com.attendx.nova.data.PersistedData
import com.attendx.nova.data.ProfilePhotoCropMath
import com.attendx.nova.data.ProfilePhotoStorage
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.model.ClassProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileExpansionTest {

    @Test
    fun validation_acceptsInternationalPhoneAndRejectsInvalidValues() {
        assertNull(ProfileValidation.validatePhone(""))
        assertNull(ProfileValidation.validatePhone("+91 98765 43210"))
        assertNull(ProfileValidation.validatePhone("+1 (415) 555-0199"))
        assertNotNull(ProfileValidation.validatePhone("123"))
        assertNotNull(ProfileValidation.validatePhone("abc-1234567"))

        assertNull(ProfileValidation.validateEmail("", required = false))
        assertNotNull(ProfileValidation.validateEmail("", required = true))
        assertNull(ProfileValidation.validateEmail("tutor.name@college.edu"))
        assertNotNull(ProfileValidation.validateEmail("invalid-email"))
    }

    @Test
    fun inputFilters_stripInvalidEmailAndPhoneCharactersAndCapLength() {
        assertEquals("rep.name@college.edu", ProfileValidation.filterEmailInput(" rep.name@@college.edu! "))
        assertEquals("user+1@test.co", ProfileValidation.filterEmailInput("user+1@test.co#$"))
        assertEquals("+91 98765 43210", ProfileValidation.filterPhoneInput("+91 abc98765+ 43210#"))
        // Capped at 15 digits max
        assertEquals("123456789012345", ProfileValidation.filterPhoneInput("1234567890123456789"))
        assertNotNull(ProfileValidation.validateFullName(""))
        assertNotNull(ProfileValidation.validateFullName("A"))
        assertNull(ProfileValidation.validateFullName("Asha"))
    }

    @Test
    fun academicYear_supportsVariableDurationsAndManualOverride() {
        assertEquals(2027, ProfileValidation.suggestEndYear(2025, 2))
        assertEquals(2028, ProfileValidation.suggestEndYear(2025, 3))
        assertEquals(2029, ProfileValidation.suggestEndYear(2025, 4))
        assertEquals(2030, ProfileValidation.suggestEndYear(2025, 5))
        assertEquals("2025–2029", ProfileValidation.formatAcademicYearRange(2025, 2029))
        assertNotNull(ProfileValidation.validateAcademicYearRange(2026, 2026))
        assertNotNull(ProfileValidation.validateAcademicYearRange(2027, 2025))
        assertEquals(2025 to 2029, ProfileValidation.parseAcademicYearPair("2025-2029"))
        assertEquals(0 to 0, ProfileValidation.parseAcademicYearPair("bad"))
    }

    @Test
    fun photoCropMath_clampsRectAndComputesPowerOfTwoSample() {
        val rect = ProfilePhotoCropMath.computeSquareCropRect(1600, 1200, zoom = 2f, offsetXNorm = 1f, offsetYNorm = -1f)
        assertTrue(rect.left >= 0 && rect.top >= 0)
        assertTrue(rect.left + rect.size <= 1600)
        assertTrue(rect.top + rect.size <= 1200)
        assertEquals(600, rect.size)

        assertEquals(1, ProfilePhotoCropMath.calculateInSampleSize(1024, 1024, 1024))
        assertEquals(2, ProfilePhotoCropMath.calculateInSampleSize(4096, 3072, 1024))
        assertNull(ProfilePhotoStorage.loadSavedAvatar("/nonexistent/path/avatar.png"))
    }

    @Test
    fun repositoryAndBackup_migratesLegacyProfileAndKeepsNewFieldsAndLocalPhoto() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("test_profile_exp", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val legacy = ctx.getSharedPreferences("test_legacy_exp", Context.MODE_PRIVATE).apply { edit().clear().commit() }

        // Legacy profile missing className, academicYearStart/End, tutorPhone, tutorEmail, photoPath
        prefs.edit().putString(
            "profile",
            JSONObject()
                .put("repName", "Boobesh N")
                .put("department", "AI & DS")
                .put("year", "2nd Year")
                .put("academicYear", "2025-2029")
                .toString()
        ).commit()

        val repo = AttendXRepository(ctx, prefs, legacy)
        val loaded = repo.loadAll().profile
        assertEquals("Boobesh N", loaded.repName)
        assertEquals("2nd Year", loaded.year)
        assertEquals(2025, loaded.academicYearStart)
        assertEquals(2029, loaded.academicYearEnd)
        assertEquals("", loaded.tutorPhone)
        assertEquals("", loaded.photoPath)

        // Save expanded fields including separate study year vs academic batch
        val updated = loaded.copy(
            className = "AIDS102",
            year = "3rd Year",
            academicYearStart = 2024,
            academicYearEnd = 2028,
            tutorName = "Dr. Meera Nair",
            tutorPhone = "+91 98400 11223",
            tutorEmail = "meera@college.edu",
            photoPath = "/data/user/0/com.attendx.nova/files/profile_avatar.png"
        )
        repo.saveProfile(updated)
        val reloaded = repo.loadAll().profile
        assertEquals("AIDS102", reloaded.className)
        assertEquals("3rd Year", reloaded.year)
        assertEquals("2024–2028", reloaded.academicYearLabel)
        assertEquals("+91 98400 11223", reloaded.tutorPhone)
        assertEquals("meera@college.edu", reloaded.tutorEmail)

        // Backup omits local photo path and restores new fields while preserving local avatar path
        val json = BackupCodec.buildBackupJson(PersistedData(profile = updated))
        assertTrue(json.contains("\"profilePhotoIncluded\": false"))
        val restored = BackupCodec.parseBackupJson(
            raw = json,
            fallbackProfile = ClassProfile(photoPath = "/local/keep_me.png"),
            fallbackPreferences = com.attendx.nova.model.AppPreferences(),
            fallbackActivities = emptyList()
        ).getOrThrow()
        assertEquals("AIDS102", restored.profile.className)
        assertEquals("3rd Year", restored.profile.year)
        assertEquals(2024, restored.profile.academicYearStart)
        assertEquals(2028, restored.profile.academicYearEnd)
        assertEquals("+91 98400 11223", restored.profile.tutorPhone)
        assertEquals("/local/keep_me.png", restored.profile.photoPath)
    }
}
