package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.PdfVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Serializable
data class PdfSection(
    val id: String = UUID.randomUUID().toString().take(8),
    val heading: String,
    val badge: String = "",
    val body: String = "",
    val bullets: List<String> = emptyList(),
    val callout: String? = null,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val fontScale: Float = 1.0f,
    val isBold: Boolean = false,
    val deleted: Boolean = false
)

@Serializable
data class StructuredPdfDocument(
    val title: String,
    val subtitle: String = "",
    val style: PdfVisualStyle = PdfVisualStyle.EDITORIAL,
    val sections: List<PdfSection>
)

private data class PdfStylePalette(
    val bgColor: Int,
    val coverBgColor: Int,
    val cardBgColor: Int,
    val inkColor: Int,
    val coverInkColor: Int,
    val mutedInkColor: Int,
    val accentPrimary: Int,
    val accentSecondary: Int,
    val gridColor: Int?,
    val headingTypeface: Typeface,
    val bodyTypeface: Typeface,
    val badgeTypeface: Typeface
)

object PdfDesignStudioEngine {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 44f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 88)
    private const val HEADER_Y = 34f
    private const val CONTENT_START_Y = 76f
    private const val FOOTER_TOP_Y = 788f

    suspend fun compileMultiPagePdf(
        context: Context,
        document: StructuredPdfDocument
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val palette = paletteFor(document.style)
        val doc = PdfDocument()

        try {
            // 1. Cover Page
            val coverInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val coverPage = doc.startPage(coverInfo)
            drawCoverPage(coverPage.canvas, document, palette)
            doc.finishPage(coverPage)

            // 2. Content Pages with exact height-measured line-safe pagination
            var pageNumber = 2
            var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = currentPage.canvas
            drawContentPageChrome(canvas, document, palette, pageNumber)
            var cursorY = CONTENT_START_Y

            fun startNextPage() {
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = currentPage.canvas
                drawContentPageChrome(canvas, document, palette, pageNumber)
                cursorY = CONTENT_START_Y
            }

            val hasMyanmar = (document.title + document.subtitle +
                document.sections.joinToString { it.heading + it.body + it.callout.orEmpty() + it.bullets.joinToString() })
                .any { it in '\u1000'..'\u109F' }
            val padaukTypeface = if (hasMyanmar) {
                runCatching { ResourcesCompat.getFont(context, R.font.padauk) }.getOrNull()
            } else null

            val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.inkColor
                textSize = 16.5f
                typeface = padaukTypeface ?: palette.headingTypeface
            }
            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentPrimary
                textSize = 9.5f
                typeface = padaukTypeface ?: palette.badgeTypeface
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.inkColor
                textSize = 11.2f
                typeface = padaukTypeface ?: palette.bodyTypeface
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.mutedInkColor
                textSize = 10.6f
                typeface = padaukTypeface ?: palette.bodyTypeface
            }

            val visibleSections = document.sections.filterNot { it.deleted }
            for ((idx, section) in visibleSections.withIndex()) {
                val scale = section.fontScale.coerceIn(0.8f, 1.5f)
                headingPaint.textSize = 16.5f * scale
                bodyPaint.textSize = 11.2f * scale
                bodyPaint.isFakeBoldText = section.isBold
                val dx = (section.offsetX * 140f).coerceIn(-28f, 110f)
                val dy = (section.offsetY * 80f).coerceIn(-16f, 64f)
                val blockX = (MARGIN_X + dx).coerceIn(28f, PAGE_WIDTH - 220f)
                val blockWidth = (CONTENT_WIDTH - dx.coerceAtLeast(0f)).toInt().coerceAtLeast(180)

                val headingLayout = buildLayout(section.heading, headingPaint, blockWidth)
                val badgeHeight = if (section.badge.isNotBlank()) 18f else 0f
                if (cursorY + dy + badgeHeight + headingLayout.height + 26f > FOOTER_TOP_Y) {
                    startNextPage()
                }
                cursorY = (cursorY + dy).coerceAtLeast(CONTENT_START_Y)

                // Section badge / index pill
                val badgeText = section.badge.ifBlank { "SECTION ${idx + 1}" }.uppercase()
                canvas.drawText(badgeText, blockX, cursorY + 9f, badgePaint)
                cursorY += 15f

                // Section Heading
                drawStaticLayout(canvas, headingLayout, blockX, cursorY)
                cursorY += headingLayout.height + 6f

                // Thin accent divider under heading
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.accentPrimary
                    strokeWidth = 1.6f
                }
                canvas.drawLine(blockX, cursorY, blockX + 54f, cursorY, linePaint)
                cursorY += 10f

                // Paragraphs paginated cleanly by paragraph / line chunk
                val paragraphs = section.body
                    .split('\n')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                for (para in paragraphs) {
                    val pLayout = buildLayout(para, bodyPaint, blockWidth)
                    if (cursorY + pLayout.height <= FOOTER_TOP_Y) {
                        drawStaticLayout(canvas, pLayout, blockX, cursorY)
                        cursorY += pLayout.height + 7f
                    } else {
                        // Draw line-by-line so lines NEVER cut across page breaks
                        var lineIdx = 0
                        while (lineIdx < pLayout.lineCount) {
                            val lineTop = pLayout.getLineTop(lineIdx)
                            val lineBottom = pLayout.getLineBottom(lineIdx)
                            val lineH = (lineBottom - lineTop).toFloat()
                            if (cursorY + lineH > FOOTER_TOP_Y) {
                                startNextPage()
                            }
                            val startOff = pLayout.getLineStart(lineIdx)
                            val endOff = pLayout.getLineEnd(lineIdx)
                            val chunk = para.substring(startOff, endOff).trimEnd()
                            if (chunk.isNotEmpty()) {
                                val singleLayout = buildLayout(chunk, bodyPaint, blockWidth)
                                drawStaticLayout(canvas, singleLayout, blockX, cursorY)
                            }
                            cursorY += lineH
                            lineIdx++
                        }
                        cursorY += 6f
                    }
                }

                // Bullet points
                if (section.bullets.isNotEmpty()) {
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentPrimary }
                    for (bullet in section.bullets) {
                        val bLayout = buildLayout(bullet.trim(), bodyPaint, (blockWidth - 18).coerceAtLeast(140))
                        if (cursorY + bLayout.height + 6f > FOOTER_TOP_Y) {
                            startNextPage()
                        }
                        canvas.drawCircle(blockX + 5f, cursorY + 7.5f, 2.6f, dotPaint)
                        drawStaticLayout(canvas, bLayout, blockX + 16f, cursorY)
                        cursorY += bLayout.height + 5f
                    }
                    cursorY += 4f
                }

                // Styled Callout Box
                val calloutText = section.callout?.trim().orEmpty()
                if (calloutText.isNotEmpty()) {
                    val cLayout = buildLayout(calloutText, mutedPaint, (blockWidth - 28).coerceAtLeast(140))
                    val boxH = cLayout.height + 22f
                    if (cursorY + boxH > FOOTER_TOP_Y) {
                        startNextPage()
                    }
                    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.cardBgColor }
                    val rect = RectF(blockX, cursorY, (blockX + blockWidth).coerceAtMost(PAGE_WIDTH - MARGIN_X), cursorY + boxH)
                    canvas.drawRoundRect(rect, 8f, 8f, cardPaint)

                    val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentSecondary }
                    canvas.drawRoundRect(
                        RectF(blockX, cursorY, blockX + 4.5f, cursorY + boxH),
                        4f,
                        4f,
                        stripePaint
                    )
                    drawStaticLayout(canvas, cLayout, blockX + 14f, cursorY + 11f)
                    cursorY += boxH + 10f
                }

                cursorY += 10f
            }

            doc.finishPage(currentPage)

            val pdfDir = File(context.filesDir, "studio_pdfs").apply { mkdirs() }
            val safeTitle = document.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(36).ifBlank { "FirechatAI_Doc" }
            val outFile = File(pdfDir, "${safeTitle}_${document.style.id}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { out ->
                doc.writeTo(out)
            }
            outFile to pageNumber
        } finally {
            doc.close()
        }
    }

    suspend fun renderPdfPagesForPreview(
        pdfFile: File,
        maxWidthPx: Int = 920
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists()) return@withContext emptyList()
        val result = mutableListOf<Bitmap>()
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(24)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.6f, 2.0f)
                            val w = (page.width * scale).toInt().coerceAtLeast(200)
                            val h = (page.height * scale).toInt().coerceAtLeast(280)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bmp)
                        }
                    }
                }
            }
        }
        result
    }

    fun parseMarkdownOrJsonToDocument(
        titleFallback: String,
        rawContent: String,
        style: PdfVisualStyle
    ): StructuredPdfDocument {
        val trimmed = rawContent.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val jsonAttempt = runCatching {
            val s = trimmed.indexOf('{')
            val e = trimmed.lastIndexOf('}')
            if (s >= 0 && e > s) {
                val obj = JSONObject(trimmed.substring(s, e + 1))
                val t = obj.optString("title").ifBlank { titleFallback }
                val sub = obj.optString("subtitle")
                val arr = obj.optJSONArray("sections") ?: JSONArray()
                val secs = mutableListOf<PdfSection>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val bullets = mutableListOf<String>()
                    val bArr = item.optJSONArray("bullets") ?: JSONArray()
                    for (j in 0 until bArr.length()) {
                        val b = bArr.optString(j).trim()
                        if (b.isNotEmpty()) bullets.add(b)
                    }
                    secs.add(
                        PdfSection(
                            heading = item.optString("heading").ifBlank { "Section ${i + 1}" },
                            badge = item.optString("badge"),
                            body = item.optString("body"),
                            bullets = bullets,
                            callout = item.optString("callout").takeIf { it.isNotBlank() }
                        )
                    )
                }
                if (secs.isNotEmpty()) StructuredPdfDocument(t, sub, style, secs) else null
            } else null
        }.getOrNull()

        if (jsonAttempt != null) return jsonAttempt

        // Fallback: Parse Markdown headings / bullets cleanly into multi-page sections
        val lines = rawContent.lines()
        val sections = mutableListOf<PdfSection>()
        var currentHeading = titleFallback
        val bodyBuf = StringBuilder()
        val bullets = mutableListOf<String>()

        fun flushSection() {
            val bText = bodyBuf.toString().trim()
            if (bText.isNotEmpty() || bullets.isNotEmpty()) {
                sections.add(
                    PdfSection(
                        heading = currentHeading,
                        badge = "SECTION ${sections.size + 1}",
                        body = bText,
                        bullets = bullets.toList()
                    )
                )
            }
            bodyBuf.clear()
            bullets.clear()
        }

        for (line in lines) {
            val t = line.trim()
            when {
                t.startsWith("# ") || t.startsWith("## ") || t.startsWith("### ") -> {
                    flushSection()
                    currentHeading = t.trimStart('#', ' ').trim().ifBlank { "Overview" }
                }
                t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ") -> {
                    bullets.add(t.drop(2).trim())
                }
                t.isNotEmpty() -> {
                    bodyBuf.appendLine(t.replace("**", ""))
                }
                else -> {
                    if (bodyBuf.isNotEmpty()) bodyBuf.appendLine()
                }
            }
        }
        flushSection()

        if (sections.isEmpty()) {
            sections.add(PdfSection(heading = titleFallback, body = rawContent.take(8000)))
        }

        return StructuredPdfDocument(
            title = titleFallback,
            subtitle = "Compiled with ${style.displayName} Art Direction",
            style = style,
            sections = sections
        )
    }

    private fun drawCoverPage(canvas: Canvas, doc: StructuredPdfDocument, palette: PdfStylePalette) {
        canvas.drawColor(palette.coverBgColor)
        drawBackgroundMotif(canvas, doc.style, palette, isCover = true)

        val styleTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentPrimary
            textSize = 11f
            typeface = palette.badgeTypeface
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.coverInkColor
            textSize = 32f
            typeface = palette.headingTypeface
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.coverInkColor
            alpha = 210
            textSize = 14.5f
            typeface = palette.bodyTypeface
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.coverInkColor
            alpha = 180
            textSize = 10f
            typeface = palette.badgeTypeface
        }

        val tagText = "FIRECHAT AI STUDIO · ${doc.style.id.uppercase()} EDITION"
        canvas.drawText(tagText, MARGIN_X, 130f, styleTagPaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentSecondary
            strokeWidth = 3f
        }
        canvas.drawLine(MARGIN_X, 146f, MARGIN_X + 92f, 146f, rulePaint)

        val titleLayout = buildLayout(doc.title, titlePaint, CONTENT_WIDTH)
        drawStaticLayout(canvas, titleLayout, MARGIN_X, 178f)

        val subTop = 178f + titleLayout.height + 22f
        val subText = doc.subtitle.ifBlank { doc.style.summary }
        val subLayout = buildLayout(subText, subtitlePaint, CONTENT_WIDTH)
        drawStaticLayout(canvas, subLayout, MARGIN_X, subTop)

        // Table of Contents / Highlights preview on Cover
        val cardTop = (subTop + subLayout.height + 42f).coerceAtMost(560f)
        val previewSections = doc.sections.take(4)
        if (previewSections.isNotEmpty()) {
            val boxH = 38f + previewSections.size * 24f
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (doc.style == PdfVisualStyle.MODERN || doc.style == PdfVisualStyle.BLUEPRINT || doc.style == PdfVisualStyle.NOIR) {
                    Color.argb(42, 255, 255, 255)
                } else {
                    palette.cardBgColor
                }
            }
            canvas.drawRoundRect(
                RectF(MARGIN_X, cardTop, PAGE_WIDTH - MARGIN_X, cardTop + boxH),
                12f,
                12f,
                boxPaint
            )
            val tocItemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.coverInkColor
                textSize = 11f
                typeface = palette.bodyTypeface
            }
            canvas.drawText("CONTENTS OVERVIEW", MARGIN_X + 18f, cardTop + 24f, styleTagPaint)
            previewSections.forEachIndexed { idx, sec ->
                val line = "${idx + 1}.  ${sec.heading.take(56)}"
                canvas.drawText(line, MARGIN_X + 18f, cardTop + 46f + idx * 22f, tocItemPaint)
            }
        }

        canvas.drawText("Designed & Compiled by Firechat Ai", MARGIN_X, 796f, footerPaint)
        canvas.drawText("Page 1", PAGE_WIDTH - MARGIN_X - 36f, 796f, footerPaint)
    }

    private fun drawContentPageChrome(
        canvas: Canvas,
        doc: StructuredPdfDocument,
        palette: PdfStylePalette,
        pageNumber: Int
    ) {
        canvas.drawColor(palette.bgColor)
        drawBackgroundMotif(canvas, doc.style, palette, isCover = false)

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.mutedInkColor
            textSize = 9.5f
            typeface = palette.badgeTypeface
        }
        canvas.drawText(doc.title.take(44), MARGIN_X, HEADER_Y, headerPaint)
        val styleTag = doc.style.displayName.uppercase()
        val tagW = headerPaint.measureText(styleTag)
        canvas.drawText(styleTag, PAGE_WIDTH - MARGIN_X - tagW, HEADER_Y, headerPaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentSecondary
            alpha = 130
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_X, HEADER_Y + 10f, PAGE_WIDTH - MARGIN_X, HEADER_Y + 10f, rulePaint)
        canvas.drawLine(MARGIN_X, FOOTER_TOP_Y + 10f, PAGE_WIDTH - MARGIN_X, FOOTER_TOP_Y + 10f, rulePaint)

        canvas.drawText("Firechat Ai · Multi-Page Studio Document", MARGIN_X, 816f, headerPaint)
        val pageLabel = "Page $pageNumber"
        val pW = headerPaint.measureText(pageLabel)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - pW, 816f, headerPaint)
    }

    private fun drawBackgroundMotif(
        canvas: Canvas,
        style: PdfVisualStyle,
        palette: PdfStylePalette,
        isCover: Boolean
    ) {
        if (palette.gridColor != null) {
            val gridPaint = Paint().apply {
                color = palette.gridColor
                strokeWidth = 0.6f
            }
            val step = 28f
            var x = 0f
            while (x <= PAGE_WIDTH) {
                canvas.drawLine(x, 0f, x, PAGE_HEIGHT.toFloat(), gridPaint)
                x += step
            }
            var y = 0f
            while (y <= PAGE_HEIGHT) {
                canvas.drawLine(0f, y, PAGE_WIDTH.toFloat(), y, gridPaint)
                y += step
            }
        }

        if (style == PdfVisualStyle.MODERN && isCover) {
            val geo1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(31, 30, 28) }
            val geo2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 184, 120) }
            canvas.drawCircle(PAGE_WIDTH - 76f, 128f, 62f, geo2)
            canvas.drawRect(PAGE_WIDTH - 120f, PAGE_HEIGHT - 120f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), geo1)
        } else if (style == PdfVisualStyle.EDITORIAL && isCover) {
            val blueStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(127, 179, 213) }
            canvas.drawRect(0f, 0f, 16f, PAGE_HEIGHT.toFloat(), blueStripe)
        } else if (style == PdfVisualStyle.SOFT && isCover) {
            val mintOrb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(218, 241, 224) }
            canvas.drawCircle(PAGE_WIDTH - 64f, 140f, 95f, mintOrb)
        } else if (style == PdfVisualStyle.BLUEPRINT) {
            val borderPaint = Paint().apply {
                color = Color.argb(140, 142, 197, 255)
                this.style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            canvas.drawRect(22f, 22f, PAGE_WIDTH - 22f, PAGE_HEIGHT - 22f, borderPaint)
        }
    }

    private fun paletteFor(style: PdfVisualStyle): PdfStylePalette = when (style) {
        PdfVisualStyle.EDITORIAL -> PdfStylePalette(
            bgColor = Color.rgb(250, 246, 238),
            coverBgColor = Color.rgb(250, 246, 238),
            cardBgColor = Color.rgb(239, 233, 221),
            inkColor = Color.rgb(28, 25, 23),
            coverInkColor = Color.rgb(28, 25, 23),
            mutedInkColor = Color.rgb(87, 80, 74),
            accentPrimary = Color.rgb(217, 83, 56),      // Vermilion
            accentSecondary = Color.rgb(127, 179, 213),  // Powder Blue
            gridColor = null,
            headingTypeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC),
            bodyTypeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL),
            badgeTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        )
        PdfVisualStyle.SOFT -> PdfStylePalette(
            bgColor = Color.rgb(255, 255, 255),
            coverBgColor = Color.rgb(248, 252, 249),
            cardBgColor = Color.rgb(232, 245, 235),      // Pastel Green card
            inkColor = Color.rgb(30, 41, 35),
            coverInkColor = Color.rgb(30, 41, 35),
            mutedInkColor = Color.rgb(79, 98, 88),
            accentPrimary = Color.rgb(46, 125, 91),
            accentSecondary = Color.rgb(144, 206, 168),
            gridColor = null,
            headingTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            bodyTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL),
            badgeTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        )
        PdfVisualStyle.NOIR -> PdfStylePalette(
            bgColor = Color.rgb(22, 22, 24),
            coverBgColor = Color.rgb(18, 18, 20),
            cardBgColor = Color.rgb(34, 34, 38),
            inkColor = Color.rgb(242, 240, 234),
            coverInkColor = Color.rgb(245, 244, 239),
            mutedInkColor = Color.rgb(190, 188, 182),
            accentPrimary = Color.rgb(200, 245, 66),     // Electric Lime
            accentSecondary = Color.rgb(152, 210, 40),
            gridColor = Color.argb(38, 255, 255, 255),
            headingTypeface = Typeface.create(Typeface.SERIF, Typeface.BOLD),
            bodyTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL),
            badgeTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        )
        PdfVisualStyle.BLUEPRINT -> PdfStylePalette(
            bgColor = Color.rgb(18, 57, 120),            // Royal Blue
            coverBgColor = Color.rgb(14, 46, 102),
            cardBgColor = Color.rgb(26, 72, 146),
            inkColor = Color.rgb(245, 250, 255),
            coverInkColor = Color.rgb(255, 255, 255),
            mutedInkColor = Color.rgb(205, 227, 252),
            accentPrimary = Color.rgb(142, 197, 255),    // Cyan
            accentSecondary = Color.rgb(92, 169, 250),
            gridColor = Color.argb(55, 142, 197, 255),
            headingTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD),
            bodyTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL),
            badgeTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        )
        PdfVisualStyle.MODERN -> PdfStylePalette(
            bgColor = Color.rgb(247, 244, 240),
            coverBgColor = Color.rgb(217, 119, 87),      // Terracotta cover
            cardBgColor = Color.rgb(235, 229, 221),
            inkColor = Color.rgb(24, 23, 21),
            coverInkColor = Color.rgb(255, 252, 248),
            mutedInkColor = Color.rgb(90, 84, 78),
            accentPrimary = Color.rgb(217, 119, 87),
            accentSecondary = Color.rgb(31, 30, 28),
            gridColor = null,
            headingTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            bodyTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL),
            badgeTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        )
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(80))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2.5f, 1.18f)
            .build()
    }

    private fun drawStaticLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun buildStructuredDocumentFromMarkdown(
        title: String,
        markdownOrText: String,
        style: PdfVisualStyle = PdfVisualStyle.EDITORIAL
    ): StructuredPdfDocument {
        val cleanTitle = title.trim().ifBlank { "Edited Document" }
        val lines = markdownOrText.replace("\r\n", "\n").lines()
        val sections = mutableListOf<PdfSection>()
        var currentHeading = "Overview"
        var currentBadge = ""
        val bodyLines = mutableListOf<String>()
        val bulletLines = mutableListOf<String>()
        var sectionIndex = 1

        fun flushSection() {
            val body = bodyLines.joinToString("\n").trim()
            val bullets = bulletLines.toList()
            if (body.isNotEmpty() || bullets.isNotEmpty() || sections.isEmpty()) {
                sections.add(
                    PdfSection(
                        id = "sec_${sectionIndex++}",
                        heading = currentHeading,
                        badge = currentBadge,
                        body = body,
                        bullets = bullets
                    )
                )
            }
            bodyLines.clear()
            bulletLines.clear()
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank()) {
                if (bodyLines.isNotEmpty() && bodyLines.last().isNotEmpty()) {
                    bodyLines.add("")
                }
                continue
            }
            if (line.startsWith("#")) {
                if (bodyLines.isNotEmpty() || bulletLines.isNotEmpty()) {
                    flushSection()
                }
                currentHeading = line.trimStart('#').trim().ifBlank { "Section $sectionIndex" }
                currentBadge = "Section $sectionIndex"
                continue
            }
            if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")) {
                bulletLines.add(line.drop(2).trim())
                continue
            }
            bodyLines.add(line)
        }
        flushSection()

        val subtitle = "Updated via Firechat ai · ${sections.size} section(s)"
        return StructuredPdfDocument(
            title = cleanTitle,
            subtitle = subtitle,
            style = style,
            sections = sections
        )
    }
}
