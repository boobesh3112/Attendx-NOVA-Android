package com.attendx.nova.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.attendx.nova.MainActivity
import java.time.LocalDate

/**
 * Secure, allowlisted deep-link builder and parser for home-screen widget taps.
 * All widget intents target `MainActivity` explicitly and pass validated route keys only.
 * The app always enforces PIN/biometric unlock before opening protected screens.
 */
object WidgetDeepLinks {
    const val SCHEME = "attendx"
    const val HOST = "widget"
    const val EXTRA_ROUTE = "attendx_widget_route"
    const val EXTRA_PERIOD_ID = "attendx_widget_period_id"
    const val EXTRA_DATE_ISO = "attendx_widget_date_iso"

    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,80}$")

    fun buildIntent(
        context: Context,
        route: WidgetDeepLinkRoute,
        periodId: String = "",
        dateIso: String = ""
    ): Intent {
        val safePeriod = sanitizePeriodId(periodId)
        val safeDate = sanitizeDateIso(dateIso)
        val uri = Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST)
            .appendPath(route.path)
            .apply {
                if (safePeriod.isNotEmpty()) appendQueryParameter("periodId", safePeriod)
                if (safeDate.isNotEmpty()) appendQueryParameter("dateIso", safeDate)
            }
            .build()

        return Intent(Intent.ACTION_VIEW, uri).apply {
            component = ComponentName(context, MainActivity::class.java)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ROUTE, route.path)
            if (safePeriod.isNotEmpty()) putExtra(EXTRA_PERIOD_ID, safePeriod)
            if (safeDate.isNotEmpty()) putExtra(EXTRA_DATE_ISO, safeDate)
        }
    }

    fun parseIntent(intent: Intent?): WidgetDeepLink? {
        if (intent == null) return null
        val uri = intent.data
        val routeFromUri = if (uri != null && uri.scheme == SCHEME && uri.host == HOST) {
            WidgetDeepLinkRoute.fromPath(uri.pathSegments.firstOrNull())
        } else null

        val route = routeFromUri ?: WidgetDeepLinkRoute.fromPath(intent.getStringExtra(EXTRA_ROUTE))
            ?: return null

        val rawPeriod = uri?.getQueryParameter("periodId") ?: intent.getStringExtra(EXTRA_PERIOD_ID)
        val rawDate = uri?.getQueryParameter("dateIso") ?: intent.getStringExtra(EXTRA_DATE_ISO)
        return WidgetDeepLink(
            route = route,
            periodId = sanitizePeriodId(rawPeriod),
            dateIso = sanitizeDateIso(rawDate)
        )
    }

    fun parseUriString(raw: String?): WidgetDeepLink? {
        if (raw.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        if (parsed.scheme != SCHEME || parsed.host != HOST) return null
        val route = WidgetDeepLinkRoute.fromPath(parsed.pathSegments.firstOrNull()) ?: return null
        return WidgetDeepLink(
            route = route,
            periodId = sanitizePeriodId(parsed.getQueryParameter("periodId")),
            dateIso = sanitizeDateIso(parsed.getQueryParameter("dateIso"))
        )
    }

    fun clearIntentExtras(intent: Intent?) {
        if (intent == null) return
        intent.removeExtra(EXTRA_ROUTE)
        intent.removeExtra(EXTRA_PERIOD_ID)
        intent.removeExtra(EXTRA_DATE_ISO)
        intent.data = null
    }

    fun sanitizePeriodId(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isNotEmpty() && SAFE_ID_REGEX.matches(trimmed)) trimmed else ""
    }

    fun sanitizeDateIso(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return runCatching { LocalDate.parse(trimmed).toString() }.getOrDefault("")
    }
}
