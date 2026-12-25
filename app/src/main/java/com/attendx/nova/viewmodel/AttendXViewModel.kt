package com.attendx.nova.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import com.attendx.nova.data.AttendXDefaults
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.FacultyLinkSync
import com.attendx.nova.data.NetworkMonitor
import com.attendx.nova.data.NetworkStatusState
import com.attendx.nova.data.NovaChatRepository
import com.attendx.nova.data.NovaChatUiState
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.data.PersistedData
import com.attendx.nova.data.ReportExporter
import com.attendx.nova.data.UnavailableNovaChatService
import com.attendx.nova.data.BackupReminderFrequency
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.StorageBreakdown
import com.attendx.nova.model.ActivityEntry
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.BackupHistoryEntry
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.LoginHistoryEntry
import com.attendx.nova.model.Period
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.model.Student
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.ThemeMode
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class AttendXUiState(
    val showSplash: Boolean = true,
    val showOnboarding: Boolean = false,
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
    val pendingRestoreData: PersistedData? = null,
    val isSampleLoaded: Boolean = false,
    val avatarVersion: Int = 0
) {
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
    private val networkMonitor = NetworkMonitor(application)
    private val novaChatRepo = NovaChatRepository(
        service = UnavailableNovaChatService(),
        isOnlineProvider = { networkMonitor.state.value.isOnline }
    )
    private val _state = MutableStateFlow(AttendXUiState())
    val state: StateFlow<AttendXUiState> = _state.asStateFlow()
    val networkStatus: StateFlow<NetworkStatusState> = networkMonitor.state
    val novaChatState: StateFlow<NovaChatUiState> = novaChatRepo.state

    init {
        val loaded = repo.loadAll()
        val today = LocalDate.now()
        val todaySession = loaded.sessions.firstOrNull { it.dateIso == today.toString() && it.periodId == "daily" }
        _state.value = AttendXUiState(
            showSplash = true,
            showOnboarding = !loaded.preferences.onboardingCompleted && loaded.students.isEmpty(),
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
            storageBreakdown = repo.measureStorage(application),
            selectedDate = today,
            selectedPeriodId = "daily",
            draftEntries = todaySession?.entries ?: emptyMap(),
            hasUnsavedDraft = false
        )
        viewModelScope.launch {
            networkMonitor.state.collect { net ->
                novaChatRepo.updateConnectivity(net.isOnline)
            }
        }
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
        viewModelScope.launch {
            novaChatRepo.sendUserMessage(text)
        }
    }

    fun retryNovaMessage(messageId: String) {
        viewModelScope.launch {
            novaChatRepo.retryMessage(messageId)
        }
    }

    fun clearNovaConversation() {
        novaChatRepo.clearConversation()
    }

    fun dismissSplash() {
        _state.update { it.copy(showSplash = false) }
    }

    fun completeOnboarding(
        profile: ClassProfile,
        preferences: AppPreferences,
        useDefaultTimetable: Boolean,
        loadSample: Boolean
    ) {
        if (loadSample) {
            val prefsToSave = preferences.copy(onboardingCompleted = true, termsAccepted = true)
            repo.savePreferences(prefsToSave)
            _state.update { it.copy(preferences = prefsToSave) }
            loadSampleClass()
        } else {
            repo.saveProfile(profile)
            val newPrefs = preferences.copy(onboardingCompleted = true, termsAccepted = true)
            repo.savePreferences(newPrefs)
            val newPeriods = if (useDefaultTimetable && _state.value.periods.isEmpty()) {
                AttendXDefaults.defaultEightPeriodTimetable().also { repo.savePeriods(it) }
            } else {
                _state.value.periods
            }
            _state.update {
                it.copy(
                    showOnboarding = false,
                    profile = profile,
                    preferences = newPrefs,
                    periods = newPeriods,
                    snackbarMessage = "Workspace ready for ${profile.classLabel}"
                )
            }
            recordActivity("Completed setup", "${profile.classLabel}${if (useDefaultTimetable) " • 8-period template" else ""}")
        }
    }

    fun skipOnboarding() {
        val newPrefs = _state.value.preferences.copy(onboardingCompleted = true)
        repo.savePreferences(newPrefs)
        _state.update { it.copy(showOnboarding = false, preferences = newPrefs) }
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
                showOnboarding = false,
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

    // --- Profile & Preferences ---
    fun updateProfile(profile: ClassProfile, avatarChanged: Boolean = false) {
        repo.saveProfile(profile)
        _state.update {
            it.copy(
                profile = profile,
                avatarVersion = if (avatarChanged) it.avatarVersion + 1 else it.avatarVersion,
                snackbarMessage = "Profile updated"
            )
        }
        recordActivity("Updated class profile", profile.classLabel)
    }

    fun setThemeMode(mode: ThemeMode) {
        val updated = _state.value.preferences.copy(themeModeName = mode.name)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun setAccentOption(accent: AccentOption) {
        val updated = _state.value.preferences.copy(accentName = accent.name)
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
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
    }

    fun updatePreferences(transform: AppPreferences.() -> AppPreferences) {
        val updated = _state.value.preferences.transform()
        repo.savePreferences(updated)
        _state.update { it.copy(preferences = updated) }
    }

    fun setAiCompanion(style: CompanionStyle) {
        updatePreferences { copy(aiCompanionId = style.id) }
        _state.update {
            it.copy(
                snackbarMessage = if (style.isEnabled) "${style.displayName} selected as companion"
                else "Floating assistant hidden"
            )
        }
    }

    fun setBackupReminder(frequency: BackupReminderFrequency) {
        updatePreferences { copy(backupReminderFrequency = frequency.id) }
        _state.update { it.copy(snackbarMessage = "Backup reminder set to ${frequency.label}") }
    }

    fun refreshStorage() {
        val measured = repo.measureStorage(getApplication())
        _state.update { it.copy(storageBreakdown = measured) }
    }

    fun clearExportCache() {
        val freed = repo.clearExportCache(getApplication())
        val updated = repo.measureStorage(getApplication())
        val formatted = com.attendx.nova.data.StorageCalculator.formatByteSize(freed)
        _state.update {
            it.copy(
                storageBreakdown = updated,
                snackbarMessage = "Cleared export cache ($formatted freed)"
            )
        }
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
            _state.update { it.copy(snackbarMessage = "Session is locked. Unlock to edit.") }
            return
        }
        val base = (if (current.hasUnsavedDraft) current.draftEntries else current.activeSession.entries).toMutableMap()
        if (status == AttendanceStatus.UNMARKED) base.remove(studentId) else base[studentId] = status
        _state.update { it.copy(draftEntries = base, hasUnsavedDraft = true) }
    }

    fun markAll(status: AttendanceStatus) {
        val current = _state.value
        if (current.activeSession.isLocked) return
        val updated = current.students.associate { it.id to status }
        _state.update {
            it.copy(
                draftEntries = updated,
                hasUnsavedDraft = true,
                snackbarMessage = "Marked all ${current.students.size} as ${status.label}"
            )
        }
    }

    fun saveAttendanceSession(lock: Boolean) {
        val current = _state.value
        val key = "${current.selectedDate}|${current.selectedPeriodId}"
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
                snackbarMessage = if (lock) "Attendance saved & locked" else "Draft saved (${entries.size} marked)"
            )
        }
        recordActivity(
            title = if (lock) "Locked attendance" else "Saved attendance",
            subtitle = "${current.selectedDate} • ${newSession.presentCount}P ${newSession.absentCount}A ${newSession.onDutyCount}OD"
        )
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
                hasUnsavedDraft = false,
                snackbarMessage = "Session unlocked for editing"
            )
        }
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
        _state.update {
            it.copy(
                students = updated,
                snackbarMessage = if (exists) "Updated ${cleaned.name}" else "Added ${cleaned.name}"
            )
        }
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
        _state.update { it.copy(students = updated, snackbarMessage = "Removed ${target.name} from roster") }
        recordActivity("Removed student", target.rollNumber)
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
        _state.update { it.copy(faculty = updated, periods = updatedPeriods, snackbarMessage = msg) }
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
            "Removed ${target.name} • Kept ${unlinkResult.affectedCount} period(s) with saved name"
        } else {
            "Removed ${target.name}"
        }
        _state.update { it.copy(faculty = updated, periods = updatedPeriods, snackbarMessage = msg) }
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
        _state.update { it.copy(periods = updated, snackbarMessage = if (exists) "Updated ${cleanedPeriod.subject}" else "Added ${cleanedPeriod.subject}") }
        return null
    }

    fun deletePeriod(periodId: String) {
        val updated = _state.value.periods.filterNot { it.id == periodId }
        repo.savePeriods(updated)
        _state.update { it.copy(periods = updated, snackbarMessage = "Period removed") }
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
        _state.update { it.copy(holidays = updated, snackbarMessage = if (exists) "Updated holiday" else "Added ${holiday.name}") }
        return null
    }

    fun deleteHoliday(holidayId: String) {
        val target = _state.value.holidays.firstOrNull { it.id == holidayId } ?: return
        val updated = _state.value.holidays.filterNot { it.id == holidayId }
        repo.saveHolidays(updated)
        _state.update {
            it.copy(
                holidays = updated,
                lastDeletedHoliday = target,
                snackbarMessage = "Deleted ${target.name}"
            )
        }
    }

    fun undoDeleteHoliday() {
        val h = _state.value.lastDeletedHoliday ?: return
        val updated = (_state.value.holidays + h).sortedBy { it.dateIso }
        repo.saveHolidays(updated)
        _state.update { it.copy(holidays = updated, lastDeletedHoliday = null, snackbarMessage = "Restored ${h.name}") }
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
        _state.update { it.copy(snackbarMessage = "${format.label} report copied to clipboard") }
    }

    fun shareExportReport(format: ExportFormat, scope: ExportScope, note: String) {
        val s = _state.value
        val ctx = getApplication<Application>()
        try {
            val file = ReportExporter.exportToFile(ctx, format, scope, s.profile, s.students, s.sessions, note)
            val shared = ReportExporter.shareFile(ctx, file, format.mimeType, "AttendX Nova Report (${scope.label})")
            if (!shared) {
                Toast.makeText(ctx, "No app available to share ${format.label}", Toast.LENGTH_SHORT).show()
            } else {
                recordActivity("Exported ${format.label} report", scope.label)
            }
        } catch (e: Exception) {
            _state.update { it.copy(snackbarMessage = "Export failed: ${e.message ?: "unknown error"}") }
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
                _state.update { it.copy(snackbarMessage = "Backup saved locally (${file.name}), no share app found") }
            }
            recordActivity("Created backup", "${_state.value.students.size} students • ${_state.value.sessions.size} sessions")
        } catch (e: Exception) {
            _state.update { it.copy(snackbarMessage = "Backup failed: ${e.message}") }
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
            _state.update {
                it.copy(
                    pendingRestoreData = null,
                    snackbarMessage = "Restore failed while writing local storage. Current data unchanged."
                )
            }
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
                hasUnsavedDraft = false,
                snackbarMessage = "Restored ${data.students.size} students & ${data.sessions.size} sessions"
            )
        }
        recordBackupEvent(
            action = "RESTORE",
            studentsCount = data.students.size,
            sessionsCount = data.sessions.size,
            sizeBytes = repo.buildBackupJson(data).toByteArray(Charsets.UTF_8).size.toLong()
        )
        refreshStorage()
        recordActivity("Restored backup", "${data.students.size} students • ${data.sessions.size} sessions")
    }

    fun endSemesterResetSessions() {
        repo.clearAllSessionData()
        _state.update {
            it.copy(
                sessions = emptyList(),
                draftEntries = emptyMap(),
                hasUnsavedDraft = false,
                activities = listOf(ActivityEntry(title = "Started new semester", subtitle = "Attendance logs archived/cleared")),
                snackbarMessage = "Attendance sessions cleared for new semester"
            )
        }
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
