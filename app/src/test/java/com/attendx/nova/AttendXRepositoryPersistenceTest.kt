package com.attendx.nova

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.PersistedData
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Student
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
class AttendXRepositoryPersistenceTest {

    private lateinit var context: Context
    private lateinit var prefsV2: SharedPreferences
    private lateinit var legacyPrefs: SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsV2 = context.getSharedPreferences("attendx_nova_v2", Context.MODE_PRIVATE)
        legacyPrefs = context.getSharedPreferences("attendx_native", Context.MODE_PRIVATE)
        prefsV2.edit().clear().commit()
        legacyPrefs.edit().clear().commit()
    }

    /** Records editor mutations and either forwards to delegate.commit() or rejects atomically. */
    private class SimulatedFailureSharedPreferences(
        private val delegate: SharedPreferences,
        var failCommit: Boolean
    ) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor {
            val realEditor = delegate.edit()
            return object : SharedPreferences.Editor {
                override fun putString(key: String?, value: String?) = apply { realEditor.putString(key, value) }
                override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { realEditor.putStringSet(key, values) }
                override fun putInt(key: String?, value: Int) = apply { realEditor.putInt(key, value) }
                override fun putLong(key: String?, value: Long) = apply { realEditor.putLong(key, value) }
                override fun putFloat(key: String?, value: Float) = apply { realEditor.putFloat(key, value) }
                override fun putBoolean(key: String?, value: Boolean) = apply { realEditor.putBoolean(key, value) }
                override fun remove(key: String?) = apply { realEditor.remove(key) }
                override fun clear() = apply { realEditor.clear() }
                override fun commit(): Boolean = if (failCommit) false else realEditor.commit()
                override fun apply() {
                    if (!failCommit) realEditor.apply()
                }
            }
        }
    }

    @Test
    fun legacyMigration_importsValidDataLeavesSourceUntouchedAndIsIdempotent() {
        val rawStudents = """
            [
              {"id":"leg_1","name":"Aarav","rollNumber":"24CS001"},
              {"id":"","name":"Broken No ID","rollNumber":"24CS999"}
            ]
        """.trimIndent()
        val rawAttendance = """{"leg_1":"P"}"""
        legacyPrefs.edit()
            .putString("students", rawStudents)
            .putString("attendance:2026-04-01", rawAttendance)
            .putString("attendance:bad-date", """{"leg_1":"P"}""")
            .commit()

        val repo1 = AttendXRepository(context)
        val firstLoad = repo1.loadAll()

        assertEquals(1, firstLoad.students.size)
        assertEquals("Aarav", firstLoad.students[0].name)
        assertEquals(1, firstLoad.sessions.size)
        assertEquals(AttendanceStatus.PRESENT, firstLoad.sessions[0].entries["leg_1"])
        assertTrue(prefsV2.getBoolean("legacy_migrated_v1", false))
        assertEquals(2, prefsV2.getInt("legacy_migrated_skipped_count", -1))

        // Legacy store must remain untouched
        assertEquals(rawStudents, legacyPrefs.getString("students", null))
        assertEquals(rawAttendance, legacyPrefs.getString("attendance:2026-04-01", null))

        // Edit persisted roster, then recreate repository (simulated app restart)
        repo1.saveStudents(firstLoad.students + Student("new_2", "Divya", "24CS002"))
        val repo2 = AttendXRepository(context)
        val secondLoad = repo2.loadAll()

        assertEquals(2, secondLoad.students.size)
        assertEquals(1, secondLoad.sessions.size)
        // Migration activity should only have been logged once
        assertEquals(1, secondLoad.activities.count { it.title == "Migrated prototype records" })
    }

    @Test
    fun legacyMigration_refusesToOverwriteCorruptExistingJson() {
        val corruptRaw = "{not-a-json-array"
        prefsV2.edit().putString("students", corruptRaw).commit()
        legacyPrefs.edit()
            .putString("students", """[{"id":"leg_1","name":"Aarav","rollNumber":"24CS001"}]""")
            .commit()

        val repo = AttendXRepository(context)
        repo.loadAll()

        assertEquals(corruptRaw, prefsV2.getString("students", null))
        assertFalse(prefsV2.getBoolean("legacy_migrated_v1", false))
    }

    @Test
    fun legacyMigration_doesNotSetMarkerIfCommitFails_andRetriesCleanly() {
        legacyPrefs.edit()
            .putString("students", """[{"id":"leg_1","name":"Aarav","rollNumber":"24CS001"}]""")
            .putString("attendance:2026-04-02", """{"leg_1":"OD"}""")
            .commit()

        val failingPrefs = SimulatedFailureSharedPreferences(prefsV2, failCommit = true)
        val repoFail = AttendXRepository(context, prefs = failingPrefs, legacyPrefs = legacyPrefs)
        val failedLoad = repoFail.loadAll()

        assertTrue(failedLoad.students.isEmpty())
        assertFalse(prefsV2.getBoolean("legacy_migrated_v1", false))

        // Now allow commit() to succeed on next launch
        failingPrefs.failCommit = false
        val retryLoad = repoFail.loadAll()
        assertEquals(1, retryLoad.students.size)
        assertEquals(1, retryLoad.sessions.size)
        assertTrue(prefsV2.getBoolean("legacy_migrated_v1", false))
    }

    @Test
    fun saveAllForRestore_isAtomicOnFailureAndPersistsAcrossReload() {
        val originalRepo = AttendXRepository(context)
        val existingStudent = Student("orig_1", "Original Student", "25AD001")
        val existingSession = AttendanceSession("2026-04-10", "daily", mapOf("orig_1" to AttendanceStatus.PRESENT))
        originalRepo.saveProfile(ClassProfile(repName = "Original Rep", department = "AI & DS", section = "A"))
        originalRepo.saveStudents(listOf(existingStudent))
        originalRepo.saveSessions(listOf(existingSession))

        val incoming = PersistedData(
            profile = ClassProfile(repName = "Restored Rep", department = "CSE", section = "B"),
            students = listOf(Student("res_1", "Restored Student", "25CS001")),
            sessions = listOf(AttendanceSession("2026-05-01", "daily", mapOf("res_1" to AttendanceStatus.ON_DUTY)))
        )

        // Failed commit must leave original records intact
        val failingPrefs = SimulatedFailureSharedPreferences(prefsV2, failCommit = true)
        val failingRepo = AttendXRepository(context, prefs = failingPrefs, legacyPrefs = legacyPrefs)
        assertFalse(failingRepo.saveAllForRestore(incoming))

        val afterFailure = AttendXRepository(context).loadAll()
        assertEquals("Original Rep", afterFailure.profile.repName)
        assertEquals(listOf("orig_1"), afterFailure.students.map { it.id })
        assertEquals(listOf("2026-04-10"), afterFailure.sessions.map { it.dateIso })

        // Parse failure must also leave existing records untouched
        assertTrue(originalRepo.parseBackupJson("{}").isFailure)
        assertTrue(originalRepo.parseBackupJson("not-json").isFailure)

        // Successful commit persists all restored data across a fresh repository instance
        failingPrefs.failCommit = false
        assertTrue(failingRepo.saveAllForRestore(incoming))
        val afterSuccess = AttendXRepository(context).loadAll()
        assertEquals("Restored Rep", afterSuccess.profile.repName)
        assertEquals(listOf("res_1"), afterSuccess.students.map { it.id })
        assertEquals(AttendanceStatus.ON_DUTY, afterSuccess.sessions.single().entries["res_1"])
    }
}
