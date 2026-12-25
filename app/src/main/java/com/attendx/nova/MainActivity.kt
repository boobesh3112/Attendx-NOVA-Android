package com.attendx.nova

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.AttendXBackground
import com.attendx.nova.ui.components.AttendXBottomDock
import com.attendx.nova.ui.screens.AttendanceCalendarScreen
import com.attendx.nova.ui.screens.ExportCenterScreen
import com.attendx.nova.ui.screens.FacultyScreen
import com.attendx.nova.ui.screens.HolidayCalendarScreen
import com.attendx.nova.ui.screens.HomeDashboardScreen
import com.attendx.nova.ui.screens.LaunchIntroScreen
import com.attendx.nova.ui.screens.MarkAttendanceScreen
import com.attendx.nova.ui.screens.OnboardingWizardScreen
import com.attendx.nova.ui.screens.PrivacyPolicyScreen
import com.attendx.nova.ui.screens.ReportsAnalyticsScreen
import com.attendx.nova.ui.screens.SettingsScreen
import com.attendx.nova.ui.screens.StudentsScreen
import com.attendx.nova.ui.screens.TermsConditionsScreen
import com.attendx.nova.ui.screens.TimetableScreen
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.AttendXNovaTheme
import com.attendx.nova.ui.theme.ThemeMode
import com.attendx.nova.viewmodel.AttendXViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    val snackbarHostState = remember { SnackbarHostState() }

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

    AttendXNovaTheme(
        themeMode = state.themeMode,
        accentOption = state.accentOption,
        animationMode = state.animationMode
    ) {
        when {
            state.showSplash -> {
                LaunchIntroScreen(onFinished = viewModel::dismissSplash)
            }

            state.showOnboarding -> {
                OnboardingWizardScreen(
                    initialProfile = state.profile,
                    initialPreferences = state.preferences,
                    onComplete = viewModel::completeOnboarding,
                    onSkip = viewModel::skipOnboarding
                )
            }

            else -> {
                BackHandler(enabled = state.secondaryRoute != SecondaryRoute.NONE || state.currentTab != AppDestination.HOME) {
                    if (state.secondaryRoute != SecondaryRoute.NONE) {
                        viewModel.closeSecondary()
                    } else if (state.currentTab != AppDestination.HOME) {
                        viewModel.selectTab(AppDestination.HOME)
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
                        val context = LocalContext.current
                        val density = LocalDensity.current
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
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:SCHEDULE" -> TimetableScreen(
                                            state = state,
                                            onUpsertPeriod = viewModel::upsertPeriod,
                                            onDeletePeriod = viewModel::deletePeriod,
                                            onOpenFaculty = { viewModel.openSecondary(SecondaryRoute.FACULTY) },
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:REPORTS" -> ReportsAnalyticsScreen(
                                            state = state,
                                            onOpenSecondary = viewModel::openSecondary,
                                            contentPadding = screenPadding
                                        )

                                        key == "tab:SETTINGS" -> SettingsScreen(
                                            state = state,
                                            onUpdateProfile = viewModel::updateProfile,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetAccent = viewModel::setAccentOption,
                                            onSetAnimationMode = viewModel::setAnimationMode,
                                            onToggleSound = viewModel::toggleSound,
                                            onToggleHaptics = viewModel::toggleHaptics,
                                            onToggleVoice = viewModel::toggleVoiceAlerts,
                                            onSetThreshold = viewModel::setLowThreshold,
                                            onOpenSecondary = viewModel::openSecondary,
                                            onShareBackup = viewModel::shareBackupFile,
                                            onPreviewRestore = viewModel::previewRestoreJson,
                                            onApplyRestore = viewModel::applyPendingRestore,
                                            onDismissRestore = viewModel::dismissRestorePreview,
                                            onEndSemesterReset = viewModel::endSemesterResetSessions,
                                            onLoadSampleClass = viewModel::loadSampleClass,
                                            contentPadding = screenPadding
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
