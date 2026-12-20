package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.AgentStepItem
import com.example.data.model.AgentStepStatus
import com.example.data.model.ChatErrorPayload
import com.example.data.model.CommandApprovalKind
import com.example.data.model.CommandApprovalPayload
import com.example.data.model.CommandApprovalStatus
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.MessageArtifactType
import com.example.data.model.PermissionDecisionStatus
import com.example.data.model.PhonePermissionPayload
import com.example.data.model.ProDiagnosticPayload
import com.example.data.model.VideoBorderStyle
import com.example.data.model.VideoColorGrade
import com.example.data.model.VideoEditSpec
import com.example.data.model.WorkspaceBrowserPayload
import com.example.data.model.WorkspaceConfig
import com.example.data.model.WorkspaceFileEntry
import com.example.media.ImageMemoryHelper
import com.example.media.PhoneAndAgentBridgeEngine
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.withMyanmarSupport
import kotlinx.serialization.json.Json
import java.io.File

private val artifactJsonParser = Json { ignoreUnknownKeys = true }

@Composable
fun AgentStepTimelineCard(
    steps: List<AgentStepItem>,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) return
    var expanded by remember(steps.size) { mutableStateOf(initiallyExpanded) }
    val doneCount = steps.count { it.status == AgentStepStatus.DONE }
    val allDone = doneCount == steps.size
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("agent_step_timeline_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!allDone) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.8.dp,
                        color = primaryColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Steps complete",
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (allDone) "Execution Trace ($doneCount/${steps.size})" else "Running Steps ($doneCount/${steps.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = StudioMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    steps.forEach { step ->
                        val bulletColor = when (step.status) {
                            AgentStepStatus.DONE -> EmeraldSuccess
                            AgentStepStatus.ACTIVE -> primaryColor
                            AgentStepStatus.ERROR -> MaterialTheme.colorScheme.error
                            AgentStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                when (step.status) {
                                    AgentStepStatus.DONE -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Done",
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    AgentStepStatus.ACTIVE -> CircularProgressIndicator(
                                        modifier = Modifier.size(11.dp),
                                        strokeWidth = 1.6.dp,
                                        color = primaryColor
                                    )
                                    AgentStepStatus.ERROR -> Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Failed",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    AgentStepStatus.PENDING -> Text(
                                        text = "○",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = bulletColor
                                    )
                                }
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(step.title),
                                    fontWeight = if (step.status == AgentStepStatus.ACTIVE) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (step.status == AgentStepStatus.PENDING) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (step.detail.isNotBlank()) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 1.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "└",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = StudioMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                    )
                                    Text(
                                        text = step.detail,
                                        style = MaterialTheme.typography.labelSmall.withMyanmarSupport(step.detail),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
fun DownloadableArtifactCard(
    artifact: MessageArtifactInfo,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (artifact.type) {
        MessageArtifactType.PDF -> Icons.Rounded.PictureAsPdf
        MessageArtifactType.SKILL -> Icons.Rounded.Extension
        MessageArtifactType.EDITABLE_DOC -> Icons.Rounded.Description
        MessageArtifactType.VIDEO -> Icons.Rounded.VideoLibrary
        MessageArtifactType.WEB_BUNDLE -> Icons.Rounded.Description
        MessageArtifactType.PRO_DIAGNOSTIC -> Icons.Rounded.AutoFixHigh
        MessageArtifactType.PHONE_PERMISSION -> Icons.Rounded.Security
        MessageArtifactType.ADB_WORKSPACE -> Icons.Rounded.PhonelinkSetup
        MessageArtifactType.COMMAND_APPROVAL -> Icons.Rounded.Terminal
        MessageArtifactType.WORKSPACE_BROWSER -> Icons.Rounded.Folder
        MessageArtifactType.ANIMATED_REEL -> Icons.Rounded.MovieCreation
        MessageArtifactType.INTERACTIVE_WORKSPACE -> Icons.Rounded.AutoFixHigh
        MessageArtifactType.ACETATE_LIGHT_TABLE -> Icons.Rounded.AutoFixHigh
        MessageArtifactType.STICKER_PRESS -> Icons.Rounded.Extension
        MessageArtifactType.OMNI_TRANSITION -> Icons.Rounded.MovieCreation
        MessageArtifactType.TEAM_RUN -> Icons.Rounded.Groups
        MessageArtifactType.ERROR -> Icons.Rounded.ErrorOutline
    }
    val accent = when (artifact.type) {
        MessageArtifactType.PDF -> Color(0xFFE51A1A)
        MessageArtifactType.SKILL -> EmeraldSuccess
        MessageArtifactType.PRO_DIAGNOSTIC -> Color(0xFF7C3AED)
        MessageArtifactType.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }

    ClaySurface(
        onClick = onOpen,
        cornerRadius = 18.dp,
        accentColor = accent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("artifact_card_${artifact.type.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (artifact.type == MessageArtifactType.PDF) {
                RedPdfEmblemIcon(size = 44.dp)
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = artifact.type.name,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artifact.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = EditorialSerifFamily),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = artifact.subtitle.ifBlank {
                        when (artifact.type) {
                            MessageArtifactType.PDF -> "PDF · ${artifact.pdfStyle ?: "editorial"} · ${artifact.pageCount} pages"
                            MessageArtifactType.SKILL -> "Skill · Markdown Package"
                            MessageArtifactType.EDITABLE_DOC -> "Document · Tap to Edit & Diff"
                            MessageArtifactType.VIDEO -> "MP4 Video"
                            MessageArtifactType.WEB_BUNDLE -> "Web Results & Links"
                            MessageArtifactType.PRO_DIAGNOSTIC -> "Pro Diagnostic Analysis"
                            MessageArtifactType.PHONE_PERMISSION -> "Phone & File Permission Gate"
                            MessageArtifactType.ADB_WORKSPACE -> "Wireless ADB Pairing"
                            MessageArtifactType.COMMAND_APPROVAL -> "Shell Command Approval"
                            MessageArtifactType.WORKSPACE_BROWSER -> "Workspace Directory Browser"
                            MessageArtifactType.ANIMATED_REEL -> "Directed Code Animation Reel"
                            MessageArtifactType.INTERACTIVE_WORKSPACE -> "Interactive Workspace"
                            MessageArtifactType.ACETATE_LIGHT_TABLE -> "Acetate RGBA Layer Table"
                            MessageArtifactType.STICKER_PRESS -> "Sticker Press & 300 DPI Sheet"
                            MessageArtifactType.OMNI_TRANSITION -> "Omni Transition Render"
                            MessageArtifactType.TEAM_RUN -> "Multi-Agent Team Run"
                            MessageArtifactType.ERROR -> "Diagnostic Notice"
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onDownload,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("artifact_download_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Download artifact",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download")
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun InlineVideoArtifactCard(
    artifact: MessageArtifactInfo,
    onApplyUpdatedSpec: (VideoEditSpec) -> Unit,
    onDownloadVideo: (String) -> Unit,
    onOpenFullEditor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spec = remember(artifact.videoSpecJson) {
        artifact.videoSpecJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<VideoEditSpec>(raw) }.getOrNull()
        }
    }

    val videoFile = remember(artifact.filePath) {
        artifact.filePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    val exoPlayer = remember(videoFile?.absolutePath) {
        if (videoFile != null) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = false
            }
        } else null
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer?.release()
        }
    }

    val aspectFloat = when (spec?.aspectRatio) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "3:4" -> 3f / 4f
        "4:5" -> 4f / 5f
        else -> 9f / 16f
    }

    ClaySurface(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_video_artifact_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: Video Studio + SPEC 01 pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.title.ifBlank { "Inline Video Studio" },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = EditorialSerifFamily),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec?.commandLabel ?: artifact.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val displayVideoId = artifact.videoId?.takeIf { it.isNotBlank() }
                        ?: artifact.projectId?.takeIf { it.isNotBlank() }
                    if (!displayVideoId.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Firechat Video ID", displayVideoId))
                                    Toast.makeText(context, "Copied ID: $displayVideoId", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("inline_video_id_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        if (!artifact.videoProvider.isNullOrBlank()) {
                                            append("${artifact.videoProvider} · ")
                                        }
                                        append("ID: $displayVideoId")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Video ID",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }

                if (spec != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${spec.specId} · ${spec.aspectRatio}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Embedded ExoPlayer preview inside chatbox card
            if (exoPlayer != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .height(if (aspectFloat >= 1.2f) 210.dp else 320.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { pv ->
                            if (pv.player !== exoPlayer) {
                                pv.player = exoPlayer
                            }
                        },
                        modifier = Modifier
                            .aspectRatio(aspectFloat, matchHeightConstraintsFirst = aspectFloat < 1f)
                            .fillMaxSize()
                    )
                }
            }

            // Live Effect Quick-Toggle Chips (Re-renders SPEC cleanly inside chat!)
            if (spec != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = spec.captionsEnabled,
                        onClick = {
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    captionsEnabled = !spec.captionsEnabled
                                )
                            )
                        },
                        label = { Text("Burmese Subtitles") }
                    )

                    FilterChip(
                        selected = spec.borderStyle != VideoBorderStyle.NONE,
                        onClick = {
                            val all = VideoBorderStyle.entries
                            val nextBorder = all[(all.indexOf(spec.borderStyle) + 1) % all.size]
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    borderStyle = nextBorder
                                )
                            )
                        },
                        label = { Text("Border: ${spec.borderStyle.label}") }
                    )

                    FilterChip(
                        selected = spec.blurBox.enabled,
                        onClick = {
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    blurBox = spec.blurBox.copy(enabled = !spec.blurBox.enabled)
                                )
                            )
                        },
                        label = { Text("Blur Box") }
                    )

                    FilterChip(
                        selected = spec.realEstate.enabled,
                        onClick = {
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    realEstate = spec.realEstate.copy(enabled = !spec.realEstate.enabled)
                                )
                            )
                        },
                        label = { Text("Real Estate GFX") }
                    )

                    FilterChip(
                        selected = spec.colorGrade != VideoColorGrade.NONE,
                        onClick = {
                            val grades = VideoColorGrade.entries
                            val nextGrade = grades[(grades.indexOf(spec.colorGrade) + 1) % grades.size]
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    colorGrade = nextGrade
                                )
                            )
                        },
                        label = { Text("Grade: ${spec.colorGrade.label}") }
                    )

                    FilterChip(
                        selected = spec.originalVolume <= 0.02f,
                        onClick = {
                            val nextVol = when {
                                spec.originalVolume <= 0.02f -> 0.16f
                                spec.originalVolume < 0.5f -> 1.0f
                                else -> 0.0f
                            }
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(
                                spec.copy(
                                    specId = String.format("SPEC %02d", nextNum),
                                    originalVolume = nextVol
                                )
                            )
                        },
                        label = {
                            val label = when {
                                spec.originalVolume <= 0.02f -> "Orig Audio: Muted"
                                spec.originalVolume < 0.5f -> "Ambience: Low"
                                else -> "Orig Audio: On"
                            }
                            Text(label)
                        }
                    )
                }

                if (spec.realEstate.enabled) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Real Estate Motion Card · ${spec.realEstate.price}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${spec.realEstate.propertyType} · ${spec.realEstate.location} · ${spec.realEstate.sizeSqft}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (videoFile != null) {
                    Button(
                        onClick = { onDownloadVideo(videoFile.absolutePath) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("inline_video_download_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Video")
                    }
                }
                if (spec != null) {
                    OutlinedButton(
                        onClick = {
                            val nextNum = ((spec.specId.substringAfter("SPEC ").toIntOrNull()) ?: 1) + 1
                            onApplyUpdatedSpec(spec.copy(specId = String.format("SPEC %02d", nextNum)))
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-render")
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineProDiagnosticCard(
    diagnosticJson: String?,
    onSelectFollowUp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = remember(diagnosticJson) {
        diagnosticJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<ProDiagnosticPayload>(raw) }.getOrNull()
        }
    } ?: return

    val compositeBmp = remember(payload.visualCompositePath) {
        payload.visualCompositePath?.let { path ->
            if (File(path).exists()) ImageMemoryHelper.decodeSampledBitmap(path, 1280) else null
        }
    }

    ClaySurface(
        cornerRadius = 18.dp,
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_pro_diagnostic_card")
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
                    if (payload.headlineBadge.isNotBlank()) {
                        Text(
                            text = payload.headlineBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = payload.capabilityTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = EditorialSerifFamily),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (payload.overallScore.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = payload.overallScore,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (compositeBmp != null) {
                Image(
                    bitmap = compositeBmp.asImageBitmap(),
                    contentDescription = "${payload.capabilityTitle} visual comparison",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            if (payload.summary.isNotBlank()) {
                Text(
                    text = payload.summary,
                    style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(payload.summary),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (payload.paletteHexColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Personal Color Palette",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        payload.paletteHexColors.forEach { hex ->
                            val swatchColor = remember(hex) {
                                runCatching { Color(android.graphics.Color.parseColor(hex)) }
                                    .getOrDefault(Color.Gray)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                    Text(
                                        text = hex.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = StudioMonoFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (payload.metrics.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    payload.metrics.forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.label,
                                        style = MaterialTheme.typography.labelLarge.withMyanmarSupport(m.label),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (m.detail.isNotBlank()) {
                                        Text(
                                            text = m.detail,
                                            style = MaterialTheme.typography.labelSmall.withMyanmarSupport(m.detail),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (m.score.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = m.score,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = StudioMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (payload.recommendationChips.isNotEmpty()) {
                FollowUpSuggestionPillsRow(
                    suggestions = payload.recommendationChips,
                    onSelectFollowUp = onSelectFollowUp
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun FollowUpSuggestionPillsRow(
    suggestions: List<String>,
    onSelectFollowUp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clean = remember(suggestions) {
        suggestions.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }
    if (clean.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("follow_up_suggestions_row"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Try next",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            clean.forEach { label ->
                Surface(
                    onClick = { onSelectFollowUp(label) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.withMyanmarSupport(label),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlinePhonePermissionCard(
    permissionJson: String?,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = remember(permissionJson) {
        permissionJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<PhonePermissionPayload>(raw) }.getOrNull()
        }
    } ?: return

    val statusColor = when (payload.status) {
        PermissionDecisionStatus.ALLOWED -> EmeraldSuccess
        PermissionDecisionStatus.DENIED -> MaterialTheme.colorScheme.error
        PermissionDecisionStatus.PENDING -> MaterialTheme.colorScheme.primary
    }

    ClaySurface(
        cornerRadius = 18.dp,
        accentColor = statusColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_phone_permission_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = "Permission required",
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Phone & File Access Permission",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Explicit user approval required",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = when (payload.status) {
                            PermissionDecisionStatus.PENDING -> "Pending"
                            PermissionDecisionStatus.ALLOWED -> "Allowed"
                            PermissionDecisionStatus.DENIED -> "Denied"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (payload.requestedScopes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    payload.requestedScopes.forEach { scopeLabel ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = scopeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = payload.scopeNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!payload.resultSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = payload.resultSummary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (payload.status == PermissionDecisionStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAllow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_permission_allow")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Allow")
                    }
                    OutlinedButton(
                        onClick = onDeny,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_permission_deny")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Deny")
                    }
                }
            }
        }
    }
}

@Composable
fun InlineAdbSetupCard(
    workspaceConfig: WorkspaceConfig,
    onPairAndSave: (hostPort: String, pairingCode: String, bridgeUrl: String, tailscaleUrl: String, sshTarget: String) -> Unit,
    onOpenWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hostPort by remember(workspaceConfig.adbHostPort) { mutableStateOf(workspaceConfig.adbHostPort) }
    var pairingCode by remember { mutableStateOf("") }
    var bridgeUrl by remember(workspaceConfig.bridgeUrl) { mutableStateOf(workspaceConfig.bridgeUrl) }
    var tailscaleUrl by remember(workspaceConfig.tailscaleUrl) { mutableStateOf(workspaceConfig.tailscaleUrl) }
    var sshTarget by remember(workspaceConfig.sshTarget) { mutableStateOf(workspaceConfig.sshTarget) }
    var showAdvanced by remember { mutableStateOf(workspaceConfig.bridgeUrl.isNotBlank() || workspaceConfig.tailscaleUrl.isNotBlank()) }

    ClaySurface(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_adb_setup_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhonelinkSetup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Wireless ADB & Bridge Setup",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Scoped project: ${workspaceConfig.projectFolder}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (workspaceConfig.adbPaired) EmeraldSuccess.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (workspaceConfig.adbPaired) "Paired" else "Setup Needed",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (workspaceConfig.adbPaired) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("1. Open Settings -> Developer Options -> Wireless Debugging", style = MaterialTheme.typography.labelSmall)
                    Text("2. Tap 'Pair device with pairing code'", style = MaterialTheme.typography.labelSmall)
                    Text("3. Enter the IP:Port and 6-digit pairing code below:", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = hostPort,
                    onValueChange = { hostPort = it },
                    label = { Text("IP:Port") },
                    placeholder = { Text("192.168.1.42:37123") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("adb_host_port_input")
                )
                OutlinedTextField(
                    value = pairingCode,
                    onValueChange = { if (it.length <= 6) pairingCode = it.filter(Char::isDigit) },
                    label = { Text("6-Digit Code") },
                    placeholder = { Text("482910") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("adb_pairing_code_input")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tailscale / Linux Bridge & SSH Target",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle bridge settings",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bridgeUrl,
                        onValueChange = { bridgeUrl = it },
                        label = { Text("Companion Bridge URL (Optional)") },
                        placeholder = { Text("http://100.x.y.z:8787") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tailscaleUrl,
                        onValueChange = { tailscaleUrl = it },
                        label = { Text("Tailscale Peer URL (Optional)") },
                        placeholder = { Text("http://100.x.y.z:8787") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sshTarget,
                        onValueChange = { sshTarget = it },
                        label = { Text("SSH Target (Optional)") },
                        placeholder = { Text("dev@100.x.y.z") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (workspaceConfig.adbDeviceSummary.isNotBlank()) {
                Text(
                    text = workspaceConfig.adbDeviceSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onPairAndSave(
                            hostPort.trim(),
                            pairingCode.trim(),
                            bridgeUrl.trim(),
                            tailscaleUrl.trim(),
                            sshTarget.trim()
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("adb_pair_save_button")
                ) {
                    Text("Pair & Save")
                }
                OutlinedButton(
                    onClick = onOpenWorkspace,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Workspace")
                }
            }
        }
    }
}

@Composable
fun InlineCommandApprovalCard(
    commandApprovalJson: String?,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onChangeAndApprove: (editedCommand: String, editedTarget: String) -> Unit = { _, _ -> onApprove() },
    modifier: Modifier = Modifier
) {
    val payload = remember(commandApprovalJson) {
        commandApprovalJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<CommandApprovalPayload>(raw) }.getOrNull()
        }
    } ?: return

    var isEditing by remember(payload.id) { mutableStateOf(false) }
    var editedCommand by remember(payload.id, payload.command, payload.userEditedCommand) {
        mutableStateOf(payload.userEditedCommand ?: payload.command)
    }
    var editedTarget by remember(payload.id, payload.target) {
        mutableStateOf(payload.target)
    }
    var countdownRemaining by remember(payload.id, payload.autoExecuteCountdownSec, payload.status) {
        mutableStateOf(
            if (payload.status == CommandApprovalStatus.PENDING && payload.autoExecuteCountdownSec > 0) {
                payload.autoExecuteCountdownSec
            } else {
                0
            }
        )
    }
    var countdownCanceled by remember(payload.id) { mutableStateOf(false) }

    LaunchedEffect(payload.id, payload.status, countdownCanceled, isEditing) {
        if (payload.status == CommandApprovalStatus.PENDING &&
            payload.autoExecuteCountdownSec > 0 &&
            !countdownCanceled &&
            !isEditing
        ) {
            while (countdownRemaining > 0) {
                kotlinx.coroutines.delay(1_000L)
                countdownRemaining -= 1
            }
            if (countdownRemaining == 0 && !countdownCanceled && !isEditing) {
                onChangeAndApprove(editedCommand.trim(), editedTarget.trim())
            }
        }
    }

    val statusColor = when (payload.status) {
        CommandApprovalStatus.EXECUTED, CommandApprovalStatus.APPROVED -> EmeraldSuccess
        CommandApprovalStatus.FAILED, CommandApprovalStatus.REJECTED -> Color(0xFFF87171)
        CommandApprovalStatus.PENDING -> Color(0xFFFBBF24)
    }
    val categoryLabel = payload.actionCategory.ifBlank {
        if (payload.kind == CommandApprovalKind.SSH) "SSH" else "SHELL"
    }.uppercase()
    val cardBg = Color(0xFF16161A)
    val panelBg = Color(0xFF0E0E12)
    val borderColor = statusColor.copy(alpha = 0.42f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_command_approval_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Asks first approval",
                        tint = statusColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = if (payload.routineRuleName.isNotBlank()) {
                                "Approval · ${payload.routineRuleName}"
                            } else {
                                "Asks First · $categoryLabel"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF4F4F5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Nothing executes until approved",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = payload.status.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (isEditing && payload.status == CommandApprovalStatus.PENDING) {
                OutlinedTextField(
                    value = editedTarget,
                    onValueChange = { editedTarget = it },
                    label = { Text("Target", color = Color(0xFFA1A1AA)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF4F4F5),
                        unfocusedTextColor = Color(0xFFE4E4E7),
                        focusedBorderColor = Color(0xFFFBBF24),
                        unfocusedBorderColor = Color(0xFF3F3F46)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_edit_target_input")
                )
                OutlinedTextField(
                    value = editedCommand,
                    onValueChange = { editedCommand = it },
                    label = { Text("Command / Action Payload", color = Color(0xFFA1A1AA)) },
                    minLines = 2,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = StudioMonoFamily),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF4F4F5),
                        unfocusedTextColor = Color(0xFFE4E4E7),
                        focusedBorderColor = Color(0xFFFBBF24),
                        unfocusedBorderColor = Color(0xFF3F3F46)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_edit_payload_input")
                )
            } else {
                if (editedTarget.isNotBlank()) {
                    Text(
                        text = "Target: $editedTarget",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD4D4D8)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = panelBg,
                    border = BorderStroke(0.6.dp, Color(0xFF27272A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (categoryLabel == "SHELL" || categoryLabel == "SSH") "$ $editedCommand" else editedCommand,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = StudioMonoFamily,
                        color = Color(0xFFE5E5E0),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (payload.explanation.isNotBlank()) {
                Text(
                    text = payload.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA1A1AA)
                )
            }

            if (payload.status == CommandApprovalStatus.PENDING &&
                payload.autoExecuteCountdownSec > 0 &&
                !countdownCanceled &&
                !isEditing &&
                countdownRemaining > 0
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF78350F).copy(alpha = 0.45f),
                    border = BorderStroke(0.8.dp, Color(0xFFFBBF24).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Auto-running rule in ${countdownRemaining}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { countdownCanceled = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = Color(0xFFFBBF24))
                        }
                    }
                }
            }

            if (!payload.output.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF202026),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = payload.output,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = StudioMonoFamily,
                        color = Color(0xFFE4E4E7),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (payload.status == CommandApprovalStatus.PENDING) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                countdownCanceled = true
                                isEditing = !isEditing
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFBBF24)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("command_change_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isEditing) "Cancel Edit" else "Change", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                countdownCanceled = true
                                onReject()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF87171)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("command_reject_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Deny", maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = {
                            countdownCanceled = true
                            val cmd = editedCommand.trim()
                            val tgt = editedTarget.trim()
                            if (cmd != payload.command || tgt != payload.target) {
                                onChangeAndApprove(cmd, tgt)
                            } else {
                                onApprove()
                            }
                            isEditing = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSuccess,
                            contentColor = Color(0xFF052E16)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("command_approve_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEditing) "Save Changes & Run" else "Approve & Run",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InlineLinuxWorkspaceCard(
    workspaceJson: String?,
    workspaceConfig: WorkspaceConfig,
    availableFolders: List<String>,
    uploadProgress: Float?,
    onSwitchFolder: (String) -> Unit,
    onNavigatePath: (String) -> Unit,
    onInspectEntry: (WorkspaceFileEntry) -> Unit,
    onUploadFile: () -> Unit,
    onRefresh: () -> Unit,
    onSaveConnectionUrls: (tailscaleUrl: String, bridgeUrl: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = remember(workspaceJson) {
        workspaceJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<WorkspaceBrowserPayload>(raw) }.getOrNull()
        }
    } ?: return

    var showNewFolderRow by remember { mutableStateOf(false) }
    var newFolderDraft by remember { mutableStateOf("") }
    var showNetConfig by remember { mutableStateOf(false) }
    var tailscaleInput by remember(workspaceConfig.tailscaleUrl) { mutableStateOf(workspaceConfig.tailscaleUrl) }
    var bridgeInput by remember(workspaceConfig.bridgeUrl) { mutableStateOf(workspaceConfig.bridgeUrl) }

    ClaySurface(
        cornerRadius = 18.dp,
        accentColor = if (payload.tailscaleConnected) EmeraldSuccess else MaterialTheme.colorScheme.outline,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_linux_workspace_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lan,
                        contentDescription = null,
                        tint = if (payload.tailscaleConnected) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Workspace · ${payload.projectFolder}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (payload.tailscaleConnected) "Tailscale Connected · ${payload.currentPath}"
                            else "Scoped Project Path · ${payload.currentPath}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showNetConfig = !showNetConfig }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Configure Tailscale & Bridge", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh directory", modifier = Modifier.size(18.dp))
                    }
                }
            }

            AnimatedVisibility(visible = showNetConfig) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tailscaleInput,
                        onValueChange = { tailscaleInput = it },
                        label = { Text("Tailscale Direct Peer URL") },
                        placeholder = { Text("http://100.x.y.z:8787") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bridgeInput,
                        onValueChange = { bridgeInput = it },
                        label = { Text("Linux Companion Bridge URL") },
                        placeholder = { Text("http://100.x.y.z:8787") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveConnectionUrls(tailscaleInput.trim(), bridgeInput.trim())
                            showNetConfig = false
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save & Connect")
                    }
                }
            }

            // Scoped Project Folders Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                availableFolders.forEach { folder ->
                    FilterChip(
                        selected = folder == payload.projectFolder,
                        onClick = { onSwitchFolder(folder) },
                        label = { Text(folder, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                FilterChip(
                    selected = showNewFolderRow,
                    onClick = { showNewFolderRow = !showNewFolderRow },
                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("New Folder", style = MaterialTheme.typography.labelSmall) }
                )
            }

            AnimatedVisibility(visible = showNewFolderRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newFolderDraft,
                        onValueChange = { newFolderDraft = it },
                        placeholder = { Text("my-app-project") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newFolderDraft.isNotBlank()) {
                                onSwitchFolder(newFolderDraft.trim())
                                newFolderDraft = ""
                                showNewFolderRow = false
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Open")
                    }
                }
            }

            if (payload.currentPath != "/") {
                OutlinedButton(
                    onClick = {
                        val trimmed = payload.currentPath.trimEnd('/')
                        val parent = trimmed.substringBeforeLast('/', "")
                        onNavigatePath(if (parent.isBlank()) "/" else parent)
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Up Directory")
                }
            }

            if (uploadProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Uploading to workspace (${(uploadProgress * 100).toInt()}%)…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (payload.entries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = payload.statusNote.ifBlank { "No files in this folder yet. Tap Upload File to add code, .zip archives, or assets." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    payload.entries.take(18).forEach { entry ->
                        Surface(
                            onClick = {
                                if (entry.isDirectory) onNavigatePath(entry.path) else onInspectEntry(entry)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isDirectory) {
                                    Text(
                                        text = PhoneAndAgentBridgeEngine.formatBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = StudioMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onUploadFile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workspace_upload_file_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload File")
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineErrorMessageCard(
    errorJson: String?,
    fallbackText: String,
    showApiKeyAction: Boolean = false,
    onRetry: () -> Unit,
    onOpenApiKeySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = remember(errorJson) {
        errorJson?.let { raw ->
            runCatching { artifactJsonParser.decodeFromString<ChatErrorPayload>(raw) }.getOrNull()
        }
    }
    val context = LocalContext.current
    val errorText = payload?.message?.takeIf { it.isNotBlank() } ?: fallbackText.ifBlank {
        "Unable to complete this request. Tap Retry to try again."
    }
    val lowerErr = errorText.lowercase()
    val categoryBadge = remember(lowerErr) {
        when {
            "402" in lowerErr || "insufficient balance" in lowerErr || "credit" in lowerErr -> "Billing · 402"
            "429" in lowerErr || "rate limit" in lowerErr || "quota" in lowerErr -> "Rate Limit · 429"
            "401" in lowerErr || "403" in lowerErr || "api key" in lowerErr || "unauthorized" in lowerErr -> "Key / Access"
            "timeout" in lowerErr || "network" in lowerErr || "unreachable" in lowerErr || "socket" in lowerErr -> "Network"
            "404" in lowerErr || "405" in lowerErr -> "Endpoint"
            else -> "Issue"
        }
    }
    val summaryText = remember(errorText) {
        val firstBlock = errorText.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        if (firstBlock.length > 180) firstBlock.take(180).trimEnd() + "…" else firstBlock
    }
    val hasExtraDetails = remember(errorText, summaryText) {
        errorText.length > 185 || errorText.lines().count { it.isNotBlank() } > 2
    }
    var showDetails by remember(errorJson, fallbackText) { mutableStateOf(false) }
    val canRetry = payload?.canRetry ?: true
    val errorColor = MaterialTheme.colorScheme.error

    ClaySurface(
        cornerRadius = 18.dp,
        accentColor = errorColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_error_message_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = errorColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Request error",
                            tint = errorColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Request Issue",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = errorColor
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = errorColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.6.dp, errorColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = categoryBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = StudioMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = errorColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (showDetails) errorText else summaryText,
                        style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(errorText),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (hasExtraDetails) {
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("inline_error_details_toggle")
                ) {
                    Icon(
                        imageVector = if (showDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showDetails) "Hide diagnostic details" else "Show diagnostic details",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (canRetry) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = errorColor,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("inline_error_retry_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Firechat Diagnostic", errorText))
                        Toast.makeText(context, "Diagnostic copied", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("inline_error_copy_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy", maxLines = 1, softWrap = false)
                }
                if (showApiKeyAction) {
                    OutlinedButton(
                        onClick = onOpenApiKeySettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("inline_error_admin_keys_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Admin Keys", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}



