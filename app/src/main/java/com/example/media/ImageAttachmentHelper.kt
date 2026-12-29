package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "ImageAttachmentHelper"
private const val MAX_STORED_DIMENSION = 1280
private const val JPEG_QUALITY = 85

/**
 * Copies a photo chosen via the zero-permission Android Photo Picker into
 * app-private storage, correcting EXIF rotation and downscaling cleanly so
 * chat bubbles load instantly and stay persistent across app restarts.
 */
object ImageAttachmentHelper {
    suspend fun copyAndResizeImage(context: Context, uri: Uri): File? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val tempFile = File(context.cacheDir, "tmp_pick_${System.currentTimeMillis()}.jpg")
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null

                val rotationDegrees = readExifRotation(tempFile.absolutePath)
                val decoded = decodeSampledBitmap(tempFile.absolutePath, MAX_STORED_DIMENSION)
                tempFile.delete()
                if (decoded == null) return@withContext null

                val finalBitmap = if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotated = Bitmap.createBitmap(
                        decoded, 0, 0, decoded.width, decoded.height, matrix, true
                    )
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                } else {
                    decoded
                }

                val dir = File(context.filesDir, "shared_photos").apply { mkdirs() }
                val dest = File(dir, "photo_${System.currentTimeMillis()}.jpg")
                FileOutputStream(dest).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                finalBitmap.recycle()
                dest
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process picked gallery image", e)
                null
            }
        }

    suspend fun loadBitmapForAi(filePath: String, maxDim: Int = 768): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val file = File(filePath)
                if (!file.exists()) return@withContext null
                decodeSampledBitmap(filePath, maxDim)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load bitmap for AI vision", e)
                null
            }
        }

    private fun readExifRotation(filePath: String): Float = try {
        val exif = ExifInterface(filePath)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }

    private fun decodeSampledBitmap(filePath: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 ||
            bounds.outHeight / sampleSize > maxDim * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null
        val largest = maxOf(raw.width, raw.height)
        if (largest <= maxDim) return raw

        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
