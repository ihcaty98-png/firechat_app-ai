package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.media.CodeExecutionResult
import com.example.media.CodeInterpreterEngine
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import kotlinx.coroutines.delay

sealed interface MessageContentSegment {
    data class EditorialText(val text: String) : MessageContentSegment
    data class CodeBlock(val language: String, val code: String) : MessageContentSegment
}

data class ArtifactPayload(
    val title: String,
    val language: String,
    val sourceCode: String,
    val previewHtml: String?,
    val isRunnableWeb: Boolean,
    val id: String = "art_${(title + "_" + language).hashCode()}",
    val mimeType: String = classifyArtifactMimeType(language, sourceCode).mimeType,
    val version: Int = 1
)

fun parseClaudeSegments(rawText: String): List<MessageContentSegment> {
    if (rawText.isBlank()) return emptyList()
    val segments = mutableListOf<MessageContentSegment>()
    val regex = Regex("""```([A-Za-z0-9_+\-]*)\s*\n([\s\S]*?)```""")
    var lastIndex = 0

    for (match in regex.findAll(rawText)) {
        val before = rawText.substring(lastIndex, match.range.first).trim()
        if (before.isNotEmpty()) {
            segments.add(MessageContentSegment.EditorialText(cleanEditorialMarkdown(before)))
        }
        val lang = match.groupValues[1].trim().ifBlank { "text" }
        val code = match.groupValues[2].trimEnd()
        if (code.isNotBlank()) {
            segments.add(MessageContentSegment.CodeBlock(lang, code))
        }
        lastIndex = match.range.last + 1
    }

    val tail = rawText.substring(lastIndex).trim()
    if (tail.isNotEmpty()) {
        // Handle unclosed streaming fence cleanly without showing literal ``` backticks
        val unclosedIdx = tail.indexOf("```")
        if (unclosedIdx >= 0) {
            val beforeFence = tail.substring(0, unclosedIdx).trim()
            if (beforeFence.isNotEmpty()) {
                segments.add(MessageContentSegment.EditorialText(cleanEditorialMarkdown(beforeFence)))
            }
            val afterFence = tail.substring(unclosedIdx + 3)
            val nl = afterFence.indexOf('\n')
            val lang = if (nl >= 0) afterFence.substring(0, nl).trim().ifBlank { "code" } else "code"
            val code = if (nl >= 0) afterFence.substring(nl + 1).trimEnd() else ""
            if (code.isNotEmpty()) {
                segments.add(MessageContentSegment.CodeBlock(lang, code))
            }
        } else {
            segments.add(MessageContentSegment.EditorialText(cleanEditorialMarkdown(tail)))
        }
    }

    return segments
}

private fun cleanEditorialMarkdown(text: String): String {
    return text
        .replace("```", "")
        .trim()
}

fun cleanPlainTextForCopy(rawText: String): String {
    return rawText
        .replace(Regex("""```[A-Za-z0-9_+\-]*\n?"""), "")
        .replace("```", "")
        .replace("**", "")
        .lines()
        .joinToString("\n") { line ->
            val t = line.trimStart()
            when {
                t.startsWith("> ") -> t.removePrefix("> ")
                t.startsWith("### ") -> t.removePrefix("### ")
                t.startsWith("## ") -> t.removePrefix("## ")
                t.startsWith("# ") -> t.removePrefix("# ")
                else -> line
            }
        }
        .trim()
}

private val PROMPT_FENCE_LANGS = setOf(
    "prompt",
    "prompt-box",
    "promptbox",
    "image-prompt",
    "video-prompt",
    "veo-prompt"
)

fun extractArtifactFromSegments(segments: List<MessageContentSegment>): ArtifactPayload? {
    val codeBlocks = segments.filterIsInstance<MessageContentSegment.CodeBlock>()
        .filterNot { it.language.lowercase() in PROMPT_FENCE_LANGS }
    if (codeBlocks.isEmpty()) return null

    val htmlOrRenderableBlock = codeBlocks.firstOrNull { block ->
        classifyArtifactMimeType(block.language, block.code) != ArtifactMimeType.TEXT
    }

    if (htmlOrRenderableBlock != null) {
        val detectedType = classifyArtifactMimeType(htmlOrRenderableBlock.language, htmlOrRenderableBlock.code)
        val cssBlocks = if (detectedType == ArtifactMimeType.HTML) {
            codeBlocks.filter { it.language.equals("css", ignoreCase = true) }
        } else emptyList()
        val jsBlocks = if (detectedType == ArtifactMimeType.HTML) {
            codeBlocks.filter {
                it.language.equals("js", ignoreCase = true) ||
                    it.language.equals("javascript", ignoreCase = true)
            }
        } else emptyList()
        val extraCss = cssBlocks.joinToString("\n") { it.code }
        val extraJs = jsBlocks.joinToString("\n") { it.code }
        val combinedSource = if (detectedType == ArtifactMimeType.HTML) {
            buildString {
                append(htmlOrRenderableBlock.code)
                if (extraCss.isNotBlank()) append("\n<style>\n$extraCss\n</style>")
                if (extraJs.isNotBlank()) append("\n<script>\n$extraJs\n</script>")
            }
        } else {
            htmlOrRenderableBlock.code
        }
        val previewHtml = buildArtifactPreviewHtml(detectedType, combinedSource)
        val titleMatch = Regex("""<title>(.*?)</title>""", RegexOption.IGNORE_CASE).find(htmlOrRenderableBlock.code)
        val defaultTitle = when (detectedType) {
            ArtifactMimeType.REACT -> "Interactive React App"
            ArtifactMimeType.MERMAID -> "Mermaid Diagram"
            ArtifactMimeType.SVG -> "SVG Vector Artwork"
            ArtifactMimeType.MARKDOWN -> "Formatted Document"
            ArtifactMimeType.HTML -> "Interactive Web Artifact"
            ArtifactMimeType.TEXT -> "Code Artifact"
        }
        val title = titleMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() } ?: defaultTitle
        return ArtifactPayload(
            title = title,
            language = htmlOrRenderableBlock.language.uppercase(),
            sourceCode = combinedSource,
            previewHtml = previewHtml,
            isRunnableWeb = !previewHtml.isNullOrBlank(),
            mimeType = detectedType.mimeType
        )
    }

    // Check if there are substantial JS/CSS/Python/Kotlin/JSON scripts worth opening as an Artifact
    val largest = codeBlocks.maxByOrNull { it.code.length } ?: return null
    if (largest.code.lines().size >= 8 || largest.code.length >= 260) {
        val langLabel = largest.language.uppercase()
        return ArtifactPayload(
            title = "$langLabel Studio Script",
            language = langLabel,
            sourceCode = largest.code,
            previewHtml = null,
            isRunnableWeb = false,
            mimeType = classifyArtifactMimeType(largest.language, largest.code).mimeType
        )
    }
    return null
}

@Composable
fun ClaudeEditorialContent(
    rawText: String,
    isStreaming: Boolean = false,
    isProChat: Boolean = true,
    codeExecutionResults: Map<String, CodeExecutionResult> = emptyMap(),
    runningCodeBlockKeys: Set<String> = emptySet(),
    onRunCodeBlock: (blockKey: String, language: String, code: String) -> Unit = { _, _, _ -> },
    onCitationClick: (Int) -> Unit = {},
    onOpenArtifact: (ArtifactPayload) -> Unit
) {
    val segments = remember(rawText) { parseClaudeSegments(rawText) }
    val artifact = remember(segments, isStreaming) {
        if (isStreaming) null else extractArtifactFromSegments(segments)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (segments.isEmpty()) {
            Text(
                text = if (isStreaming) "Thinking…" else rawText,
                style = MaterialTheme.typography.bodyLarge.withMyanmarSupport(rawText),
                color = MaterialTheme.colorScheme.onBackground
            )
        } else {
            segments.forEachIndexed { segIdx, seg ->
                when (seg) {
                    is MessageContentSegment.EditorialText -> {
                        val blocks = remember(seg.text) { parseEditorialBlocks(seg.text) }
                        val sections = remember(blocks, isProChat) {
                            groupEditorialSections(blocks, enableFraming = isProChat)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            sections.forEach { section ->
                                when (section) {
                                    is EditorialSection.MarkdownTableSection -> {
                                        StyledMarkdownTable(
                                            headers = section.headers,
                                            rows = section.rows
                                        )
                                    }
                                    is EditorialSection.PromptBoxSection -> {
                                        StyledPromptCopyBox(
                                            title = section.title,
                                            promptText = section.body
                                        )
                                    }
                                    is EditorialSection.FramedSection -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp, bottom = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!section.heading.isNullOrBlank()) {
                                                val isMajor = section.headingLevel <= 2
                                                Text(
                                                    text = formatInlineEditorialText(
                                                        section.heading,
                                                        codeBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        accentColor = MaterialTheme.colorScheme.primary,
                                                        onCitationClick = onCitationClick
                                                    ),
                                                    style = if (isMajor) {
                                                        MaterialTheme.typography.titleLarge.copy(
                                                            fontFamily = EditorialSerifFamily,
                                                            fontWeight = FontWeight.SemiBold
                                                        ).withMyanmarSupport(section.heading)
                                                    } else {
                                                        MaterialTheme.typography.titleMedium.copy(
                                                            fontFamily = EditorialSerifFamily,
                                                            fontWeight = FontWeight.SemiBold
                                                        ).withMyanmarSupport(section.heading)
                                                    },
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                            section.lines.forEach { line ->
                                                EditorialSingleLineRow(line = line, onCitationClick = onCitationClick)
                                            }
                                        }
                                    }
                                    is EditorialSection.PlainLines -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            section.lines.forEach { line ->
                                                EditorialSingleLineRow(line = line, onCitationClick = onCitationClick)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is MessageContentSegment.CodeBlock -> {
                        if (seg.language.lowercase() in PROMPT_FENCE_LANGS) {
                            StyledPromptCopyBox(
                                title = seg.language.replace('-', ' ').uppercase(),
                                promptText = seg.code
                            )
                        } else {
                            if (!isStreaming && seg.language.equals("svg", ignoreCase = true) && seg.code.contains("<svg", ignoreCase = true)) {
                                InlineSvgFigurePreviewCard(svgMarkup = seg.code)
                            }
                            val blockKey = remember(segIdx, seg.language, seg.code) {
                                "${segIdx}_${seg.language.lowercase()}_${seg.code.hashCode()}"
                            }
                            StyledClaudeCodeBlock(
                                language = seg.language,
                                code = seg.code,
                                blockKey = blockKey,
                                isStreaming = isStreaming,
                                isRunning = blockKey in runningCodeBlockKeys,
                                executionResult = codeExecutionResults[blockKey],
                                onRunCode = { onRunCodeBlock(blockKey, seg.language, seg.code) }
                            )
                        }
                    }
                }
            }
        }

        if (artifact != null) {
            ArtifactPreviewCard(
                artifact = artifact,
                onClick = { onOpenArtifact(artifact) }
            )
        }
    }
}

@Composable
fun InlineSvgFigurePreviewCard(svgMarkup: String) {
    val wrappedHtml = remember(svgMarkup) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            body { margin: 0; padding: 12px; background: #181715; display: flex; justify-content: center; align-items: center; }
            svg { max-width: 100%; height: auto; }
          </style>
        </head>
        <body>$svgMarkup</body>
        </html>
        """.trimIndent()
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF181715),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Text(
                text = "Geometry Figure Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        loadDataWithBaseURL(null, wrappedHtml, "text/html", "UTF-8", null)
                    }
                },
                update = { wv ->
                    wv.loadDataWithBaseURL(null, wrappedHtml, "text/html", "UTF-8", null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
        }
    }
}

@Composable
fun StyledClaudeCodeBlock(
    language: String,
    code: String,
    blockKey: String = "",
    isStreaming: Boolean = false,
    isRunning: Boolean = false,
    executionResult: CodeExecutionResult? = null,
    onRunCode: () -> Unit = {}
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    var terminalExpanded by remember(executionResult) { mutableStateOf(true) }
    val isRunnable = remember(language) { CodeInterpreterEngine.isRunnableLanguage(language) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF141312),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1C1A))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA8A29A),
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isRunnable && !isStreaming) {
                        TextButton(
                            onClick = onRunCode,
                            enabled = !isRunning,
                            modifier = Modifier.testTag("run_code_button_${blockKey.take(24)}")
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = EmeraldSuccess
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Run code",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRunning) "Running…" else "Run Code",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            copyTextToClipboard(context, language, code)
                            copied = true
                        }
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy code",
                            tint = if (copied) EmeraldSuccess else Color(0xFFD9D5CE),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (copied) "Copied ✓" else "Copy",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (copied) EmeraldSuccess else Color(0xFFD9D5CE)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF2E2B28))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = code,
                    fontFamily = StudioMonoFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFFEDEAE4)
                )
            }

            if (executionResult != null) {
                HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF2E2B28))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E0D0C))
                        .padding(12.dp)
                        .testTag("code_execution_terminal_${blockKey.take(24)}"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = if (executionResult.success) EmeraldSuccess else CrimsonError,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${executionResult.runtimeLabel} · ${executionResult.durationMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (executionResult.success) EmeraldSuccess else CrimsonError,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { terminalExpanded = !terminalExpanded }) {
                            Text(
                                text = if (terminalExpanded) "Hide" else "Output",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA8A29A)
                            )
                        }
                    }
                    if (terminalExpanded) {
                        if (executionResult.stdout.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = executionResult.stdout,
                                    fontFamily = StudioMonoFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = Color(0xFFDFDBD3)
                                )
                            }
                        }
                        if (executionResult.stderr.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = executionResult.stderr,
                                    fontFamily = StudioMonoFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = CrimsonError
                                )
                            }
                        }
                        if (executionResult.generatedFiles.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                executionResult.generatedFiles.forEach { filePath ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF23211E)
                                    ) {
                                        Text(
                                            text = filePath.substringAfterLast('/'),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD9D5CE),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StyledPromptCopyBox(
    title: String,
    promptText: String
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF141312),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1C1A))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title.ifBlank { "PROMPT" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = {
                        copyTextToClipboard(context, title.ifBlank { "Prompt" }, promptText.trim())
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy prompt",
                        tint = if (copied) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (copied) "Copied ✓" else "Copy",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copied) EmeraldSuccess else MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF2E2B28))

            Text(
                text = promptText.trim(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 22.sp
                ).withMyanmarSupport(promptText),
                color = Color(0xFFF3EFE8),
                softWrap = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            )
        }
    }
}

@Composable
fun ArtifactPreviewCard(
    artifact: ArtifactPayload,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandLogoImage(
                resId = R.drawable.ic_brand_claude,
                contentDescription = "Artifact",
                size = 32.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artifact.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (artifact.isRunnableWeb) {
                        "Artifact · Tap to open Live Preview"
                    } else {
                        "${artifact.language} Artifact · Tap to open"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (artifact.isRunnableWeb) Icons.Rounded.PlayArrow else Icons.Rounded.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (artifact.isRunnableWeb) "Preview" else "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactViewerDialog(
    artifact: ArtifactPayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(artifact) {
        mutableIntStateOf(if (artifact.isRunnableWeb) 0 else 1)
    }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrandLogoImage(
                                resId = R.drawable.ic_brand_claude,
                                contentDescription = null,
                                size = 24.dp
                            )
                            Column {
                                Text(
                                    text = artifact.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Firechat Ai Artifact",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                copyTextToClipboard(context, artifact.title, artifact.sourceCode)
                                copied = true
                            }
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (copied) "Copied ✓" else "Copy")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Artifact")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (artifact.isRunnableWeb && !artifact.previewHtml.isNullOrBlank()) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Live Preview") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Source Code") }
                        )
                    }
                }

                if (selectedTab == 0 && artifact.isRunnableWeb && !artifact.previewHtml.isNullOrBlank()) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                loadDataWithBaseURL(
                                    "https://firechat.local/",
                                    artifact.previewHtml,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(
                                "https://firechat.local/",
                                artifact.previewHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF141312))
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Text(
                            text = artifact.sourceCode,
                            fontFamily = StudioMonoFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFFEDEAE4)
                        )
                    }
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private val INLINE_TOKEN_REGEX = Regex("""(\*\*[^*\n]+?\*\*|`[^`\n]+?`|\*[^*\n]+?\*|\[\d{1,2}\](?!\())""")
private val NUMBERED_LIST_REGEX = Regex("""^(\d+[.)])\s+(.*)$""")

private fun formatInlineEditorialText(
    raw: String,
    codeBg: Color,
    accentColor: Color,
    onCitationClick: (Int) -> Unit = {}
): AnnotatedString {
    if (!raw.contains('*') && !raw.contains('`') && !raw.contains('[')) return AnnotatedString(raw)
    return buildAnnotatedString {
        var cursor = 0
        for (match in INLINE_TOKEN_REGEX.findAll(raw)) {
            if (match.range.first > cursor) {
                append(raw.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(token.substring(2, token.length - 2))
                    }
                }
                token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = StudioMonoFamily,
                            background = codeBg,
                            color = accentColor,
                            fontSize = 13.5.sp
                        )
                    ) {
                        append(" ${token.substring(1, token.length - 1)} ")
                    }
                }
                token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(token.substring(1, token.length - 1))
                    }
                }
                token.startsWith("[") && token.endsWith("]") -> {
                    val idx = token.substring(1, token.length - 1).toIntOrNull()
                    if (idx != null) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "citation_$idx",
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = accentColor,
                                        background = codeBg,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        textDecoration = TextDecoration.None
                                    )
                                ),
                                linkInteractionListener = { onCitationClick(idx) }
                            )
                        ) {
                            append(" $token ")
                        }
                    } else {
                        append(token)
                    }
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            append(raw.substring(cursor))
        }
    }
}

@Composable
private fun EditorialSingleLineRow(
    line: String,
    onCitationClick: (Int) -> Unit = {}
) {
    val trimmed = line.trim()
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val accentColor = MaterialTheme.colorScheme.primary
    val numberedMatch = NUMBERED_LIST_REGEX.matchEntire(trimmed)
    when {
        trimmed.isEmpty() -> Spacer(modifier = Modifier.height(4.dp))
        trimmed.startsWith("#") -> {
            val headingText = trimmed.replace(Regex("""^#{1,6}\s*"""), "")
            val isMajor = trimmed.startsWith("# ") || trimmed.startsWith("## ")
            Text(
                text = formatInlineEditorialText(headingText, codeBg, accentColor, onCitationClick),
                style = if (isMajor) {
                    MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = EditorialSerifFamily,
                        fontWeight = FontWeight.SemiBold
                    ).withMyanmarSupport(headingText)
                } else {
                    MaterialTheme.typography.titleMedium.copy(
                        fontFamily = EditorialSerifFamily,
                        fontWeight = FontWeight.SemiBold
                    ).withMyanmarSupport(headingText)
                },
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
        }
        trimmed.startsWith(">") -> {
            val calloutText = trimmed.removePrefix(">").trim()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(20.dp)
                        .background(
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            RoundedCornerShape(2.dp)
                        )
                )
                Text(
                    text = formatInlineEditorialText(calloutText, codeBg, accentColor, onCitationClick),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp)
                        .withMyanmarSupport(calloutText),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        trimmed.startsWith("✓") || trimmed.startsWith("✗") -> {
            val isCheck = trimmed.startsWith("✓")
            val body = trimmed.drop(1).trim()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = if (isCheck) "✓" else "✗",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isCheck) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    text = formatInlineEditorialText(body, codeBg, accentColor, onCitationClick),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp)
                        .withMyanmarSupport(body),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        numberedMatch != null -> {
            val numLabel = numberedMatch.groupValues[1]
            val itemBody = numberedMatch.groupValues[2].trim()
            Row(
                modifier = Modifier.padding(start = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = numLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatInlineEditorialText(itemBody, codeBg, accentColor, onCitationClick),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp)
                        .withMyanmarSupport(itemBody),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        trimmed.startsWith("- ") || trimmed.startsWith("• ") || trimmed.startsWith("* ") -> {
            val bulletBody = trimmed.drop(2).trim()
            Row(
                modifier = Modifier.padding(start = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatInlineEditorialText(bulletBody, codeBg, accentColor, onCitationClick),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp)
                        .withMyanmarSupport(bulletBody),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        else -> {
            Text(
                text = formatInlineEditorialText(line, codeBg, accentColor, onCitationClick),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp)
                    .withMyanmarSupport(line),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

private sealed interface EditorialBlock {
    data class SingleLine(val text: String) : EditorialBlock
    data class MarkdownTable(val headers: List<String>, val rows: List<List<String>>) : EditorialBlock
    data class PromptBox(val title: String, val body: String) : EditorialBlock
}

private sealed interface EditorialSection {
    data class PlainLines(val lines: List<String>) : EditorialSection
    data class FramedSection(
        val heading: String?,
        val headingLevel: Int,
        val lines: List<String>
    ) : EditorialSection
    data class MarkdownTableSection(val headers: List<String>, val rows: List<List<String>>) : EditorialSection
    data class PromptBoxSection(val title: String, val body: String) : EditorialSection
}

private val TABLE_DIVIDER_REGEX = Regex("""^\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?$""")
private val PROMPT_LABEL_REGEX = Regex(
    """^(?:\*\*)?((?:Image\s+|Video\s+|Veo\s+|Midjourney\s+|Sora\s+|AI\s+)?Prompt)(?:\*\*)?:\s*(?:\*\*)?(.*)$""",
    RegexOption.IGNORE_CASE
)

private fun parseMarkdownTableRow(line: String): List<String> {
    var trimmed = line.trim()
    if (trimmed.startsWith("|")) trimmed = trimmed.drop(1)
    if (trimmed.endsWith("|")) trimmed = trimmed.dropLast(1)
    return trimmed.split("|").map { it.trim() }
}

private fun parseEditorialBlocks(text: String): List<EditorialBlock> {
    val lines = text.lines()
    val result = mutableListOf<EditorialBlock>()
    var i = 0
    while (i < lines.size) {
        val current = lines[i]
        val trimmed = current.trim()
        val next = lines.getOrNull(i + 1)?.trim().orEmpty()
        if (current.contains("|") && next.isNotEmpty() && TABLE_DIVIDER_REGEX.matches(next)) {
            val headers = parseMarkdownTableRow(current)
            val rows = mutableListOf<List<String>>()
            var j = i + 2
            while (j < lines.size) {
                val rowLine = lines[j].trim()
                if (rowLine.isEmpty() || !rowLine.contains("|")) break
                val cells = parseMarkdownTableRow(rowLine)
                val padded = List(headers.size) { idx -> cells.getOrElse(idx) { "" } }
                rows.add(padded)
                j++
            }
            if (headers.isNotEmpty()) {
                result.add(EditorialBlock.MarkdownTable(headers, rows))
                i = j
                continue
            }
        }
        val promptMatch = PROMPT_LABEL_REGEX.matchEntire(trimmed)
        if (promptMatch != null) {
            val rawLabel = promptMatch.groupValues[1].trim().uppercase()
            var inlineBody = promptMatch.groupValues[2].trim().trim('"')
            val bodyLines = mutableListOf<String>()
            if (inlineBody.isNotEmpty()) {
                bodyLines.add(inlineBody)
            }
            var j = i + 1
            while (j < lines.size) {
                val cand = lines[j].trim()
                if (cand.isEmpty()) {
                    if (bodyLines.isEmpty()) {
                        j++
                        continue
                    } else {
                        break
                    }
                }
                if (cand.startsWith("#") ||
                    PROMPT_LABEL_REGEX.matches(cand) ||
                    cand.startsWith("- ") ||
                    cand.startsWith("• ") ||
                    NUMBERED_LIST_REGEX.matches(cand) ||
                    cand.contains("|")
                ) {
                    break
                }
                bodyLines.add(cand)
                j++
            }
            val combinedBody = bodyLines.joinToString("\n").trim()
            if (combinedBody.length >= 12) {
                result.add(EditorialBlock.PromptBox(rawLabel, combinedBody))
                i = j
                continue
            }
        }
        result.add(EditorialBlock.SingleLine(current))
        i++
    }
    return result
}

private fun groupEditorialSections(
    blocks: List<EditorialBlock>,
    enableFraming: Boolean
): List<EditorialSection> {
    if (!enableFraming) {
        val out = mutableListOf<EditorialSection>()
        val buf = mutableListOf<String>()
        for (b in blocks) {
            when (b) {
                is EditorialBlock.MarkdownTable -> {
                    if (buf.isNotEmpty()) {
                        out.add(EditorialSection.PlainLines(buf.toList()))
                        buf.clear()
                    }
                    out.add(EditorialSection.MarkdownTableSection(b.headers, b.rows))
                }
                is EditorialBlock.PromptBox -> {
                    if (buf.isNotEmpty()) {
                        out.add(EditorialSection.PlainLines(buf.toList()))
                        buf.clear()
                    }
                    out.add(EditorialSection.PromptBoxSection(b.title, b.body))
                }
                is EditorialBlock.SingleLine -> buf.add(b.text)
            }
        }
        if (buf.isNotEmpty()) out.add(EditorialSection.PlainLines(buf.toList()))
        return out
    }

    val hasStructuredContent = blocks.any { block ->
        when (block) {
            is EditorialBlock.MarkdownTable,
            is EditorialBlock.PromptBox -> true
            is EditorialBlock.SingleLine -> {
                val t = block.text.trim()
                t.startsWith("#") ||
                    t.startsWith("✓") ||
                    t.startsWith("✗") ||
                    t.startsWith("Step ", ignoreCase = true) ||
                    Regex("""^\d+[.)]\s+.*""").matches(t) ||
                    t.contains("Cue Card", ignoreCase = true) ||
                    t.contains("Sample Answer", ignoreCase = true)
            }
        }
    }
    if (!hasStructuredContent) {
        val out = mutableListOf<EditorialSection>()
        val buf = mutableListOf<String>()
        for (b in blocks) {
            when (b) {
                is EditorialBlock.MarkdownTable -> {
                    if (buf.isNotEmpty()) {
                        out.add(EditorialSection.PlainLines(buf.toList()))
                        buf.clear()
                    }
                    out.add(EditorialSection.MarkdownTableSection(b.headers, b.rows))
                }
                is EditorialBlock.PromptBox -> {
                    if (buf.isNotEmpty()) {
                        out.add(EditorialSection.PlainLines(buf.toList()))
                        buf.clear()
                    }
                    out.add(EditorialSection.PromptBoxSection(b.title, b.body))
                }
                is EditorialBlock.SingleLine -> buf.add(b.text)
            }
        }
        if (buf.isNotEmpty()) out.add(EditorialSection.PlainLines(buf.toList()))
        return out
    }

    val result = mutableListOf<EditorialSection>()
    var currentHeading: String? = null
    var currentHeadingLevel = 2
    val buffer = mutableListOf<String>()

    fun flushBuffer() {
        val cleaned = buffer.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (currentHeading != null || cleaned.isNotEmpty()) {
            val isStructuredChunk = currentHeading != null || cleaned.any { line ->
                val t = line.trim()
                t.startsWith("✓") || t.startsWith("✗") ||
                    t.startsWith("Step ", ignoreCase = true) ||
                    Regex("""^\d+[.)]\s+.*""").matches(t)
            }
            if (isStructuredChunk) {
                result.add(EditorialSection.FramedSection(currentHeading, currentHeadingLevel, cleaned))
            } else {
                result.add(EditorialSection.PlainLines(cleaned))
            }
        }
        currentHeading = null
        currentHeadingLevel = 2
        buffer.clear()
    }

    for (block in blocks) {
        when (block) {
            is EditorialBlock.MarkdownTable -> {
                flushBuffer()
                result.add(EditorialSection.MarkdownTableSection(block.headers, block.rows))
            }
            is EditorialBlock.PromptBox -> {
                flushBuffer()
                result.add(EditorialSection.PromptBoxSection(block.title, block.body))
            }
            is EditorialBlock.SingleLine -> {
                val trimmed = block.text.trim()
                if (trimmed.startsWith("#")) {
                    flushBuffer()
                    val hashes = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                    currentHeading = trimmed.replace(Regex("""^#{1,6}\s*"""), "")
                    currentHeadingLevel = hashes
                } else {
                    buffer.add(block.text)
                }
            }
        }
    }
    flushBuffer()
    return result
}

@Composable
private fun StyledMarkdownTable(
    headers: List<String>,
    rows: List<List<String>>
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val colCount = headers.size.coerceAtLeast(1)
    val cellWidth = when {
        colCount <= 2 -> 162.dp
        colCount == 3 -> 136.dp
        else -> 124.dp
    }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1500)
            copied = false
        }
    }

    ClaySurface(
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TABLE · ${rows.size} ROWS",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = StudioMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
            TextButton(
                onClick = {
                    val markdown = buildString {
                        appendLine("| ${headers.joinToString(" | ")} |")
                        appendLine("| ${headers.joinToString(" | ") { "---" }} |")
                        rows.forEach { r ->
                            appendLine("| ${r.joinToString(" | ")} |")
                        }
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Markdown Table", markdown))
                    copied = true
                },
                modifier = Modifier.height(28.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Table",
                    modifier = Modifier.size(13.dp),
                    tint = if (copied) EmeraldSuccess else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (copied) "Copied" else "Copy Table",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copied) EmeraldSuccess else MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider(
            thickness = 0.7.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(vertical = 9.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                headers.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelLarge.withMyanmarSupport(h),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(cellWidth)
                    )
                }
            }
            rows.forEachIndexed { idx, row ->
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
                Row(
                    modifier = Modifier
                        .background(
                            if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.35f)
                            else Color.Transparent
                        )
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    row.forEach { cell ->
                        Text(
                            text = cell,
                            style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(cell),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.width(cellWidth)
                        )
                    }
                }
            }
        }
    }
}

