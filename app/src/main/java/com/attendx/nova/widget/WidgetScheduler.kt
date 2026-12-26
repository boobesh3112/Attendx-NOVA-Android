package com.attendx.nova.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Coordinates battery-friendly background updates for all 8 Glance widgets:
 * - Immediate push when app records, timetable, holidays, profile/theme, or lock state change
 * - Periodic WorkManager sync every 30 minutes (`ExistingPeriodicWorkPolicy.KEEP`)
 * - Inexact AlarmManager trigger at the next class start/end or midnight boundary
 *   (no exact-alarm permission required — fully Google Play compliant)
 */
object WidgetScheduler {
    const val ACTION_CLASS_BOUNDARY = "com.attendx.nova.action.WIDGET_CLASS_BOUNDARY"
    const val UNIQUE_PERIODIC_WORK = "attendx_widget_periodic_sync"
    const val UNIQUE_ONETIME_WORK = "attendx_widget_manual_sync"
    val KEY_WIDGET_REVISION = intPreferencesKey("attendx_widget_revision")
    private const val BOUNDARY_REQUEST_CODE = 44019

    private val pushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun allWidgetRegistry(): List<Pair<WidgetKind, () -> GlanceAppWidget>> = listOf(
        WidgetKind.LIVE_ATTENDANCE to { LiveAttendanceWidget() },
        WidgetKind.TODAY_SCHEDULE to { TodayScheduleWidget() },
        WidgetKind.QUICK_MARK to { QuickMarkWidget() },
        WidgetKind.WEEKLY_ATTENDANCE to { WeeklyAttendanceWidget() },
        WidgetKind.MONTHLY_ATTENDANCE to { MonthlyAttendanceWidget() },
        WidgetKind.STREAK to { StreakWidget() },
        WidgetKind.NEXT_CLASS to { NextClassCountdownWidget() },
        WidgetKind.DASHBOARD to { DashboardWidget() }
    )

    fun receiverClassFor(kind: WidgetKind): Class<*> = when (kind) {
        WidgetKind.LIVE_ATTENDANCE -> LiveAttendanceWidgetReceiver::class.java
        WidgetKind.TODAY_SCHEDULE -> TodayScheduleWidgetReceiver::class.java
        WidgetKind.QUICK_MARK -> QuickMarkWidgetReceiver::class.java
        WidgetKind.WEEKLY_ATTENDANCE -> WeeklyAttendanceWidgetReceiver::class.java
        WidgetKind.MONTHLY_ATTENDANCE -> MonthlyAttendanceWidgetReceiver::class.java
        WidgetKind.STREAK -> StreakWidgetReceiver::class.java
        WidgetKind.NEXT_CLASS -> NextClassCountdownWidgetReceiver::class.java
        WidgetKind.DASHBOARD -> DashboardWidgetReceiver::class.java
    }

    /** Non-blocking push safe to call from ViewModel mutations and Settings changes. */
    fun notifyDataChanged(context: Context) {
        val appContext = context.applicationContext
        WidgetDataProvider.invalidateCache(appContext)
        pushScope.launch {
            runCatching {
                refreshAllWidgetsNow(appContext, forceReload = true)
            }
        }
    }

    /** Immediately refreshes every active Glance widget instance and schedules the next boundary. */
    suspend fun refreshAllWidgetsNow(context: Context, forceReload: Boolean = true) {
        val appContext = context.applicationContext
        val snapshot = WidgetDataProvider.loadSnapshot(appContext, forceRefresh = forceReload)
        val manager = GlanceAppWidgetManager(appContext)

        allWidgetRegistry().forEach { (_, factory) ->
            val widget = factory()
            val ids = runCatching { manager.getGlanceIds(widget.javaClass) }.getOrDefault(emptyList())
            ids.forEach { glanceId ->
                runCatching {
                    updateAppWidgetState(appContext, glanceId) { prefs ->
                        prefs[KEY_WIDGET_REVISION] = (prefs[KEY_WIDGET_REVISION] ?: 0) + 1
                    }
                    widget.update(appContext, glanceId)
                }
            }
        }

        ensurePeriodicSync(appContext)
        scheduleNextBoundaryAlarm(appContext, snapshot.nextTransitionEpochMs)
    }

    /** Refreshes a single widget instance (used when per-instance settings change). */
    suspend fun refreshSingleWidget(context: Context, kind: WidgetKind, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull() ?: return
        val factory = allWidgetRegistry().firstOrNull { it.first == kind }?.second ?: return
        val widget = factory()
        updateAppWidgetState(appContext, glanceId) { prefs ->
            prefs[KEY_WIDGET_REVISION] = (prefs[KEY_WIDGET_REVISION] ?: 0) + 1
        }
        widget.update(appContext, glanceId)
    }

    fun ensurePeriodicSync(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun enqueueOneTimeSync(context: Context) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_ONETIME_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun scheduleNextBoundaryAlarm(context: Context, triggerAtEpochMs: Long?) {
        if (triggerAtEpochMs == null || triggerAtEpochMs <= System.currentTimeMillis() + 5_000L) return
        runCatching {
            val alarmManager = context.applicationContext.getSystemService(AlarmManager::class.java) ?: return
            val intent = Intent(context.applicationContext, WidgetUpdateReceiver::class.java).apply {
                action = ACTION_CLASS_BOUNDARY
            }
            val pi = PendingIntent.getBroadcast(
                context.applicationContext,
                BOUNDARY_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Inexact idle-safe alarm: zero exact-alarm permissions needed and battery friendly.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAtEpochMs, pi)
        }
    }

    fun listActiveInstances(context: Context): List<Pair<WidgetKind, Int>> {
        val manager = AppWidgetManager.getInstance(context.applicationContext)
        return buildList {
            WidgetKind.entries.forEach { kind ->
                val cn = ComponentName(context.applicationContext, receiverClassFor(kind))
                val ids = runCatching { manager.getAppWidgetIds(cn) }.getOrDefault(IntArray(0))
                ids.forEach { id -> add(kind to id) }
            }
        }
    }
}

/**
 * Zero-argument Glance ActionCallback triggered by Refresh buttons on widgets.
 * Enqueues a unique WorkManager sync instead of running blocking I/O on the UI thread.
 */
class WidgetRefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetDataProvider.invalidateCache(context)
        WidgetScheduler.enqueueOneTimeSync(context)
    }

    companion object {
        val KEY_WIDGET_KIND = ActionParameters.Key<String>("widget_kind")
    }
}

class WidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            WidgetScheduler.refreshAllWidgetsNow(applicationContext, forceReload = true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

/**
 * Listens for reboot, app update, local date/time/timezone changes, and scheduled
 * class-boundary triggers to keep widgets accurate even while the app is closed.
 */
class WidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            WidgetScheduler.ACTION_CLASS_BOUNDARY -> {
                WidgetDataProvider.invalidateCache(context)
                WidgetScheduler.ensurePeriodicSync(context)
                WidgetScheduler.enqueueOneTimeSync(context)
            }
        }
    }
}

/**
 * Safely invokes Android's widget pinning prompt when supported by the user's launcher.
 */
object WidgetPinHelper {
    fun isPinSupported(context: Context): Boolean = runCatching {
        AppWidgetManager.getInstance(context.applicationContext).isRequestPinAppWidgetSupported
    }.getOrDefault(false)

    fun requestPin(context: Context, kind: WidgetKind): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (!runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)) {
            return false
        }
        val provider = ComponentName(appContext, WidgetScheduler.receiverClassFor(kind))
        return runCatching {
            manager.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
    }
}
