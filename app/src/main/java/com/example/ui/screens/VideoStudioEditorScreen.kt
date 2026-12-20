package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.RecapProject
import com.example.data.model.SubtitleCue
import com.example.ui.components.CircularPipelineProgressCard
import com.example.ui.viewmodel.PipelineProgressState
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoStudioEditorScreen(
    project: RecapProject,
    initialCues: List<SubtitleCue>,
    pipelineProgress: PipelineProgressState,
    onExport: (
        updatedProject: RecapProject,
        updatedCues: List<SubtitleCue>,
        subtitleColorHex: Int,
        exportResolution: String,
        saveToGallery: Boolean
    ) -> Unit,
    onRegenerateThumbnail: (RecapProject) -> Unit,
    onCancelTask: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val density = LocalDensity.current

    var blurEnabled by remember(project.id) { mutableStateOf(project.blurEnabled) }
    var blurX by remember(project.id) { mutableFloatStateOf(project.blurX.toFloat()) }
    var blurY by remember(project.id) { mutableFloatStateOf(project.blurY.toFloat()) }
    var blurW by remember(project.id) { mutableFloatStateOf(project.blurWidth.toFloat()) }
    var blurH by remember(project.id) { mutableFloatStateOf(project.blurHeight.toFloat()) }
    var blurIntensity by remember(project.id) { mutableFloatStateOf(project.blurIntensity.toFloat()) }

    var antiCopyright by remember(project.id) { mutableStateOf(project.antiCopyrightEnabled) }
    var watermarkText by remember(project.id) { mutableStateOf(project.watermarkText) }
    var voiceVolume by remember(project.id) { mutableFloatStateOf(project.voiceVolume.toFloat()) }
    var bgmVolume by remember(project.id) { mutableFloatStateOf(project.bgmVolume.toFloat()) }
    var resolution by remember(project.id) { mutableStateOf(project.resolution) }
    var subtitleColor by remember { mutableStateOf(Color.White) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val totalDurationMs = (project.trimEndMs.takeIf { it > 0L } ?: 15_000L)
    var trimStartMs by remember(project.id) { mutableLongStateOf(project.trimStartMs) }
    var trimEndMs by remember(project.id) { mutableLongStateOf(totalDurationMs) }

    val editableCues = remember(project.id, initialCues) {
        mutableStateListOf<SubtitleCue>().apply { addAll(initialCues) }
    }

    val previewVideoPath = project.exportedVideoPath ?: project.localVideoPath
    val exoPlayer = remember(previewVideoPath) {
        ExoPlayer.Builder(context).build().apply {
            if (!previewVideoPath.isNullOrBlank() && File(previewVideoPath).exists()) {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(previewVideoPath))))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            delay(120L)
        }
    }

    fun currentEditedProject(): RecapProject = project.copy(
        blurEnabled = blurEnabled,
        blurX = blurX.toDouble(),
        blurY = blurY.toDouble(),
        blurWidth = blurW.toDouble(),
        blurHeight = blurH.toDouble(),
        blurIntensity = blurIntensity.toDouble(),
        antiCopyrightEnabled = antiCopyright,
        watermarkText = watermarkText,
        voiceVolume = voiceVolume.toDouble(),
        bgmVolume = bgmVolume.toDouble(),
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        resolution = resolution
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            "Interactive Studio Editor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to chat")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pipelineProgress.active) {
                CircularPipelineProgressCard(
                    progress = pipelineProgress.progress,
                    stageLabel = pipelineProgress.stageLabel,
                    onCancel = onCancelTask
                )
            }

            // Video Preview Canvas + Interactive Blur Overlay + Subtitles + Dynamic Watermark
            val canvasRatio = when (project.aspectRatio) {
                "16:9" -> 16f / 9f
                "1:1" -> 1f
                else -> 9f / 16f
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(290.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0E0D0C)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(canvasRatio, matchHeightConstraintsFirst = true)
                        .fillMaxSize()
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = exoPlayer
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Interactive Draggable & Resizable Blur Box Overlay
                    if (blurEnabled) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val rectX = blurX * boxW
                            val rectY = blurY * boxH
                            val rectW = blurW * boxW
                            val rectH = blurH * boxH

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(rectX.roundToInt(), rectY.roundToInt()) }
                                    .size(
                                        with(density) { rectW.toDp() },
                                        with(density) { rectH.toDp() }
                                    )
                                    .background(
                                        Color(0xFF141312).copy(alpha = (0.45f + blurIntensity * 0.45f).coerceIn(0.2f, 0.92f)),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .border(
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            blurX = (blurX + dragAmount.x / boxW).coerceIn(0f, 1f - blurW)
                                            blurY = (blurY + dragAmount.y / boxH).coerceIn(0f, 1f - blurH)
                                        }
                                    }
                            ) {
                                Text(
                                    text = "Blur Cover (Drag)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                // Bottom-Right Resize Handle
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                blurW = (blurW + dragAmount.x / boxW).coerceIn(0.12f, 1f - blurX)
                                                blurH = (blurH + dragAmount.y / boxH).coerceIn(0.06f, 1f - blurY)
                                            }
                                        }
                                )
                            }
                        }
                    }

                    // Live Anti-Copyright Watermark Preview
                    if (antiCopyright && watermarkText.isNotBlank()) {
                        val sec = currentPosMs / 1000.0
                        val normX = abs(((sec * 0.14) % 2.0) - 1.0).toFloat()
                        val normY = abs(((sec * 0.09 + 0.35) % 2.0) - 1.0).toFloat()
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val pxW = constraints.maxWidth.toFloat()
                            val pxH = constraints.maxHeight.toFloat()
                            Text(
                                text = watermarkText,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.offset {
                                    IntOffset(
                                        (16 + normX * (pxW - 140).coerceAtLeast(1f)).roundToInt(),
                                        (16 + normY * (pxH - 60).coerceAtLeast(1f)).roundToInt()
                                    )
                                }
                            )
                        }
                    }

                    // Live Synced Burmese Subtitle Overlay Preview
                    val activeCue = editableCues.firstOrNull { currentPosMs in it.startMs..it.endMs }
                    if (activeCue != null && activeCue.burmeseText.isNotBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 18.dp)
                        ) {
                            Text(
                                text = activeCue.burmeseText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = subtitleColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Blur & Shield") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Timeline & Audio") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Captions & Thumb") })
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Subtitle / Watermark Blur Box", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Drag & resize the box on the video above",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = blurEnabled, onCheckedChange = { blurEnabled = it })
                        }

                        if (blurEnabled) {
                            Text("Blur Intensity: ${(blurIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                            Slider(value = blurIntensity, onValueChange = { blurIntensity = it }, valueRange = 0.1f..1f)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Anti-Copyright Engine", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "LUT shift, micro-motion & floating watermark",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(checked = antiCopyright, onCheckedChange = { antiCopyright = it })
                        }

                        if (antiCopyright) {
                            OutlinedTextField(
                                value = watermarkText,
                                onValueChange = { watermarkText = it.take(40) },
                                label = { Text("Dynamic Brand Watermark") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    1 -> {
                        Text(
                            "Clip Trim: ${trimStartMs / 1000}s – ${trimEndMs / 1000}s",
                            style = MaterialTheme.typography.titleMedium
                        )
                        RangeSlider(
                            value = trimStartMs.toFloat()..trimEndMs.toFloat(),
                            onValueChange = { range ->
                                trimStartMs = range.start.toLong()
                                trimEndMs = range.endInclusive.toLong().coerceAtLeast(trimStartMs + 1000L)
                            },
                            valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(2000f)
                        )

                        Text("Burmese Voice Volume: ${(voiceVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = voiceVolume, onValueChange = { voiceVolume = it }, valueRange = 0f..1.5f)

                        Text("Original / BGM Audio Volume: ${(bgmVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = bgmVolume, onValueChange = { bgmVolume = it }, valueRange = 0f..1.2f)

                        Text("Export Resolution", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("1080p", "4K").forEach { res ->
                                FilterChip(
                                    selected = resolution == res,
                                    onClick = { resolution = res },
                                    label = {
                                        Text(
                                            if (res == "4K") "4K (${com.example.data.model.CoinActionCost.EXPORT_4K.coins}c)" else res
                                        )
                                    }
                                )
                            }
                        }
                    }

                    2 -> {
                        Text("Subtitle Color", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "White" to Color.White,
                                "Warm Gold" to Color(0xFFFFD166),
                                "Terracotta" to Color(0xFFFF9472),
                                "Mint" to Color(0xFF8CE99A)
                            ).forEach { (label, col) ->
                                FilterChip(
                                    selected = subtitleColor == col,
                                    onClick = { subtitleColor = col },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Edit Burmese Subtitles", style = MaterialTheme.typography.titleMedium)
                        editableCues.forEachIndexed { idx, cue ->
                            OutlinedTextField(
                                value = cue.burmeseText,
                                onValueChange = { newText ->
                                    editableCues[idx] = cue.copy(burmeseText = newText)
                                },
                                label = { Text("${cue.startMs / 1000}s – ${cue.endMs / 1000}s") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Viral AI Thumbnail Preview
                        Text("Auto AI Viral Thumbnail", style = MaterialTheme.typography.titleMedium)
                        val thumbBmp = remember(project.localThumbnailPath) {
                            project.localThumbnailPath?.let { path ->
                                if (File(path).exists()) BitmapFactory.decodeFile(path) else null
                            }
                        }
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = "Generated viral thumbnail",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        OutlinedButton(
                            onClick = { onRegenerateThumbnail(currentEditedProject()) },
                            enabled = !pipelineProgress.active,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Regenerate Viral Thumbnail")
                        }
                    }
                }

                // Export Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onExport(
                                currentEditedProject(),
                                editableCues.toList(),
                                subtitleColor.toArgb(),
                                resolution,
                                false
                            )
                        },
                        enabled = !pipelineProgress.active,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Render Preview")
                    }
                    Button(
                        onClick = {
                            onExport(
                                currentEditedProject(),
                                editableCues.toList(),
                                subtitleColor.toArgb(),
                                resolution,
                                true
                            )
                        },
                        enabled = !pipelineProgress.active,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_gallery_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (resolution == "4K") {
                                "Save 4K · ${com.example.data.model.CoinActionCost.EXPORT_4K.coins}c"
                            } else {
                                "Save $resolution"
                            }
                        )
                    }
                }
            }
        }
    }
}
