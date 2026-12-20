package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class ExtractedDocumentData(
    val fileName: String,
    val extension: String,
    val localFile: File,
    val extractedText: String,
    val pageCount: Int = 1,
    val renderedPdfPages: List<Bitmap> = emptyList()
)

object DocumentProcessorEngine {

    suspend fun ingestPickedDocument(
        context: Context,
        uri: Uri
    ): ExtractedDocumentData = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(context, uri) ?: "document_${System.currentTimeMillis()}.txt"
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._\\-]"), "_")
        val ext = safeName.substringAfterLast('.', "txt").lowercase()

        val docsDir = File(context.filesDir, "studio_docs").apply { mkdirs() }
        val localFile = File(docsDir, "${System.currentTimeMillis()}_$safeName")

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(localFile).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to read selected file.")

        val maxBytes = 32L * 1024L * 1024L
        if (localFile.length() == 0L) {
            localFile.delete()
            throw IllegalStateException("Selected file '$safeName' is empty (0 bytes).")
        }
        if (localFile.length() > maxBytes) {
            val mb = String.format("%.1f", localFile.length() / (1024f * 1024f))
            localFile.delete()
            throw IllegalStateException("File '$safeName' is $mb MB, exceeding the 32 MB inline inspection limit.")
        }

        when (ext) {
            "pdf" -> extractPdfData(localFile, safeName, ext)
            "docx" -> {
                val txt = extractDocxText(localFile)
                ExtractedDocumentData(
                    fileName = safeName,
                    extension = ext,
                    localFile = localFile,
                    extractedText = txt.ifBlank { "[DOCX archive contained no readable text paragraphs]" }
                )
            }
            "xlsx" -> {
                val txt = extractXlsxText(localFile)
                ExtractedDocumentData(
                    fileName = safeName,
                    extension = ext,
                    localFile = localFile,
                    extractedText = txt.ifBlank { "[XLSX workbook contained no readable cell values]" }
                )
            }
            "pptx" -> {
                val txt = extractPptxText(localFile)
                ExtractedDocumentData(
                    fileName = safeName,
                    extension = ext,
                    localFile = localFile,
                    extractedText = txt.ifBlank { "[PPTX presentation contained no readable slide text]" }
                )
            }
            "zip", "apk" -> extractZipOrApkArchive(localFile, safeName, ext)
            else -> {
                val text = extractPlainOrBinarySummary(localFile, safeName, ext)
                ExtractedDocumentData(
                    fileName = safeName,
                    extension = ext,
                    localFile = localFile,
                    extractedText = text
                )
            }
        }
    }

    fun extractReadableTextFromStoredFile(file: File): String {
        if (!file.exists() || !file.isFile || file.length() == 0L) return ""
        val ext = file.name.substringAfterLast('.', "txt").lowercase()
        return when (ext) {
            "pdf" -> extractPdfAsciiLiterals(file)
            "docx" -> extractDocxText(file)
            "xlsx" -> extractXlsxText(file)
            "pptx" -> extractPptxText(file)
            "zip", "apk" -> extractZipOrApkArchive(file, file.name, ext).extractedText
            else -> extractPlainOrBinarySummary(file, file.name, ext)
        }
    }

    private fun extractPlainOrBinarySummary(localFile: File, safeName: String, ext: String): String {
        val rawBytes = localFile.readBytes()
        val sampleLen = minOf(rawBytes.size, 4096)
        val nullBytes = (0 until sampleLen).count { rawBytes[it] == 0.toByte() }
        return if (nullBytes > 8) {
            val kb = (rawBytes.size / 1024L).coerceAtLeast(1L)
            "[Binary File: $safeName · ${kb} KB · Type .$ext]\nBinary contents skipped safely for inspection."
        } else if (rawBytes.size > 140_000) {
            String(rawBytes, 0, 140_000, Charsets.UTF_8) + "\n...[truncated at 140KB]"
        } else {
            String(rawBytes, Charsets.UTF_8)
        }
    }

    private fun extractZipOrApkArchive(file: File, fileName: String, ext: String): ExtractedDocumentData {
        val textExtensions = setOf(
            "kt", "kts", "java", "ts", "tsx", "js", "jsx", "py", "html", "htm",
            "css", "scss", "json", "xml", "md", "txt", "yaml", "yml", "toml",
            "properties", "gradle", "sql", "sh", "bash", "c", "cpp", "h", "hpp",
            "rs", "go", "dart", "swift", "env", "example", "gitignore", "csv"
        )
        val treeLines = mutableListOf<String>()
        val fileSnippets = mutableListOf<String>()
        var entryCount = 0
        var totalUncompressedRead = 0L
        val maxReadTotal = 14L * 1024L * 1024L

        runCatching {
            ZipInputStream(FileInputStream(file)).use { zip ->
                val buffer = ByteArray(8192)
                while (entryCount < 250) {
                    val entry = zip.nextEntry ?: break
                    val rawPath = entry.name.replace('\\', '/')
                    if (rawPath.contains("..") || rawPath.startsWith("/")) {
                        zip.closeEntry()
                        continue
                    }
                    entryCount++
                    val cleanPath = rawPath.trimEnd('/')
                    if (entry.isDirectory) {
                        if (treeLines.size < 160) treeLines.add("[DIR]  $cleanPath/")
                    } else {
                        val sizeLabel = when {
                            entry.size < 0L -> "?"
                            entry.size < 1024L -> "${entry.size} B"
                            else -> "${(entry.size / 1024L).coerceAtLeast(1L)} KB"
                        }
                        if (treeLines.size < 160) treeLines.add("[FILE] $cleanPath ($sizeLabel)")

                        val entryExt = cleanPath.substringAfterLast('.', "").lowercase()
                        val baseName = cleanPath.substringAfterLast('/')
                        val isReadableName = entryExt in textExtensions ||
                            baseName.equals("Dockerfile", ignoreCase = true) ||
                            baseName.equals("Makefile", ignoreCase = true) ||
                            baseName.equals("README", ignoreCase = true)

                        if (ext == "zip" && isReadableName && fileSnippets.size < 14 && totalUncompressedRead < maxReadTotal) {
                            val baos = ByteArrayOutputStream()
                            var bytesThisFile = 0
                            while (bytesThisFile < 24_000) {
                                val read = zip.read(buffer, 0, minOf(buffer.size, 24_000 - bytesThisFile))
                                if (read <= 0) break
                                baos.write(buffer, 0, read)
                                bytesThisFile += read
                                totalUncompressedRead += read
                            }
                            val contentBytes = baos.toByteArray()
                            val hasNull = contentBytes.take(512).any { it == 0.toByte() }
                            if (!hasNull && contentBytes.isNotEmpty()) {
                                val textBody = String(contentBytes, Charsets.UTF_8).take(2200)
                                fileSnippets.add("--- $cleanPath ---\n$textBody")
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
        }

        val archiveKb = (file.length() / 1024L).coerceAtLeast(1L)
        val combinedSummary = buildString {
            appendLine("[${ext.uppercase()} Archive: $fileName · ${archiveKb} KB · $entryCount entries scanned]")
            if (treeLines.isNotEmpty()) {
                appendLine("\n[Archive Structure]")
                treeLines.forEach { appendLine(it) }
                if (entryCount > treeLines.size) {
                    appendLine("...(${entryCount - treeLines.size} additional entries omitted)")
                }
            } else {
                appendLine("Archive appears empty or unreadable.")
            }
            if (fileSnippets.isNotEmpty()) {
                appendLine("\n[Inspectable File Contents]")
                fileSnippets.forEach {
                    appendLine(it)
                    appendLine()
                }
            }
        }

        return ExtractedDocumentData(
            fileName = fileName,
            extension = ext,
            localFile = file,
            extractedText = combinedSummary.take(22_000),
            pageCount = (entryCount / 15).coerceIn(1, 20)
        )
    }

    private fun extractPdfData(file: File, fileName: String, ext: String): ExtractedDocumentData {
        val renderedPages = mutableListOf<Bitmap>()
        var pageCount = 1
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount.coerceAtLeast(1)
                    val sampleCount = minOf(pageCount, 8)
                    for (i in 0 until sampleCount) {
                        renderer.openPage(i).use { page ->
                            val scale = minOf(1024f / page.width.coerceAtLeast(1), 1024f / page.height.coerceAtLeast(1), 2f)
                            val w = (page.width * scale).toInt().coerceIn(320, 1024)
                            val h = (page.height * scale).toInt().coerceIn(320, 1440)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            renderedPages.add(bmp)
                        }
                    }
                }
            }
        }

        val heuristicText = extractPdfAsciiLiterals(file)
        val summaryText = buildString {
            appendLine("[PDF Document: $fileName · $pageCount total page(s)]")
            for (p in 1..renderedPages.size) {
                appendLine("[Page $p] Rendered page image attached for direct reading & quoting.")
            }
            if (heuristicText.isNotBlank()) {
                appendLine("\n[Extracted PDF Text Content]")
                appendLine(heuristicText.take(18_000))
            }
        }

        return ExtractedDocumentData(
            fileName = fileName,
            extension = ext,
            localFile = file,
            extractedText = summaryText,
            pageCount = pageCount,
            renderedPdfPages = renderedPages
        )
    }

    private fun extractPdfAsciiLiterals(file: File): String {
        return runCatching {
            val bytes = file.readBytes()
            val latin = String(bytes.take(250_000).toByteArray(), Charsets.ISO_8859_1)
            val matches = Regex("""\(([\x20-\x7E]{3,160})\)\s*Tj""").findAll(latin)
            matches.map { it.groupValues[1] }
                .joinToString(" ")
                .replace("\\n", "\n")
                .replace("\\(", "(")
                .replace("\\)", ")")
                .trim()
        }.getOrDefault("")
    }

    private fun extractDocxText(file: File): String {
        return runCatching {
            var documentXml: ByteArray? = null
            ZipInputStream(FileInputStream(file)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == "word/document.xml") {
                        val baos = ByteArrayOutputStream()
                        zip.copyTo(baos)
                        documentXml = baos.toByteArray()
                        break
                    }
                }
            }
            val xmlBytes = documentXml ?: return@runCatching ""
            val parser = Xml.newPullParser()
            parser.setInput(xmlBytes.inputStream(), "UTF-8")
            val sb = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.TEXT -> sb.append(parser.text)
                    XmlPullParser.END_TAG -> if (parser.name == "p") sb.append('\n')
                }
                event = parser.next()
            }
            sb.toString().trim().take(100_000)
        }.getOrDefault("")
    }

    private fun extractXlsxText(file: File): String {
        return runCatching {
            var sharedStringsXml: ByteArray? = null
            var workbookXml: ByteArray? = null
            val sheetEntries = mutableListOf<Pair<String, ByteArray>>()
            ZipInputStream(FileInputStream(file)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val norm = entry.name.replace('\\', '/')
                    if (!entry.isDirectory) {
                        when {
                            norm == "xl/sharedStrings.xml" -> sharedStringsXml = zip.readBytes()
                            norm == "xl/workbook.xml" -> workbookXml = zip.readBytes()
                            norm.startsWith("xl/worksheets/sheet") && norm.endsWith(".xml") -> {
                                if (sheetEntries.size < 20) {
                                    sheetEntries.add(norm to zip.readBytes())
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            val sharedStrings = mutableListOf<String>()
            sharedStringsXml?.let { xmlBytes ->
                val parser = Xml.newPullParser()
                parser.setInput(xmlBytes.inputStream(), "UTF-8")
                var inSi = false
                var inT = false
                val currentSi = StringBuilder()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name?.substringAfter(':').orEmpty()
                    when (event) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "si" -> {
                                inSi = true
                                currentSi.clear()
                            }
                            "t" -> if (inSi) inT = true
                        }
                        XmlPullParser.TEXT -> if (inSi && inT) currentSi.append(parser.text)
                        XmlPullParser.END_TAG -> when (tag) {
                            "t" -> inT = false
                            "si" -> {
                                if (inSi) sharedStrings.add(currentSi.toString())
                                inSi = false
                            }
                        }
                    }
                    event = parser.next()
                }
            }

            val sheetNames = mutableListOf<String>()
            workbookXml?.let { xmlBytes ->
                val parser = Xml.newPullParser()
                parser.setInput(xmlBytes.inputStream(), "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name?.substringAfter(':').orEmpty()
                    if (event == XmlPullParser.START_TAG && tag == "sheet") {
                        val name = parser.getAttributeValue(null, "name").orEmpty()
                        if (name.isNotBlank()) sheetNames.add(name)
                    }
                    event = parser.next()
                }
            }

            val sortedSheets = sheetEntries.sortedBy { (path, _) ->
                Regex("sheet(\\d+)\\.xml").find(path)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 999
            }
            val out = StringBuilder()
            sortedSheets.forEachIndexed { idx, (path, xmlBytes) ->
                val title = sheetNames.getOrNull(idx) ?: path.substringAfterLast('/').removeSuffix(".xml")
                out.appendLine("[Sheet: $title]")
                val parser = Xml.newPullParser()
                parser.setInput(xmlBytes.inputStream(), "UTF-8")
                var cellType = ""
                var inValue = false
                var inInlineStr = false
                val cellBuf = StringBuilder()
                val rowValues = mutableListOf<String>()
                var rowCount = 0
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && out.length < 95_000) {
                    val tag = parser.name?.substringAfter(':').orEmpty()
                    when (event) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "row" -> rowValues.clear()
                            "c" -> {
                                cellType = parser.getAttributeValue(null, "t").orEmpty()
                                cellBuf.clear()
                            }
                            "v" -> inValue = true
                            "is" -> inInlineStr = true
                        }
                        XmlPullParser.TEXT -> if (inValue || inInlineStr) {
                            cellBuf.append(parser.text)
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "v" -> inValue = false
                            "is" -> inInlineStr = false
                            "c" -> {
                                val rawVal = cellBuf.toString().trim()
                                val decoded = when {
                                    cellType == "s" -> {
                                        val sIdx = rawVal.toIntOrNull()
                                        if (sIdx != null && sIdx in sharedStrings.indices) sharedStrings[sIdx] else rawVal
                                    }
                                    else -> rawVal
                                }.replace('\n', ' ')
                                if (decoded.isNotBlank()) rowValues.add(decoded)
                            }
                            "row" -> {
                                if (rowValues.isNotEmpty() && rowCount < 1500) {
                                    out.appendLine(rowValues.joinToString(" | "))
                                    rowCount++
                                }
                            }
                        }
                    }
                    event = parser.next()
                }
                out.appendLine()
            }
            out.toString().trim().take(100_000)
        }.getOrDefault("")
    }

    private fun extractPptxText(file: File): String {
        return runCatching {
            val slides = mutableListOf<Pair<Int, ByteArray>>()
            ZipInputStream(FileInputStream(file)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val norm = entry.name.replace('\\', '/')
                    if (!entry.isDirectory && norm.startsWith("ppt/slides/slide") && norm.endsWith(".xml")) {
                        val num = Regex("slide(\\d+)\\.xml").find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 999
                        slides.add(num to zip.readBytes())
                    }
                    zip.closeEntry()
                }
            }
            val out = StringBuilder()
            slides.sortedBy { it.first }.take(60).forEach { (num, xmlBytes) ->
                val parser = Xml.newPullParser()
                parser.setInput(xmlBytes.inputStream(), "UTF-8")
                val slideSb = StringBuilder()
                var inTextRun = false
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name?.substringAfter(':').orEmpty()
                    when (event) {
                        XmlPullParser.START_TAG -> if (tag == "t") inTextRun = true
                        XmlPullParser.TEXT -> if (inTextRun) slideSb.append(parser.text)
                        XmlPullParser.END_TAG -> when (tag) {
                            "t" -> inTextRun = false
                            "p" -> slideSb.append('\n')
                        }
                    }
                    event = parser.next()
                }
                val cleanSlide = slideSb.toString().trim()
                if (cleanSlide.isNotBlank()) {
                    out.appendLine("[Slide $num]")
                    out.appendLine(cleanSlide)
                    out.appendLine()
                }
            }
            out.toString().trim().take(100_000)
        }.getOrDefault("")
    }

    suspend fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Uri = withContext(Dispatchers.IO) {
        val cleanName = displayName.replace(Regex("[^A-Za-z0-9._\\-]"), "_").ifBlank { "FirechatAI_File" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FirechatAI")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Downloads entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not write file to Downloads.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val appDir = File(downloadsDir, "FirechatAI").apply { mkdirs() }
            val dest = File(appDir, cleanName)
            sourceFile.copyTo(dest, overwrite = true)
            Uri.fromFile(dest)
        }
    }

    suspend fun writeTextToLocalFile(
        context: Context,
        fileName: String,
        content: String
    ): File = withContext(Dispatchers.IO) {
        val clean = fileName.replace(Regex("[^A-Za-z0-9._\\-]"), "_").ifBlank { "document.md" }
        val dir = File(context.filesDir, "studio_docs").apply { mkdirs() }
        val out = File(dir, "${System.currentTimeMillis()}_$clean")
        out.writeText(content, Charsets.UTF_8)
        out
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
