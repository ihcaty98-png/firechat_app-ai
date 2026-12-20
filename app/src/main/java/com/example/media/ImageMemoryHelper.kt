package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ImageMemoryHelper {

    /**
     * Copies a picked gallery/photo URI into app cache, immediately downsamples it to
     * max [maxDim] px (default 1280px), applies EXIF rotation, and compresses to JPEG 80%
     * so high-res phone photos never trigger OutOfMemoryError crashes.
     */
    suspend fun copyAndCompressPickedImage(
        context: Context,
        uri: Uri,
        maxDim: Int = 1280,
        jpegQuality: Int = 80
    ): Pair<File, Bitmap> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "picked_raw").apply { mkdirs() }
        val rawTemp = File(tempDir, "raw_${System.currentTimeMillis()}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(rawTemp).use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Unable to open selected image.")

            val sampled = decodeSampledBitmap(rawTemp.absolutePath, maxDim)
                ?: throw IllegalStateException("Selected file is not a supported image.")

            val rotated = applyExifOrientation(rawTemp.absolutePath, sampled)
            val outDir = File(context.filesDir, "studio_images").apply { mkdirs() }
            val outFile = File(outDir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
            }
            outFile to rotated
        } finally {
            rawTemp.delete()
        }
    }

    /**
     * Memory-safe sampled bitmap decoder for UI thumbnails, comparisons, and Gemini uploads.
     */
    fun decodeSampledBitmap(path: String, maxDim: Int = 1280): Bitmap? {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var inSampleSize = 1
            while ((srcW / inSampleSize) > maxDim * 2 || (srcH / inSampleSize) > maxDim * 2) {
                inSampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            scaleDownIfNeeded(decoded, maxDim)
        } catch (_: OutOfMemoryError) {
            try {
                val fallbackOpts = BitmapFactory.Options().apply {
                    inSampleSize = 4
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, fallbackOpts)
            } catch (_: Throwable) {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bmp.width, bmp.height)
        if (longest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }

    private fun applyExifOrientation(path: String, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        return runCatching {
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }
}
