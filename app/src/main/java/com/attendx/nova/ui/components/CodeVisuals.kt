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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.CodeEncodeResult
import com.attendx.nova.data.StudentCodeEncoder
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave

/**
 * Renders a standards-compliant, scannable ISO/IEC 18004 QR Code (UTF-8, ECC-M,
 * 4-module quiet zone) encoded via ZXing Core on a high-contrast white surface.
 */
@Composable
fun VisualQrCard(
    payload: String,
    caption: String,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier
) {
    val encoded = remember(payload) { StudentCodeEncoder.encodeQrCode(payload) }
    val inkColor = Color.Black

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (encoded) {
            is CodeEncodeResult.Success -> {
                val matrix = encoded.matrix
                Canvas(
                    modifier = Modifier
                        .size(size)
                        .semantics {
                            contentDescription = "Scannable QR code for $caption"
                        }
                ) {
                    val cellW = this.size.width / matrix.width.toFloat()
                    val cellH = this.size.height / matrix.height.toFloat()
                    for (y in 0 until matrix.height) {
                        for (x in 0 until matrix.width) {
                            if (matrix.isDark(x, y)) {
                                // Small 0.5px overlap prevents sub-pixel hairline gaps on fractional densities
                                drawRect(
                                    color = inkColor,
                                    topLeft = Offset(x * cellW, y * cellH),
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
                    color = inkColor,
                    textAlign = TextAlign.Center
                )
            }

            is CodeEncodeResult.Error -> {
                CodeErrorFallback(message = encoded.message, inkColor = inkColor)
            }
        }
    }
}

/**
 * Renders a standards-compliant, scannable Code 128 barcode (printable ASCII with
 * quiet zone) encoded via ZXing Core on a high-contrast white surface.
 */
@Composable
fun VisualBarcodeCard(
    code: String,
    modifier: Modifier = Modifier
) {
    val encoded = remember(code) { StudentCodeEncoder.encodeCode128(code) }
    val inkColor = Color.Black

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (encoded) {
            is CodeEncodeResult.Success -> {
                val matrix = encoded.matrix
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .semantics {
                                contentDescription = "Scannable Code 128 barcode for ${matrix.payload}"
                            }
                    ) {
                        val unitW = this.size.width / matrix.width.toFloat()
                        var x = 0
                        while (x < matrix.width) {
                            if (matrix.isDark(x, 0)) {
                                val start = x
                                while (x < matrix.width && matrix.isDark(x, 0)) x++
                                drawRect(
                                    color = inkColor,
                                    topLeft = Offset(start * unitW, 0f),
                                    size = Size((x - start) * unitW + 0.35f, this.size.height)
                                )
                            } else {
                                x++
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = matrix.payload,
                    style = MonoNumericStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp
                    ),
                    color = inkColor,
                    textAlign = TextAlign.Center
                )
            }

            is CodeEncodeResult.Error -> {
                CodeErrorFallback(message = encoded.message, inkColor = inkColor)
            }
        }
    }
}

@Composable
private fun CodeErrorFallback(message: String, inkColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = StatusLeave,
            modifier = Modifier.size(30.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = inkColor,
            textAlign = TextAlign.Center
        )
    }
}
