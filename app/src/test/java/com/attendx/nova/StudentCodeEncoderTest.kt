package com.attendx.nova

import com.attendx.nova.data.CodeEncodeResult
import com.attendx.nova.data.EncodedCodeMatrix
import com.attendx.nova.data.StudentCodeEncoder
import com.attendx.nova.model.Student
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.Code128Reader
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentCodeEncoderTest {

    /**
     * Converts the exact BooleanArray module matrix passed to Compose Canvas into a
     * high-contrast luminance bitmap (scaled up so ZXing's independent readers scan cleanly).
     */
    private class ScaledMatrixLuminanceSource(
        private val matrix: EncodedCodeMatrix,
        private val scaleX: Int,
        private val scaleY: Int
    ) : LuminanceSource(matrix.width * scaleX, matrix.height * scaleY) {

        private val data: ByteArray = ByteArray(width * height).also { buf ->
            for (y in 0 until height) {
                val srcY = y / scaleY
                val rowOff = y * width
                for (x in 0 until width) {
                    val srcX = x / scaleX
                    buf[rowOff + x] = if (matrix.isDark(srcX, srcY)) 0.toByte() else 255.toByte()
                }
            }
        }

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row == null || row.size < width) ByteArray(width) else row
            System.arraycopy(data, y * width, out, 0, width)
            return out
        }

        override fun getMatrix(): ByteArray = data
    }

    private fun decodeQr(matrix: EncodedCodeMatrix): String {
        val source = ScaledMatrixLuminanceSource(matrix, scaleX = 6, scaleY = 6)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.CHARACTER_SET to "UTF-8")
        return QRCodeReader().decode(bitmap, hints).text
    }

    private fun decodeCode128(matrix: EncodedCodeMatrix): String {
        val source = ScaledMatrixLuminanceSource(matrix, scaleX = 3, scaleY = 48)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        return Code128Reader().decode(bitmap).text
    }

    @Test
    fun minimalPayloads_excludePersonalContactFields() {
        val student = Student(
            id = "uuid-internal-99",
            name = "Priya M",
            rollNumber = "25AD008",
            registerNumber = "711725AD008",
            phone = "+91 98401 00108",
            email = "priya.m@campus.edu",
            gender = "Female",
            accommodation = "Hosteller"
        )
        val qrPayload = StudentCodeEncoder.buildMinimalQrPayload(student)
        assertEquals("25AD008|711725AD008", qrPayload)
        assertFalse(qrPayload.contains(student.name))
        assertFalse(qrPayload.contains(student.phone))
        assertFalse(qrPayload.contains(student.email))
        assertFalse(qrPayload.contains(student.gender))
        assertFalse(qrPayload.contains(student.accommodation))

        val barcodePayload = StudentCodeEncoder.buildBarcodePayload(student)
        assertEquals("711725AD008", barcodePayload)

        val fallbackOnlyRoll = student.copy(registerNumber = "   ")
        assertEquals("25AD008", StudentCodeEncoder.buildMinimalQrPayload(fallbackOnlyRoll))
        assertEquals("25AD008", StudentCodeEncoder.buildBarcodePayload(fallbackOnlyRoll))

        val fallbackOnlyId = student.copy(rollNumber = "", registerNumber = "")
        assertEquals("uuid-internal-99", StudentCodeEncoder.buildMinimalQrPayload(fallbackOnlyId))
        assertEquals("uuid-internal-99", StudentCodeEncoder.buildBarcodePayload(fallbackOnlyId))
    }

    @Test
    fun qrCode_roundTripsAsciiSpecialAndUnicodeAndHasQuietZone() {
        val payloads = listOf(
            "25AD003",
            "25AD003|711725AD003",
            "25AD003|José María-01",
            "25AD003|தமிழ்",
            "25AD003|学生-01",
            "ID-" + "A".repeat(180)
        )
        for (payload in payloads) {
            val result = StudentCodeEncoder.encodeQrCode(payload)
            assertTrue("Expected QR success for '$payload'", result is CodeEncodeResult.Success)
            val matrix = (result as CodeEncodeResult.Success).matrix

            // Verify 4-module white quiet zone on all four borders
            val q = StudentCodeEncoder.QR_QUIET_ZONE_MODULES
            for (x in 0 until matrix.width) {
                for (y in 0 until q) {
                    assertFalse("Top quiet zone must be light", matrix.isDark(x, y))
                    assertFalse("Bottom quiet zone must be light", matrix.isDark(x, matrix.height - 1 - y))
                }
            }
            for (y in 0 until matrix.height) {
                for (x in 0 until q) {
                    assertFalse("Left quiet zone must be light", matrix.isDark(x, y))
                    assertFalse("Right quiet zone must be light", matrix.isDark(matrix.width - 1 - x, y))
                }
            }

            assertEquals(payload, decodeQr(matrix))
        }
    }

    @Test
    fun qrCode_rejectsEmptyAndOversizedPayloads() {
        assertTrue(StudentCodeEncoder.encodeQrCode("") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeQrCode("    ") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeQrCode("X".repeat(StudentCodeEncoder.MAX_QR_CHARS + 1)) is CodeEncodeResult.Error)
    }

    @Test
    fun code128_roundTripsAsciiAndHasQuietZone() {
        val codes = listOf(
            "711725AD003",
            "25AD001",
            "CS-2026/042",
            "A_1234567890"
        )
        for (code in codes) {
            val result = StudentCodeEncoder.encodeCode128(code)
            assertTrue("Expected Code 128 success for '$code'", result is CodeEncodeResult.Success)
            val matrix = (result as CodeEncodeResult.Success).matrix

            // Verify leading and trailing light quiet zone modules
            assertFalse("Left quiet zone must be light", matrix.isDark(0, 0))
            assertFalse("Right quiet zone must be light", matrix.isDark(matrix.width - 1, 0))

            assertEquals(code, decodeCode128(matrix))
        }
    }

    @Test
    fun code128_rejectsEmptyUnicodeControlCharsAndOversized() {
        assertTrue(StudentCodeEncoder.encodeCode128("") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeCode128("   ") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeCode128("25AD003|தமிழ்") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeCode128("25AD003\nNEW") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeCode128("25AD003\tTAB") is CodeEncodeResult.Error)
        assertTrue(StudentCodeEncoder.encodeCode128("1".repeat(StudentCodeEncoder.MAX_BARCODE_CHARS + 1)) is CodeEncodeResult.Error)
    }
}
