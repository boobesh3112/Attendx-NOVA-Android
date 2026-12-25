package com.attendx.nova.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-JVM crop geometry helper calculating a valid square source rectangle
 * given image dimensions, user zoom (>= 1f), and normalized pan offsets (-1f..1f).
 */
data class CropRect(val left: Int, val top: Int, val size: Int)

object ProfilePhotoCropMath {
    fun computeSquareCropRect(
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        offsetXNorm: Float,
        offsetYNorm: Float
    ): CropRect {
        require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive." }
        val safeZoom = zoom.coerceIn(1f, 4f)
        val baseSquare = min(imageWidth, imageHeight).toFloat()
        val cropSize = (baseSquare / safeZoom).coerceIn(1f, baseSquare)
        val maxShiftX = (imageWidth - cropSize) / 2f
        val maxShiftY = (imageHeight - cropSize) / 2f
        val cx = (imageWidth / 2f) + offsetXNorm.coerceIn(-1f, 1f) * maxShiftX
        val cy = (imageHeight / 2f) + offsetYNorm.coerceIn(-1f, 1f) * maxShiftY
        val left = (cx - cropSize / 2f).roundToInt().coerceIn(0, (imageWidth - cropSize.roundToInt()).coerceAtLeast(0))
        val top = (cy - cropSize / 2f).roundToInt().coerceIn(0, (imageHeight - cropSize.roundToInt()).coerceAtLeast(0))
        val finalSize = cropSize.roundToInt().coerceAtMost(min(imageWidth - left, imageHeight - top)).coerceAtLeast(1)
        return CropRect(left, top, finalSize)
    }

    fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDim: Int): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDim <= 0) return 1
        var sample = 1
        val largest = max(rawWidth, rawHeight)
        while (largest / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }
}

sealed interface PhotoDecodeResult {
    data class Success(val bitmap: Bitmap) : PhotoDecodeResult
    data class Error(val message: String) : PhotoDecodeResult
}

/**
 * Manages local app-private profile photo decoding, EXIF orientation normalization,
 * bounded memory sampling, square cropping, saving, and removal.
 * Uses Android Photo Picker URIs only (zero storage permissions needed).
 */
object ProfilePhotoStorage {

    private const val AVATAR_FILE_NAME = "profile_avatar.png"
    private const val MAX_PREVIEW_DIM = 1024
    private const val OUTPUT_AVATAR_PX = 512
    private const val MAX_INPUT_BYTES = 16L * 1024L * 1024L // 16 MB safety guard

    fun avatarFile(context: Context): File = File(context.applicationContext.filesDir, AVATAR_FILE_NAME)

    fun decodeSampledOriented(context: Context, uri: Uri): PhotoDecodeResult {
        return try {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return PhotoDecodeResult.Error("Unable to open the selected image.")

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return PhotoDecodeResult.Error("Unsupported or corrupted image file.")
            }

            val sampleSize = ProfilePhotoCropMath.calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                MAX_PREVIEW_DIM
            )
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return PhotoDecodeResult.Error("Could not decode the selected image.")

            val orientation = resolver.openInputStream(uri)?.use { readExifOrientation(it) }
                ?: ExifInterface.ORIENTATION_NORMAL
            val rotated = applyExifOrientation(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()
            PhotoDecodeResult.Success(rotated)
        } catch (_: OutOfMemoryError) {
            PhotoDecodeResult.Error("Image is too large to process safely.")
        } catch (_: SecurityException) {
            PhotoDecodeResult.Error("Permission to read the selected image expired. Pick it again.")
        } catch (e: Exception) {
            PhotoDecodeResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Failed to load image.")
        }
    }

    /** Loads the locally saved profile avatar safely; returns null if missing or corrupt. */
    fun loadSavedAvatar(path: String): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val file = File(path)
            if (!file.exists() || !file.isFile || file.length() <= 0L || file.length() > MAX_INPUT_BYTES) {
                return null
            }
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Throwable) {
            null
        }
    }

    /** Crops [source] with pan/zoom and saves atomically to app-private filesDir. */
    fun saveCroppedAvatar(
        context: Context,
        source: Bitmap,
        zoom: Float,
        offsetXNorm: Float,
        offsetYNorm: Float
    ): Result<String> = runCatching {
        val rect = ProfilePhotoCropMath.computeSquareCropRect(
            imageWidth = source.width,
            imageHeight = source.height,
            zoom = zoom,
            offsetXNorm = offsetXNorm,
            offsetYNorm = offsetYNorm
        )
        val output = Bitmap.createBitmap(OUTPUT_AVATAR_PX, OUTPUT_AVATAR_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val srcRect = Rect(rect.left, rect.top, rect.left + rect.size, rect.top + rect.size)
        val dstRect = Rect(0, 0, OUTPUT_AVATAR_PX, OUTPUT_AVATAR_PX)
        canvas.drawBitmap(source, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        val dest = avatarFile(context)
        val temp = File(dest.parentFile, "$AVATAR_FILE_NAME.tmp")
        FileOutputStream(temp).use { fos ->
            val ok = output.compress(Bitmap.CompressFormat.PNG, 92, fos)
            fos.flush()
            check(ok) { "Failed to encode avatar PNG." }
        }
        output.recycle()
        if (dest.exists()) dest.delete()
        check(temp.renameTo(dest)) { "Could not save profile photo." }
        dest.absolutePath
    }

    fun removeSavedAvatar(context: Context, path: String? = null) {
        runCatching {
            val target = if (!path.isNullOrBlank()) File(path) else avatarFile(context)
            if (target.exists() && target.parentFile?.absolutePath == context.applicationContext.filesDir.absolutePath) {
                target.delete()
            }
            val defaultFile = avatarFile(context)
            if (defaultFile.exists()) defaultFile.delete()
        }
    }

    private fun readExifOrientation(stream: InputStream): Int {
        return try {
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
    }
}
