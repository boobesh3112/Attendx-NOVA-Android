package com.attendx.nova.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.DashPathEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.attendx.nova.R
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Memory-safe offscreen Canvas renderers for Glance home-screen widgets.
 * All bitmaps are sized strictly to the widget's target dp dimensions (capped well below
 * RemoteViews memory limits) and created once before `provideContent` so they are shared
 * across all responsive size buckets.
 */
object WidgetChartBitmaps {

    private fun dpToPx(context: Context, dp: Float): Int =
        (dp * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(16)

    private fun resolveDisplayTypeface(context: Context): Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
    }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private fun resolveLabelTypeface(context: Context): Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.instrument_sans)
    }.getOrNull() ?: Typeface.DEFAULT

    /**
     * Renders a crisp circular attendance ring with subtle gradient sweep and centered percentage.
     * Passing `maskCenter = true` hides the percentage label when privacy mode is active.
     */
    fun renderAttendanceRing(
        context: Context,
        percentage: Float?,
        threshold: Int,
        palette: WidgetPalette,
        sizeDp: Float = 84f,
        showCenterText: Boolean = true,
        centerLabelOverride: String? = null
    ): Bitmap {
        val px = dpToPx(context, sizeDp).coerceAtMost(260)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val stroke = (px * 0.105f).coerceAtLeast(6f)
        val inset = stroke * 0.72f
        val rect = RectF(inset, inset, px - inset, px - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = palette.trackArgb
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawOval(rect, trackPaint)

        val clamped = ((percentage ?: 0f) / 100f).coerceIn(0f, 1f)
        if (percentage != null && clamped > 0f) {
            val statusColor = palette.statusColor(percentage, threshold).toArgb()
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                shader = if (percentage >= threshold) {
                    SweepGradient(
                        px / 2f,
                        px / 2f,
                        intArrayOf(palette.accent.toArgb(), palette.cyan.toArgb(), palette.green.toArgb(), palette.accent.toArgb()),
                        floatArrayOf(0f, 0.45f, 0.85f, 1f)
                    )
                } else {
                    LinearGradient(0f, 0f, px.toFloat(), px.toFloat(), statusColor, palette.pink.toArgb(), Shader.TileMode.CLAMP)
                }
            }
            canvas.save()
            canvas.rotate(-90f, px / 2f, px / 2f)
            canvas.drawArc(rect, 0f, (clamped * 360f).coerceAtLeast(6f), false, arcPaint)
            canvas.restore()
        }

        if (showCenterText) {
            val text = centerLabelOverride ?: WidgetSnapshotBuilder.formatPercent(percentage)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary.toArgb()
                typeface = resolveDisplayTypeface(context)
                textAlign = Paint.Align.CENTER
                textSize = when {
                    text.length >= 4 -> px * 0.22f
                    text.length == 3 -> px * 0.25f
                    else -> px * 0.28f
                }
                isFakeBoldText = true
            }
            val y = px / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(text, px / 2f, y, textPaint)
        }

        return bitmap
    }

    /**
     * Renders a crisp 7-day weekly bar chart with distinct no-data slots vs 0% vs filled bars.
     */
    fun renderWeeklyBarChart(
        context: Context,
        days: List<WidgetDayBar>,
        threshold: Int,
        palette: WidgetPalette,
        widthDp: Float = 220f,
        heightDp: Float = 86f
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtMost(560)
        val h = dpToPx(context, heightDp).coerceAtMost(240)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val count = days.size.coerceAtLeast(1)
        val labelSpace = h * 0.26f
        val topPad = h * 0.14f
        val chartBottom = h - labelSpace
        val chartHeight = (chartBottom - topPad).coerceAtLeast(12f)

        // Subtle dashed goal threshold line
        val goalY = chartBottom - chartHeight * (threshold / 100f).coerceIn(0f, 1f)
        val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderArgb
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        canvas.drawLine(0f, goalY, w.toFloat(), goalY, goalPaint)

        val slotW = w.toFloat() / count
        val barW = min(slotW * 0.56f, w * 0.11f)
        val corner = barW / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.trackArgb
            style = Paint.Style.FILL
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary.toArgb()
            typeface = resolveLabelTypeface(context)
            textAlign = Paint.Align.CENTER
            textSize = (h * 0.155f).coerceIn(14f, 26f)
        }
        val todayLabelPaint = Paint(labelPaint).apply {
            color = palette.accent.toArgb()
            isFakeBoldText = true
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary.toArgb()
            typeface = resolveLabelTypeface(context)
            textAlign = Paint.Align.CENTER
            textSize = (h * 0.125f).coerceIn(12f, 22f)
        }

        days.forEachIndexed { idx, day ->
            val cx = slotW * idx + slotW / 2f
            val left = cx - barW / 2f
            val right = cx + barW / 2f
            canvas.drawRoundRect(RectF(left, topPad, right, chartBottom), corner, corner, trackPaint)

            val pct = day.percentage
            if (pct != null) {
                val fillH = (chartHeight * (pct / 100f).coerceIn(0f, 1f)).coerceAtLeast(barW * 0.45f)
                val top = (chartBottom - fillH).coerceAtLeast(topPad)
                val topColor = when {
                    pct >= threshold -> palette.cyan.toArgb()
                    pct >= (threshold - 15).coerceAtLeast(40) -> palette.amber.toArgb()
                    else -> palette.red.toArgb()
                }
                val bottomColor = when {
                    pct >= threshold -> palette.accent.toArgb()
                    pct >= (threshold - 15).coerceAtLeast(40) -> palette.amber.toArgb()
                    else -> palette.pink.toArgb()
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, top, 0f, chartBottom, topColor, bottomColor, Shader.TileMode.CLAMP)
                }
                canvas.drawRoundRect(RectF(left, top, right, chartBottom), corner, corner, fillPaint)
                if (w >= 260) {
                    val vLabel = "${pct.roundToInt()}"
                    canvas.drawText(vLabel, cx, (top - 5f).coerceAtLeast(valuePaint.textSize), valuePaint)
                }
            }

            val lp = if (day.isToday) todayLabelPaint else labelPaint
            canvas.drawText(day.label, cx, h - labelSpace * 0.25f, lp)
        }

        return bitmap
    }

    /**
     * Renders monthly week-breakdown bars (W1..W5) with a trend accent line overlay.
     */
    fun renderMonthlyWeekChart(
        context: Context,
        weeks: List<WidgetWeekBar>,
        threshold: Int,
        palette: WidgetPalette,
        widthDp: Float = 220f,
        heightDp: Float = 80f
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtMost(560)
        val h = dpToPx(context, heightDp).coerceAtMost(220)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val count = weeks.size.coerceAtLeast(1)
        val labelSpace = h * 0.28f
        val topPad = h * 0.14f
        val chartBottom = h - labelSpace
        val chartHeight = (chartBottom - topPad).coerceAtLeast(12f)
        val slotW = w.toFloat() / count
        val barW = min(slotW * 0.52f, w * 0.15f)
        val corner = (barW * 0.35f).coerceAtLeast(4f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.trackArgb }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary.toArgb()
            typeface = resolveLabelTypeface(context)
            textAlign = Paint.Align.CENTER
            textSize = (h * 0.16f).coerceIn(14f, 25f)
        }
        val goalY = chartBottom - chartHeight * (threshold / 100f).coerceIn(0f, 1f)
        val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.green.copy(alpha = 0.55f).toArgb()
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        canvas.drawLine(0f, goalY, w.toFloat(), goalY, goalPaint)

        val trendPoints = mutableListOf<Pair<Float, Float>>()
        weeks.forEachIndexed { idx, wk ->
            val cx = slotW * idx + slotW / 2f
            canvas.drawRoundRect(RectF(cx - barW / 2f, topPad, cx + barW / 2f, chartBottom), corner, corner, trackPaint)
            val pct = wk.percentage
            if (pct != null) {
                val fillH = (chartHeight * (pct / 100f).coerceIn(0f, 1f)).coerceAtLeast(corner * 2)
                val top = (chartBottom - fillH).coerceAtLeast(topPad)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, top, 0f, chartBottom,
                        palette.pink.toArgb(),
                        palette.accentDeep.toArgb(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(RectF(cx - barW / 2f, top, cx + barW / 2f, chartBottom), corner, corner, paint)
                trendPoints += cx to top
            }
            canvas.drawText(wk.label, cx, h - labelSpace * 0.25f, labelPaint)
        }

        if (trendPoints.size >= 2) {
            val linePath = Path().apply {
                moveTo(trendPoints.first().first, trendPoints.first().second)
                for (i in 1 until trendPoints.size) {
                    lineTo(trendPoints[i].first, trendPoints[i].second)
                }
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.cyan.toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(linePath, linePaint)
        }

        return bitmap
    }

    /**
     * Renders a sleek rounded gradient linear progress bar for class / goal progress.
     */
    fun renderProgressBar(
        context: Context,
        progress: Float,
        startColor: Int,
        endColor: Int,
        trackColor: Int,
        widthDp: Float = 200f,
        heightDp: Float = 7f
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtMost(560)
        val h = dpToPx(context, heightDp).coerceIn(8, 28)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val r = h / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, trackPaint)

        val p = progress.coerceIn(0f, 1f)
        if (p > 0f) {
            val fillW = (w * p).coerceAtLeast(h.toFloat())
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, fillW, 0f, startColor, endColor, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(RectF(0f, 0f, fillW, h.toFloat()), r, r, fillPaint)
        }
        return bitmap
    }

    /**
     * Renders the green outlined circle-and-check badge matching the in-app Classes Ended card.
     */
    fun renderClassesEndedBadge(
        context: Context,
        greenArgb: Int,
        sizeDp: Float = 52f
    ): Bitmap {
        val px = dpToPx(context, sizeDp).coerceAtMost(180)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = (px * 0.085f).coerceAtLeast(4f)
        val inset = stroke
        val rect = RectF(inset, inset, px - inset, px - inset)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = greenArgb
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawOval(rect, ringPaint)

        val checkPath = Path().apply {
            moveTo(px * 0.30f, px * 0.51f)
            lineTo(px * 0.44f, px * 0.65f)
            lineTo(px * 0.71f, px * 0.37f)
        }
        val checkPaint = Paint(ringPaint).apply {
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(checkPath, checkPaint)
        return bitmap
    }
}
