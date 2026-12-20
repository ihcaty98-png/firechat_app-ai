package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.PdfVisualStyle
import com.example.data.model.WebImageResult
import com.example.data.model.WebLinkCardInfo
import com.example.media.PdfSection
import com.example.media.StructuredPdfDocument
import com.example.media.WebSearchAndLinkEngine
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.withMyanmarSupport
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val inlineArtifactJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * Unified Claude Dark Editorial Surface:
 * Calm flat dark surface with a fine minimalist hairline border and zero claymorphism bevels or glow.
 */
@Composable
fun ClaySurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    accentColor: Color = MaterialTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val border = BorderStroke(
        width = 0.8.dp,
        color = accentColor.copy(alpha = if (isDark) 0.36f else 0.42f)
    )
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = surfaceBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = border,
            modifier = modifier
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    } else {
        Surface(
            shape = shape,
            color = surfaceBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = border,
            modifier = modifier
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

/**
 * Inline Chat-Stream Media Progress Box:
 * Appears directly inside the active "Firechat Ai" message turn in a calm Claude dark hairline frame
 * showing prompt/title header, clean 0-100% progress ring, and active rendering stage.
 */
@Composable
fun InlineMediaProgressCard(
    title: String,
    stageLabel: String,
    progress: Float,
    aspectRatioLabel: String = "9:16",
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "inline_media_progress"
    )
    val pct = (animatedProgress * 100).roundToInt().coerceIn(0, 100)
    val cardHeight = when (aspectRatioLabel) {
        "16:9" -> 196.dp
        "1:1" -> 232.dp
        else -> 260.dp
    }
    val primary = MaterialTheme.colorScheme.primary
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val frameBg = if (isDark) Color(0xFF171615) else MaterialTheme.colorScheme.surfaceContainer
    val trackBg = if (isDark) Color(0xFF2B2927) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = MaterialTheme.colorScheme.outline,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_media_progress_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top editorial header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = EditorialSerifFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = primary.copy(alpha = 0.14f),
                        border = BorderStroke(0.6.dp, primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                            modifier = Modifier
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("inline_media_percent_badge")
                        )
                    }
                    Surface(
                        onClick = onCancel,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel media generation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Calm minimalist preview canvas with clean progress ring
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight - 92.dp)
                    .background(frameBg),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 3.5.dp.toPx()
                            drawArc(
                                color = trackBg,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primary,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        StarburstFlameEmblem(size = 24.dp, animateSpin = true)
                    }

                    Text(
                        text = "$pct% Complete",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = StudioMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Clean bottom status & thin linear indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stageLabel.ifBlank { title },
                    style = MaterialTheme.typography.labelMedium.withMyanmarSupport(stageLabel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = primary,
                    trackColor = trackBg
                )
            }
        }
    }
}

/**
 * Inline Web Image Gallery (real HTTP verified photos) + Clickable Website Link Cards with favicons.
 */
@Composable
fun InlineWebGalleryAndLinksCard(
    artifact: MessageArtifactInfo,
    onUseImageInChat: (WebImageResult) -> Unit,
    highlightedCitationIndex: Int? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val failedUrls = remember(artifact.webImages) { mutableStateMapOf<String, Boolean>() }
    var previewImage by remember { mutableStateOf<WebImageResult?>(null) }
    var sourcesExpanded by remember(artifact.webLinks, highlightedCitationIndex) {
        mutableStateOf(highlightedCitationIndex != null || artifact.webLinks.size <= 2)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val visibleImages = artifact.webImages.filter { failedUrls[it.imageUrl] != true }
        if (visibleImages.isNotEmpty()) {
            ClaySurface(
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_web_image_gallery")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Web Images (${visibleImages.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    visibleImages.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                Surface(
                                    onClick = { previewImage = item },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column {
                                        AsyncImage(
                                            model = item.imageUrl,
                                            contentDescription = item.title.ifBlank { "Web photo" },
                                            contentScale = ContentScale.Crop,
                                            onError = { failedUrls[item.imageUrl] = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(126.dp)
                                        )
                                        if (item.title.isNotBlank() || item.sourceDomain.isNotBlank()) {
                                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                                Text(
                                                    text = item.title.ifBlank { item.sourceDomain },
                                                    style = MaterialTheme.typography.labelSmall.withMyanmarSupport(item.title),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                if (item.sourceDomain.isNotBlank()) {
                                                    Text(
                                                        text = item.sourceDomain,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (artifact.webLinks.isNotEmpty()) {
            ClaySurface(
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("searched_sources_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { sourcesExpanded = !sourcesExpanded }
                            .testTag("searched_sources_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Searched ${artifact.webLinks.size} source${if (artifact.webLinks.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (artifact.searchProvider.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = artifact.searchProvider,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (sourcesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (sourcesExpanded) "Collapse sources" else "Expand sources",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (artifact.searchQueries.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            artifact.searchQueries.forEach { query ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "Query: $query",
                                        style = MaterialTheme.typography.labelSmall.withMyanmarSupport(query),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = sourcesExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            artifact.webLinks.forEachIndexed { idx, link ->
                                val citationNum = idx + 1
                                WebsiteLinkPreviewCard(
                                    link = link,
                                    citationIndex = citationNum,
                                    isHighlighted = highlightedCitationIndex == citationNum,
                                    onOpenUrl = { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewImage?.let { img ->
        Dialog(
            onDismissRequest = { previewImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF141312),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = img.title.ifBlank { "Web Image" },
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = img.sourceDomain,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBDB6AC)
                            )
                        }
                        IconButton(onClick = { previewImage = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    AsyncImage(
                        model = img.imageUrl,
                        contentDescription = img.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (img.sourcePageUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(img.sourcePageUrl)))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Source")
                            }
                        }
                        Button(
                            onClick = {
                                onUseImageInChat(img)
                                previewImage = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit in Chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WebsiteLinkPreviewCard(
    link: WebLinkCardInfo,
    citationIndex: Int? = null,
    isHighlighted: Boolean = false,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var faviconFailed by remember(link.domain) { mutableStateOf(false) }
    var ogImageFailed by remember(link.previewImageUrl) { mutableStateOf(false) }
    val faviconUrl = remember(link.domain) { WebSearchAndLinkEngine.faviconUrlForDomain(link.domain) }

    Surface(
        onClick = { onOpenUrl(link.url) },
        shape = RoundedCornerShape(16.dp),
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 0.7.dp,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("website_link_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (citationIndex != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "[$citationIndex]",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!faviconFailed) {
                            AsyncImage(
                                model = faviconUrl,
                                contentDescription = link.domain,
                                contentScale = ContentScale.Crop,
                                onError = { faviconFailed = true },
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = link.domain,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = link.title.ifBlank { link.domain },
                        style = MaterialTheme.typography.titleSmall.withMyanmarSupport(link.title),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = link.domain,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { onOpenUrl(link.url) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Open Website", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                }
            }

            if (link.summary.isNotBlank()) {
                Text(
                    text = link.summary,
                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(link.summary),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!link.previewImageUrl.isNullOrBlank() && !ogImageFailed) {
                AsyncImage(
                    model = link.previewImageUrl,
                    contentDescription = link.title,
                    contentScale = ContentScale.Crop,
                    onError = { ogImageFailed = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
    }
}

/**
 * Interactive Touch-Drag & Edit PDF Artifact Card:
 * Displays crisp RedPdfEmblemIcon, opens full paginated modal or expands inline
 * 1-finger touch-drag & edit layout canvas where blocks snap, resize, re-style & export cleanly.
 */
@Composable
fun InlineInteractivePdfCard(
    artifact: MessageArtifactInfo,
    onOpenFullModal: () -> Unit,
    onDownloadCurrent: () -> Unit,
    onApplyUpdatedDocument: (StructuredPdfDocument, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDiffEditor: (() -> Unit)? = null
) {
    val parsedDoc = remember(artifact.pdfSectionsJson) {
        artifact.pdfSectionsJson?.let { raw ->
            runCatching { inlineArtifactJson.decodeFromString<StructuredPdfDocument>(raw) }.getOrNull()
        }
    }

    var expandedEditor by remember { mutableStateOf(false) }
    var workingDoc by remember(artifact.pdfSectionsJson) { mutableStateOf(parsedDoc) }
    var selectedSectionId by remember { mutableStateOf<String?>(null) }
    var editingSection by remember { mutableStateOf<PdfSection?>(null) }

    val density = LocalDensity.current

    ClaySurface(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("artifact_card_pdf")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenFullModal() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RedPdfEmblemIcon(size = 42.dp)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.title,
                        style = MaterialTheme.typography.titleSmall
                            .copy(fontFamily = EditorialSerifFamily)
                            .withMyanmarSupport(artifact.title),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artifact.subtitle.ifBlank {
                            "PDF · ${artifact.pdfStyle ?: "editorial"} · ${artifact.pageCount} pages"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onDownloadCurrent, modifier = Modifier.testTag("artifact_download_button")) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenFullModal,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview Pages")
                }

                if (workingDoc != null) {
                    OutlinedButton(
                        onClick = { expandedEditor = !expandedEditor },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("toggle_pdf_drag_editor")
                    ) {
                        Icon(
                            imageVector = if (expandedEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (expandedEditor) "Hide Touch Editor" else "Touch-Drag Edit")
                    }
                }

                if (onOpenDiffEditor != null && !artifact.editableContent.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onOpenDiffEditor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("pdf_diff_editor_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Diff & Text")
                    }
                }

                Button(
                    onClick = onDownloadCurrent,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download PDF")
                }
            }

            AnimatedVisibility(visible = expandedEditor && workingDoc != null) {
                val doc = workingDoc ?: return@AnimatedVisibility
                val visibleSections = doc.sections.filterNot { it.deleted }
                val selectedSection = visibleSections.firstOrNull { it.id == selectedSectionId }
                    ?: visibleSections.firstOrNull()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // 5-Style Theme Pills right inside the card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Style:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PdfVisualStyle.entries.forEach { st ->
                            FilterChip(
                                selected = doc.style == st,
                                onClick = { workingDoc = doc.copy(style = st) },
                                label = { Text(st.id, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // A4 Touch-Drag Canvas
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(595f / 720f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAF6EE))
                    ) {
                        val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val pdfToScreenScale = canvasWidthPx / 595f
                        var showCenterGuide by remember { mutableStateOf(false) }

                        if (showCenterGuide) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .width(1.dp)
                                    .fillMaxSize()
                                    .background(Color(0xFFD97757).copy(alpha = 0.7f))
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.labelLarge
                                    .copy(fontFamily = EditorialSerifFamily)
                                    .withMyanmarSupport(doc.title),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F1D1B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            visibleSections.take(5).forEach { sec ->
                                val isSelected = sec.id == (selectedSection?.id)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) Color(0xFFFFEFE8) else Color.White,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 0.8.dp,
                                        color = if (isSelected) Color(0xFFD97757) else Color(0xFFD6CEC2)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset {
                                            IntOffset(
                                                x = (sec.offsetX * pdfToScreenScale).roundToInt(),
                                                y = (sec.offsetY * pdfToScreenScale).roundToInt()
                                            )
                                        }
                                        .pointerInput(sec.id, pdfToScreenScale) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    selectedSectionId = sec.id
                                                },
                                                onDragEnd = { showCenterGuide = false },
                                                onDragCancel = { showCenterGuide = false }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                val currentDoc = workingDoc ?: return@detectDragGestures
                                                val deltaPdfX = dragAmount.x / pdfToScreenScale
                                                val deltaPdfY = dragAmount.y / pdfToScreenScale
                                                val updatedList = currentDoc.sections.map { item ->
                                                    if (item.id == sec.id) {
                                                        val rawX = (item.offsetX + deltaPdfX).coerceIn(-60f, 60f)
                                                        val snappedX = if (abs(rawX) < 4.5f) 0f else rawX
                                                        showCenterGuide = snappedX == 0f
                                                        val rawY = (item.offsetY + deltaPdfY).coerceIn(-36f, 60f)
                                                        item.copy(offsetX = snappedX, offsetY = rawY)
                                                    } else item
                                                }
                                                workingDoc = currentDoc.copy(sections = updatedList)
                                            }
                                        }
                                        .clickable { selectedSectionId = sec.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragIndicator,
                                            contentDescription = "Drag block",
                                            tint = if (isSelected) Color(0xFFD97757) else Color(0xFF9C948A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sec.heading,
                                                style = MaterialTheme.typography.labelMedium
                                                    .withMyanmarSupport(sec.heading),
                                                fontSize = (12f * sec.fontScale).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E1C1A),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (sec.body.isNotBlank()) {
                                                Text(
                                                    text = sec.body,
                                                    style = MaterialTheme.typography.labelSmall
                                                        .withMyanmarSupport(sec.body),
                                                    fontSize = (10f * sec.fontScale).sp,
                                                    fontWeight = if (sec.isBold) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = Color(0xFF4A453F),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Selected block mini editing toolbar
                    if (selectedSection != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { editingSection = selectedSection },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit Text", style = MaterialTheme.typography.labelSmall)
                            }

                            listOf("S" to 0.85f, "M" to 1.0f, "L" to 1.22f).forEach { (lbl, scale) ->
                                FilterChip(
                                    selected = abs(selectedSection.fontScale - scale) < 0.05f,
                                    onClick = {
                                        workingDoc = doc.copy(
                                            sections = doc.sections.map {
                                                if (it.id == selectedSection.id) it.copy(fontScale = scale) else it
                                            }
                                        )
                                    },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }

                            FilterChip(
                                selected = selectedSection.isBold,
                                onClick = {
                                    workingDoc = doc.copy(
                                        sections = doc.sections.map {
                                            if (it.id == selectedSection.id) it.copy(isBold = !it.isBold) else it
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.FormatBold, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("Bold", style = MaterialTheme.typography.labelSmall) }
                            )

                            IconButton(
                                onClick = {
                                    workingDoc = doc.copy(
                                        sections = doc.sections.map {
                                            if (it.id == selectedSection.id) it.copy(offsetX = 0f, offsetY = 0f, fontScale = 1f) else it
                                        }
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset position", modifier = Modifier.size(17.dp))
                            }

                            if (visibleSections.size > 1) {
                                IconButton(
                                    onClick = {
                                        workingDoc = doc.copy(
                                            sections = doc.sections.map {
                                                if (it.id == selectedSection.id) it.copy(deleted = true) else it
                                            }
                                        )
                                        selectedSectionId = null
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete block",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onApplyUpdatedDocument(doc, false) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save PDF Layout")
                        }
                        Button(
                            onClick = { onApplyUpdatedDocument(doc, true) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Download")
                        }
                    }
                }
            }
        }
    }

    editingSection?.let { target ->
        var headingDraft by remember(target.id) { mutableStateOf(target.heading) }
        var bodyDraft by remember(target.id) { mutableStateOf(target.body) }
        AlertDialog(
            onDismissRequest = { editingSection = null },
            title = { Text("Edit PDF Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = headingDraft,
                        onValueChange = { headingDraft = it },
                        label = { Text("Heading") },
                        textStyle = MaterialTheme.typography.bodyMedium.withMyanmarSupport(headingDraft),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bodyDraft,
                        onValueChange = { bodyDraft = it },
                        label = { Text("Paragraph Content") },
                        textStyle = MaterialTheme.typography.bodyMedium.withMyanmarSupport(bodyDraft),
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val doc = workingDoc
                        if (doc != null) {
                            workingDoc = doc.copy(
                                sections = doc.sections.map { sec ->
                                    if (sec.id == target.id) {
                                        sec.copy(
                                            heading = headingDraft.trim().ifBlank { sec.heading },
                                            body = bodyDraft
                                        )
                                    } else sec
                                }
                            )
                        }
                        editingSection = null
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { editingSection = null }) { Text("Cancel") }
            }
        )
    }
}
