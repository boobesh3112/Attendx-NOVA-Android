package com.attendx.nova.data

import com.attendx.nova.model.Student
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

data class EncodedCodeMatrix(
    val format: BarcodeFormat,
    val payload: String,
    val width: Int,
    val height: Int,
    val modules: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * width + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncodedCodeMatrix) return false
        return format == other.format &&
            payload == other.payload &&
            width == other.width &&
            height == other.height &&
            modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = format.hashCode()
        result = 31 * result + payload.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

sealed interface CodeEncodeResult {
    data class Success(val matrix: EncodedCodeMatrix) : CodeEncodeResult
    data class Error(val message: String) : CodeEncodeResult
}

/**
 * Pure-JVM, standards-compliant QR Code (ISO/IEC 18004) and Code 128 barcode encoder
 * powered by ZXing Core. Generates minimal non-PII payloads for student ID lookup.
 */
object StudentCodeEncoder {

    const val MAX_QR_CHARS = 512
    const val MAX_BARCODE_CHARS = 48
    const val QR_QUIET_ZONE_MODULES = 4
    const val BARCODE_QUIET_ZONE_MODULES = 10

    /**
     * Minimal non-PII QR payload: omits name, phone, email, gender, and accommodation.
     * Uses rollNumber and/or registerNumber when present; falls back to internal student ID.
     */
    fun buildMinimalQrPayload(student: Student): String {
        val parts = listOf(student.rollNumber.trim(), student.registerNumber.trim())
            .filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) parts.joinToString("|") else student.id.trim()
    }

    /**
     * Minimal Code 128 identifier: prefers registerNumber (matching Stitch reference),
     * then rollNumber, then internal student ID.
     */
    fun buildBarcodePayload(student: Student): String =
        student.registerNumber.trim()
            .ifBlank { student.rollNumber.trim() }
            .ifBlank { student.id.trim() }

    /**
     * Encodes a UTF-8 QR code with Error Correction Level M and a 4-module quiet zone.
     * Passing size = 0 lets ZXing emit the exact 1:1 module matrix without resampling distortion.
     */
    fun encodeQrCode(rawPayload: String): CodeEncodeResult {
        val payload = rawPayload.trim()
        if (payload.isEmpty()) {
            return CodeEncodeResult.Error("No student ID is available to encode as a QR code.")
        }
        if (payload.length > MAX_QR_CHARS) {
            return CodeEncodeResult.Error("QR payload exceeds $MAX_QR_CHARS characters; shorten ID to keep it scannable.")
        }
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to QR_QUIET_ZONE_MODULES
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
            CodeEncodeResult.Success(matrix.toEncodedMatrix(BarcodeFormat.QR_CODE, payload))
        } catch (e: Exception) {
            CodeEncodeResult.Error("Unable to generate QR code: ${e.message ?: "unsupported input"}")
        }
    }

    /**
     * Encodes a Code 128 barcode for printable ASCII characters (0x20..0x7E) with quiet zone.
     * Rejects non-ASCII Unicode and control characters honestly instead of silently mangling them.
     */
    fun encodeCode128(rawCode: String): CodeEncodeResult {
        val code = rawCode.trim()
        if (code.isEmpty()) {
            return CodeEncodeResult.Error("No roll or registration number is available for a barcode.")
        }
        if (code.length > MAX_BARCODE_CHARS) {
            return CodeEncodeResult.Error("Barcode exceeds $MAX_BARCODE_CHARS characters; use the QR Code tab instead.")
        }
        val hasUnsupportedChar = code.any { it.code !in 0x20..0x7E }
        if (hasUnsupportedChar) {
            return CodeEncodeResult.Error(
                "Code 128 supports printable ASCII characters only. Use the QR Code tab for Unicode IDs."
            )
        }
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to BARCODE_QUIET_ZONE_MODULES
            )
            val matrix = Code128Writer().encode(code, BarcodeFormat.CODE_128, 0, 1, hints)
            CodeEncodeResult.Success(matrix.toEncodedMatrix(BarcodeFormat.CODE_128, code))
        } catch (e: Exception) {
            CodeEncodeResult.Error("Unable to generate Code 128 barcode: ${e.message ?: "unsupported input"}")
        }
    }

    private fun BitMatrix.toEncodedMatrix(format: BarcodeFormat, payload: String): EncodedCodeMatrix {
        val arr = BooleanArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                arr[rowOffset + x] = get(x, y)
            }
        }
        return EncodedCodeMatrix(
            format = format,
            payload = payload,
            width = width,
            height = height,
            modules = arr
        )
    }
}
