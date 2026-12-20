package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object StickerSheetAndZipHelper {

    suspend fun createZipBundle(
        outputFile: File,
        entries: List<Pair<String, File>>
    ): File = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { zos ->
            val usedNames = mutableSetOf<String>()
            for ((entryName, srcFile) in entries) {
                if (!srcFile.exists() || srcFile.length() == 0L) continue
                var safeName = entryName.replace(Regex("""[^\w.\-_]"""), "_").ifBlank { srcFile.name }
                while (safeName in usedNames) {
                    val dot = safeName.lastIndexOf('.')
                    safeName = if (dot > 0) {
                        "${safeName.substring(0, dot)}_${usedNames.size}${safeName.substring(dot)}"
                    } else {
                        "${safeName}_${usedNames.size}"
                    }
                }
                usedNames.add(safeName)
                zos.putNextEntry(ZipEntry(safeName))
                srcFile.inputStream().use { input ->
                    input.copyTo(zos)
                }
                zos.closeEntry()
            }
        }
        outputFile
    }

    /**
     * Trims transparent margins cleanly and adds a crisp die-cut white vinyl outline + soft drop shadow.
     */
    suspend fun renderDieCutStickerFiles(
        context: Context,
        rawPngFile: File,
        stickerId: String
    ): Pair<File, Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val rawBmp = BitmapFactory.decodeFile(rawPngFile.absolutePath)
            ?: throw IllegalStateException("Unable to decode generated sticker bitmap.")
        val trimmed = trimTransparentBounds(rawBmp)
        if (trimmed !== rawBmp) rawBmp.recycle()

        val bordered = createWhiteDieCutBitmap(trimmed)
        val outDir = File(context.filesDir, "sticker_press").apply { mkdirs() }
        val borderedFile = File(outDir, "sticker_${stickerId}_vinyl.png")
        FileOutputStream(borderedFile).use { fos ->
            bordered.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        val dims = bordered.width to bordered.height
        if (bordered !== trimmed) bordered.recycle()
        trimmed.recycle()
        borderedFile to dims
    }

    /**
     * Composes a real 300 DPI printable A4 sticker sheet (2480 x 3508 px) in both clean vinyl mode
     * and kiss-cut dashed contour guide mode.
     */
    suspend fun composePrintable300DpiSheets(
        context: Context,
        stickerPngFiles: List<File>,
        sheetId: String
    ): Pair<File, File> = withContext(Dispatchers.IO) {
        val sheetWidth = 2480 // A4 @ 300 DPI
        val sheetHeight = 3508
        val outDir = File(context.filesDir, "sticker_press").apply { mkdirs() }
        val cleanFile = File(outDir, "sheet_${sheetId}_300dpi_clean.png")
        val guidesFile = File(outDir, "sheet_${sheetId}_300dpi_guides.png")

        val decoded = stickerPngFiles.mapNotNull { file ->
            if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)
        }
        if (decoded.isEmpty()) {
            throw IllegalStateException("No sticker PNGs available to build 300 DPI sheet.")
        }

        val cols = if (decoded.size <= 2) 2 else if (decoded.size <= 6) 2 else 3
        val rows = max(2, ceil(decoded.size.toFloat() / cols).toInt())
        val marginX = 140f
        val marginTop = 210f
        val marginBottom = 150f
        val cellGap = 80f
        val cellW = (sheetWidth - marginX * 2f - cellGap * (cols - 1)) / cols
        val cellH = (sheetHeight - marginTop - marginBottom - cellGap * (rows - 1)) / rows

        fun drawSheet(withCutGuides: Boolean, targetFile: File) {
            val canvasBmp = Bitmap.createBitmap(sheetWidth, sheetHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(canvasBmp)
            canvas.drawColor(Color.WHITE)

            // Crisp print header mark
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 36f
                letterSpacing = 0.08f
            }
            canvas.drawText("FIRECHAT AI · STICKER PRESS · 300 DPI PRINT SHEET (2480 × 3508)", marginX, 118f, headerPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5E7EB")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(
                RectF(marginX - 36f, marginTop - 44f, sheetWidth - marginX + 36f, sheetHeight - marginBottom + 36f),
                32f,
                32f,
                borderPaint
            )

            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#EC4899")
                style = Paint.Style.STROKE
                strokeWidth = 5f
                pathEffect = DashPathEffect(floatArrayOf(22f, 16f), 0f)
            }

            decoded.forEachIndexed { idx, bmp ->
                val col = idx % cols
                val row = idx / cols
                val left = marginX + col * (cellW + cellGap)
                val top = marginTop + row * (cellH + cellGap)

                val scale = min((cellW * 0.88f) / bmp.width, (cellH * 0.88f) / bmp.height)
                val drawW = max(1f, bmp.width * scale)
                val drawH = max(1f, bmp.height * scale)
                val dx = left + (cellW - drawW) / 2f
                val dy = top + (cellH - drawH) / 2f
                val destRect = RectF(dx, dy, dx + drawW, dy + drawH)

                if (withCutGuides) {
                    val pad = 18f
                    val guideRect = RectF(
                        destRect.left - pad,
                        destRect.top - pad,
                        destRect.right + pad,
                        destRect.bottom + pad
                    )
                    canvas.drawRoundRect(guideRect, 48f, 48f, guidePaint)
                }
                canvas.drawBitmap(bmp, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }

            FileOutputStream(targetFile).use { fos ->
                canvasBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            canvasBmp.recycle()
        }

        drawSheet(withCutGuides = false, targetFile = cleanFile)
        drawSheet(withCutGuides = true, targetFile = guidesFile)
        decoded.forEach { it.recycle() }
        cleanFile to guidesFile
    }

    private fun trimTransparentBounds(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOff + x] ushr 24) and 0xFF
                if (alpha > 16) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return src
        val pad = max(8, (max(maxX - minX, maxY - minY) * 0.04f).roundToInt())
        val cx = max(0, minX - pad)
        val cy = max(0, minY - pad)
        val cw = min(w - cx, (maxX - minX + 1) + pad * 2)
        val ch = min(h - cy, (maxY - minY + 1) + pad * 2)
        return Bitmap.createBitmap(src, cx, cy, cw, ch)
    }

    private fun createWhiteDieCutBitmap(src: Bitmap): Bitmap {
        val strokeRadius = max(14, (max(src.width, src.height) * 0.036f).roundToInt())
        val shadowOffset = max(6, (strokeRadius * 0.45f).roundToInt())
        val outW = src.width + strokeRadius * 2 + shadowOffset
        val outH = src.height + strokeRadius * 2 + shadowOffset

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val alphaMask = src.extractAlpha()

        // 1) Soft shadow behind die-cut vinyl silhouette
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(68, 12, 16, 28)
            maskFilter = BlurMaskFilter(max(8f, strokeRadius * 0.65f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(
            alphaMask,
            strokeRadius.toFloat() + shadowOffset * 0.35f,
            strokeRadius.toFloat() + shadowOffset.toFloat(),
            shadowPaint
        )

        // 2) Crisp radial white vinyl border around foreground alpha
        val whiteSilhouettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
        val baseX = strokeRadius.toFloat()
        val baseY = strokeRadius.toFloat()
        val steps = 20
        for (i in 0 until steps) {
            val angle = (2.0 * Math.PI * i) / steps
            val dx = (cos(angle) * strokeRadius).toFloat()
            val dy = (sin(angle) * strokeRadius).toFloat()
            canvas.drawBitmap(alphaMask, baseX + dx, baseY + dy, whiteSilhouettePaint)
        }
        val innerRing = (strokeRadius * 0.55f)
        for (i in 0 until 12) {
            val angle = (2.0 * Math.PI * i) / 12
            canvas.drawBitmap(
                alphaMask,
                baseX + (cos(angle) * innerRing).toFloat(),
                baseY + (sin(angle) * innerRing).toFloat(),
                whiteSilhouettePaint
            )
        }
        canvas.drawBitmap(alphaMask, baseX, baseY, whiteSilhouettePaint)

        // 3) Draw crisp foreground PNG on top
        canvas.drawBitmap(src, baseX, baseY, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        alphaMask.recycle()
        return result
    }
}
