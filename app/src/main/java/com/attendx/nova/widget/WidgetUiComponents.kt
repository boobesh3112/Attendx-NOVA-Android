package com.attendx.nova.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.attendx.nova.R

internal data class WidgetRenderContext(
    val snapshot: WidgetDataSnapshot,
    val settings: WidgetGlobalSettings,
    val palette: WidgetPalette,
    val isLockedMasked: Boolean
)

internal fun loadWidgetRenderContext(context: Context, glanceId: GlanceId): WidgetRenderContext {
    val appWidgetId = runCatching {
        GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
    }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
    val prefsStore = WidgetPreferencesStore(context)
    val settings = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        prefsStore.resolveEffectiveSettings(appWidgetId)
    } else {
        prefsStore.loadGlobalSettings()
    }
    val snapshot = WidgetDataProvider.loadSnapshot(context, forceRefresh = false)
    val effectiveTheme = settings.themeMode.resolve(snapshot.appThemeMode)
    val palette = WidgetPalette.forTheme(effectiveTheme)
    val masked = snapshot.shouldMaskForLock(settings)
    return WidgetRenderContext(snapshot, settings, palette, masked)
}

internal fun fallbackCompositionErrorViews(context: Context, appWidgetId: Int, label: String) {
    val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
        setTextViewText(android.R.id.text1, "$label — tap to open AttendX Nova")
    }
    runCatching { AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback) }
}

@Composable
internal fun WidgetShell(
    context: Context,
    palette: WidgetPalette,
    route: WidgetDeepLinkRoute,
    periodId: String = "",
    dateIso: String = "",
    paddingDp: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val intent = WidgetDeepLinks.buildIntent(context, route, periodId, dateIso)
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(palette.bgDrawableRes))
            .clickable(actionStartActivity(intent))
            .padding(paddingDp)
    ) {
        content()
    }
}

@Composable
internal fun WidgetHeaderRow(
    context: Context,
    title: String,
    kind: WidgetKind,
    palette: WidgetPalette,
    trailingText: String? = null,
    showRefresh: Boolean = true
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 9.sp
                ),
                maxLines = 1
            )
            Spacer(GlanceModifier.width(6.dp))
        }
        if (showRefresh) {
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .cornerRadius(13.dp)
                    .clickable(
                        actionRunCallback<WidgetRefreshAction>(
                            actionParametersOf(WidgetRefreshAction.KEY_WIDGET_KIND to kind.id)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Refresh ${kind.title}",
                    colorFilter = ColorFilter.tint(ColorProvider(palette.textSecondary)),
                    modifier = GlanceModifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
internal fun WidgetStatusChip(
    label: String,
    color: Color,
    palette: WidgetPalette
) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(10.dp)
            .background(ColorProvider(color.copy(alpha = 0.22f)))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(color),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetStatBox(
    label: String,
    value: String,
    valueColor: Color,
    palette: WidgetPalette,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(ImageProvider(palette.surfaceDrawableRes))
            .padding(horizontal = 7.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = TextStyle(
                color = ColorProvider(valueColor),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(palette.textSecondary),
                fontSize = 9.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetLockedPlaceholder(
    title: String,
    tier: WidgetSizeTier,
    palette: WidgetPalette
) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_lock),
            contentDescription = "App locked — tap to unlock",
            colorFilter = ColorFilter.tint(ColorProvider(palette.accent)),
            modifier = GlanceModifier.size(if (tier == WidgetSizeTier.SMALL_1X1) 20.dp else 26.dp)
        )
        if (tier != WidgetSizeTier.SMALL_1X1) {
            Spacer(GlanceModifier.height(6.dp))
            Text(
                text = title,
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
            Text(
                text = "Tap to unlock AttendX Nova",
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                ),
                maxLines = 2
            )
        }
    }
}

@Composable
internal fun WidgetQuickActionChip(
    context: Context,
    label: String,
    iconRes: Int,
    route: WidgetDeepLinkRoute,
    palette: WidgetPalette,
    periodId: String = "",
    dateIso: String = "",
    tint: Color = palette.accent,
    modifier: GlanceModifier = GlanceModifier
) {
    val intent = WidgetDeepLinks.buildIntent(context, route, periodId, dateIso)
    Column(
        modifier = modifier
            .background(ImageProvider(palette.surfaceDrawableRes))
            .clickable(actionStartActivity(intent))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(ColorProvider(tint)),
            modifier = GlanceModifier.size(16.dp)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
