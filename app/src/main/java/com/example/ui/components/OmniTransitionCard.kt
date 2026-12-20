package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.OmniTransitionPayload
import com.example.data.model.OmniTransitionTake
import com.example.data.model.OmniTransitionTechnique
import com.example.ui.theme.StudioMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun rememberFrameThumb(path: String): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) {
            if (path.isBlank()) return@withContext null
            val f = File(path)
            if (!f.exists() || f.length() == 0L) return@withContext null
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }
    return bmp
}

@OptIn(UnstableApi::class)
@Composable
fun OmniTransitionCard(
    payload: OmniTransitionPayload,
    isBusy: Boolean,
    statusMessage: String? = null,
    isWorkspaceMode: Boolean = false,
    onUpdatePayload: (OmniTransitionPayload) -> Unit,
    onRenderTransition: (OmniTransitionPayload, OmniTransitionTechnique, String) -> Unit,
    onExtend10s: (OmniTransitionPayload, Int, String) -> Unit,
    onDownloadMp4: (OmniTransitionTake) -> Unit,
    onExpandToWorkspace: (String) -> Unit = {},
    onCloseWorkspace: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val safeTakeIdx = payload.activeTakeIndex.coerceIn(0, (payload.takes.size - 1).coerceAtLeast(0))
    val activeTake = payload.takes.getOrNull(safeTakeIdx)
    var extensionNote by remember(payload.id) { mutableStateOf("") }
    var directionNote by remember(payload.id) { mutableStateOf(payload.directionNote) }

    val videoFile = remember(activeTake?.videoPath) {
        activeTake?.videoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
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
        onDispose { exoPlayer?.release() }
    }

    val aspectFloat = when (payload.aspectRatio) {
        "9:16" -> 9f / 16f
        "1:1" -> 1f
        else -> 16f / 9f
    }

    ClaySurface(
        cornerRadius = 20.dp,
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isWorkspaceMode) "omni_workspace_panel" else "omni_transition_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = "Omni Transition Studio",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Omni Transition Studio",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeTake?.let { "${it.providerName} · ${it.modelId}" } ?: "gemini-omni-1.2-flash",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (activeTake != null) {
                        IconButton(
                            onClick = { onDownloadMp4(activeTake) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download MP4"
                            )
                        }
                    }
                    if (!isWorkspaceMode) {
                        IconButton(
                            onClick = { onExpandToWorkspace(payload.id) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("omni_expand_workspace_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Expand to Live Workspace"
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onCloseWorkspace,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Live Workspace"
                            )
                        }
                    }
                }
            }

            // Take Switcher if multiple takes exist
            if (payload.takes.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    payload.takes.forEachIndexed { idx, take ->
                        FilterChip(
                            selected = idx == safeTakeIdx,
                            onClick = {
                                onUpdatePayload(payload.copy(activeTakeIndex = idx))
                            },
                            label = {
                                Text(
                                    text = "TAKE ${take.takeNumber.toString().padStart(2, '0')} · ${take.durationSec}s",
                                    fontFamily = StudioMonoFamily
                                )
                            }
                        )
                    }
                }
            }

            // Video Player Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .height(if (isWorkspaceMode) 260.dp else if (aspectFloat >= 1.2f) 210.dp else 290.dp),
                contentAlignment = Alignment.Center
            ) {
                if (exoPlayer != null) {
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
                            if (pv.player !== exoPlayer) pv.player = exoPlayer
                        },
                        modifier = Modifier
                            .aspectRatio(aspectFloat, matchHeightConstraintsFirst = aspectFloat < 1f)
                            .fillMaxSize()
                    )
                } else {
                    Text(
                        text = if (isBusy) "Rendering video transition…" else "Select a technique and render transition",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1D5DB)
                    )
                }
            }

            // Timeline Strip: 00:00 | TAKE 01 (TRANSITION) | 00:10 DURATION
            val totalSec = activeTake?.durationSec ?: 10
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "00:00",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = StudioMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = activeTake?.label ?: "TAKE 01 (TRANSITION)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "00:${totalSec.toString().padStart(2, '0')} DURATION",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = StudioMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // EXTEND +10S -> Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = extensionNote,
                    onValueChange = { extensionNote = it },
                    placeholder = { Text("Extension notes...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("omni_extension_notes_input")
                )
                OutlinedButton(
                    onClick = {
                        onExtend10s(payload, safeTakeIdx, extensionNote.trim())
                        extensionNote = ""
                    },
                    enabled = !isBusy && activeTake != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("omni_extend_10s_button")
                ) {
                    Text("EXTEND +10S", fontFamily = StudioMonoFamily, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // First Frame & Last Frame Reference Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val f1 = rememberFrameThumb(payload.firstFramePath)
                val f2 = rememberFrameThumb(payload.lastFramePath)
                listOf("First Frame" to f1, "Last Frame" to f2).forEach { (title, bmp) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF141821))
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // TRANSITION TECHNIQUE Presets
            Text(
                text = "TRANSITION TECHNIQUE",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = StudioMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            @kotlin.OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OmniTransitionTechnique.entries.forEach { tech ->
                    FilterChip(
                        selected = payload.selectedTechnique == tech,
                        onClick = {
                            onUpdatePayload(payload.copy(selectedTechnique = tech))
                        },
                        enabled = !isBusy,
                        label = { Text(tech.label) },
                        modifier = Modifier.testTag("omni_technique_${tech.name.lowercase()}")
                    )
                }
            }

            // DIRECTION NOTE + RENDER TRANSITION ->
            OutlinedTextField(
                value = directionNote,
                onValueChange = { directionNote = it },
                label = { Text("DIRECTION NOTE") },
                placeholder = { Text("Optional motion cues, camera speed, or atmosphere notes...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("omni_direction_note_input")
            )

            Button(
                onClick = {
                    onRenderTransition(payload, payload.selectedTechnique, directionNote.trim())
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("omni_render_transition_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rendering Transition…")
                } else {
                    Text(
                        text = "RENDER TRANSITION",
                        fontFamily = StudioMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
