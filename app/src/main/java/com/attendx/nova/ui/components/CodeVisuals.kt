package com.attendx.nova.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.ui.theme.MonoNumericStyle

/**
 * Deterministic visual QR-style matrix generated from a student's ID payload.
 * Intended as a crisp visual ID card graphic; not a cryptographic credential.
 */
@Composable
fun VisualQrCard(
    payload: String,
    caption: String,
    size: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val grid = remember(payload) { buildQrGrid(payload, 21) }
    val inkColor = Color(0xFF11072A)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val modules = grid.size
            val cellW = this.size.width / modules
            val cellH = this.size.height / modules
            for (r in 0 until modules) {
                for (c in 0 until modules) {
                    if (grid[r][c]) {
                        drawRect(
                            color = inkColor,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = caption,
            style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = inkColor
        )
    }
}

/**
 * Deterministic high-contrast barcode graphic generated from a roll/registration number.
 */
@Composable
fun VisualBarcodeCard(
    code: String,
    modifier: Modifier = Modifier
) {
    val bars = remember(code) { buildBarcodeWidths(code) }
    val inkColor = Color(0xFF11072A)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val totalUnits = bars.sum().toFloat().coerceAtLeast(1f)
                val unitW = size.width / totalUnits
                var x = 0f
                bars.forEachIndexed { idx, units ->
                    val w = units * unitW
                    if (idx % 2 == 0) {
                        drawRect(
                            color = inkColor,
                            topLeft = Offset(x, 0f),
                            size = Size(w, size.height)
                        )
                    }
                    x += w
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = code.ifBlank { "UNASSIGNED" },
            style = MonoNumericStyle.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            ),
            color = inkColor
        )
    }
}

private fun buildQrGrid(payload: String, modules: Int): Array<BooleanArray> {
    val grid = Array(modules) { BooleanArray(modules) }

    fun drawFinder(startR: Int, startC: Int) {
        for (r in 0..6) {
            for (c in 0..6) {
                val border = r == 0 || r == 6 || c == 0 || c == 6
                val center = r in 2..4 && c in 2..4
                grid[startR + r][startC + c] = border || center
            }
        }
    }

    drawFinder(0, 0)
    drawFinder(0, modules - 7)
    drawFinder(modules - 7, 0)

    // Timing patterns
    for (i in 8 until modules - 8) {
        grid[6][i] = i % 2 == 0
        grid[i][6] = i % 2 == 0
    }

    // Deterministic data fill using payload hash stream
    var hash = payload.fold(0x811c9dc5.toInt()) { acc, ch ->
        (acc xor ch.code) * 0x01000193
    }
    for (r in 0 until modules) {
        for (c in 0 until modules) {
            val inFinderTopLeft = r < 8 && c < 8
            val inFinderTopRight = r < 8 && c >= modules - 8
            val inFinderBottomLeft = r >= modules - 8 && c < 8
            val onTiming = r == 6 || c == 6
            if (!inFinderTopLeft && !inFinderTopRight && !inFinderBottomLeft && !onTiming) {
                hash = hash xor (hash shl 13)
                hash = hash xor (hash ushr 17)
                hash = hash xor (hash shl 5)
                grid[r][c] = (hash and 1) == 1
            }
        }
    }
    return grid
}

private fun buildBarcodeWidths(code: String): List<Int> {
    val seedText = code.ifBlank { "ATTENDX" }
    val widths = mutableListOf(2, 1, 1, 2, 1, 1) // start guard
    seedText.forEach { ch ->
        val v = ch.code
        widths.add(((v) % 3) + 1)
        widths.add(((v / 3) % 2) + 1)
        widths.add(((v / 5) % 3) + 1)
        widths.add(((v / 7) % 2) + 1)
    }
    widths.addAll(listOf(2, 1, 1, 1, 2)) // stop guard
    return widths
}
