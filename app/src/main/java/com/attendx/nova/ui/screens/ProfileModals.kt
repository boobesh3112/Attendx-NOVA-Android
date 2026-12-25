package com.attendx.nova.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendx.nova.data.ProfilePhotoCropMath
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Circular avatar crop modal with pinch/drag gestures AND accessible zoom slider.
 * Output crop coordinates match ProfilePhotoCropMath so preview matches saved PNG.
 */
@Composable
fun PhotoCropModal(
    sourceBitmap: Bitmap,
    onCancel: () -> Unit,
    onConfirmCrop: (zoom: Float, offsetXNorm: Float, offsetYNorm: Float) -> Unit
) {
    val ext = LocalAttendXColors.current
    var zoom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = ext.glassSurfaceElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, ext.glassBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Crop Profile Photo", style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel crop", tint = ext.textPrimary)
                    }
                }
                Text(
                    "Drag to reposition and pinch or slide to zoom. Saved locally on this device only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0A0614))
                        .pointerInput(sourceBitmap) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                zoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                val panScale = 0.004f / zoom.coerceAtLeast(1f)
                                offsetX = (offsetX - pan.x * panScale).coerceIn(-1f, 1f)
                                offsetY = (offsetY - pan.y * panScale).coerceIn(-1f, 1f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val rect = ProfilePhotoCropMath.computeSquareCropRect(
                            imageWidth = sourceBitmap.width,
                            imageHeight = sourceBitmap.height,
                            zoom = zoom,
                            offsetXNorm = offsetX,
                            offsetYNorm = offsetY
                        )
                        drawImage(
                            image = imageBitmap,
                            srcOffset = IntOffset(rect.left, rect.top),
                            srcSize = IntSize(rect.size, rect.size),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        )

                        // Dark scrim outside circular crop preview
                        val circlePath = Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    left = size.width * 0.06f,
                                    top = size.height * 0.06f,
                                    right = size.width * 0.94f,
                                    bottom = size.height * 0.94f
                                )
                            )
                        }
                        clipPath(circlePath, clipOp = ClipOp.Difference) {
                            drawRect(Color.Black.copy(alpha = 0.58f))
                        }
                        drawPath(
                            path = circlePath,
                            color = ext.accent,
                            style = Stroke(width = 4f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..4f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_crop_zoom_slider")
                    )
                    Text(
                        text = "%.1fx".format(zoom),
                        style = MonoNumericStyle.copy(fontSize = 12.sp),
                        color = ext.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("photo_crop_cancel")
                    ) { Text("Cancel") }
                    Button(
                        onClick = { onConfirmCrop(zoom, offsetX, offsetY) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("photo_crop_save")
                    ) { Text("Save Photo") }
                }
            }
        }
    }
}

/**
 * Dedicated Academic Year modal allowing start year selection, configurable course duration
 * (2 / 3 / 4 / 5 years), and manual override of either year without touching study year.
 */
@Composable
fun AcademicYearModal(
    initialStartYear: Int,
    initialEndYear: Int,
    onDismiss: () -> Unit,
    onConfirm: (startYear: Int, endYear: Int) -> Unit
) {
    val ext = LocalAttendXColors.current
    val currentYear = remember { LocalDate.now().year }
    var startYear by remember(initialStartYear) {
        mutableIntStateOf(if (initialStartYear in 1990..2100) initialStartYear else currentYear)
    }
    var selectedDuration by remember(initialStartYear, initialEndYear) {
        val diff = if (initialEndYear > initialStartYear && initialStartYear > 0) initialEndYear - initialStartYear else 4
        mutableIntStateOf(diff.takeIf { it in listOf(2, 3, 4, 5) } ?: 0)
    }
    var endYear by remember(initialStartYear, initialEndYear) {
        mutableIntStateOf(
            if (initialEndYear > initialStartYear && initialStartYear > 0) initialEndYear
            else ProfileValidation.suggestEndYear(startYear, 4)
        )
    }

    val error = ProfileValidation.validateAcademicYearRange(startYear, endYear)
    val preview = ProfileValidation.formatAcademicYearRange(startYear, endYear).ifBlank { "Invalid range" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = ext.glassSurfaceElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, ext.glassBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ext.accent)
                        Text("Academic Year", style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close academic year picker", tint = ext.textPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ext.accent.copy(alpha = 0.14f))
                        .border(1.dp, ext.accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SELECTED BATCH RANGE", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preview,
                            style = MonoNumericStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = if (error == null) ext.textPrimary else StatusAbsent
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Course Duration Preset", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(2, 3, 4, 5).forEach { yrs ->
                            val selected = selectedDuration == yrs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) ext.accentContainer else ext.subtleFill)
                                    .border(1.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedDuration = yrs
                                        endYear = ProfileValidation.suggestEndYear(startYear, yrs)
                                    }
                                    .testTag("academic_duration_${yrs}y"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${yrs} yr",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else ext.textPrimary
                                )
                            }
                        }
                    }
                }

                YearStepperRow(
                    label = "Start Year",
                    year = startYear,
                    onDecrement = {
                        startYear = (startYear - 1).coerceAtLeast(1990)
                        if (selectedDuration > 0) endYear = ProfileValidation.suggestEndYear(startYear, selectedDuration)
                    },
                    onIncrement = {
                        startYear = (startYear + 1).coerceAtMost(2100)
                        if (selectedDuration > 0) endYear = ProfileValidation.suggestEndYear(startYear, selectedDuration)
                    }
                )

                YearStepperRow(
                    label = "End Year (manual override)",
                    year = endYear,
                    onDecrement = {
                        selectedDuration = 0
                        endYear = (endYear - 1).coerceAtLeast(1991)
                    },
                    onIncrement = {
                        selectedDuration = 0
                        endYear = (endYear + 1).coerceAtMost(2110)
                    }
                )

                if (error != null) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                }

                Text(
                    "Note: Changing the academic batch range does not overwrite your current study year (1st–4th Year).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = { if (error == null) onConfirm(startYear, endYear) },
                        enabled = error == null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("academic_year_apply")
                    ) { Text("Apply") }
                }
            }
        }
    }
}

@Composable
private fun YearStepperRow(
    label: String,
    year: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ext.backgroundBottom.copy(alpha = 0.55f))
            .border(1.dp, ext.glassBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ext.subtleFill)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", tint = ext.textPrimary)
            }
            Text(
                text = year.toString(),
                style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = ext.textPrimary,
                modifier = Modifier.width(56.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ext.subtleFill)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = ext.textPrimary)
            }
        }
    }
}
