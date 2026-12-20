package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.AcetateLayerItem
import com.example.data.model.AcetateLightTablePayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val AcetatePresets = listOf(
    "Night floodlights",
    "Sunset ridge",
    "Urban rooftop dusk",
    "Stormy glacier"
)

private val SurpriseBackgrounds = listOf(
    "Neon rain-soaked Tokyo alley with subtle bokeh reflections",
    "Sun-drenched Mediterranean limestone terrace overlooking deep azure sea",
    "Dramatic volcanic black sand beach under bioluminescent aurora sky",
    "Minimalist architectural concrete gallery flooded with warm golden shafts of light"
)

@Composable
private fun rememberLocalImageBitmap(path: String): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) {
            if (path.isBlank()) return@withContext null
            val f = File(path)
            if (!f.exists() || f.length() == 0L) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bmp
}

@Composable
internal fun CheckerboardBackdrop(
    modifier: Modifier = Modifier,
    darkTone: Boolean = true
) {
    Canvas(modifier = modifier) {
        val tile = 10.dp.toPx().coerceAtLeast(10f)
        val c1 = if (darkTone) Color(0xFF171B24) else Color(0xFFF3F4F6)
        val c2 = if (darkTone) Color(0xFF212633) else Color(0xFFE5E7EB)
        val cols = (size.width / tile).toInt() + 1
        val rows = (size.height / tile).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) c1 else c2,
                    topLeft = Offset(c * tile, r * tile),
                    size = Size(tile, tile)
                )
            }
        }
    }
}

@Composable
fun AcetateLightTableCard(
    payload: AcetateLightTablePayload,
    isUpdatingBackground: Boolean,
    statusMessage: String? = null,
    onUpdatePayload: (AcetateLightTablePayload) -> Unit,
    onDownloadLayerPng: (AcetateLayerItem) -> Unit,
    onDownloadZip: (AcetateLightTablePayload) -> Unit,
    onApplyBackground: (payload: AcetateLightTablePayload, prompt: String, isRelight: Boolean, resolution: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showOriginal by remember { mutableStateOf(false) }
    var explodeSlider by remember { mutableFloatStateOf(42f) }
    var selectedLayerId by remember(payload.id) {
        mutableStateOf(payload.layers.lastOrNull()?.id)
    }
    var activeBgTabRelight by remember { mutableStateOf(false) }
    var bgPrompt by remember(payload.id) { mutableStateOf("") }
    var surpriseIndex by remember { mutableStateOf(0) }

    val explodeFraction by animateFloatAsState(
        targetValue = if (showOriginal) 0f else (explodeSlider / 100f).coerceIn(0f, 1f),
        label = "acetate_explode"
    )
    val stageAspect = remember(payload.widthPx, payload.heightPx) {
        if (payload.widthPx > 0 && payload.heightPx > 0) {
            (payload.widthPx.toFloat() / payload.heightPx.toFloat()).coerceIn(0.65f, 1.55f)
        } else {
            1f
        }
    }

    ClaySurface(
        cornerRadius = 20.dp,
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .testTag("acetate_light_table_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header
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
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Acetate Light Table",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Acetate Light Table",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Layers · ${payload.widthPx} × ${payload.heightPx}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !showOriginal,
                        onClick = { showOriginal = false },
                        label = { Text("Layers") },
                        modifier = Modifier.testTag("acetate_tab_layers")
                    )
                    FilterChip(
                        selected = showOriginal,
                        onClick = { showOriginal = true },
                        label = { Text("Original") },
                        modifier = Modifier.testTag("acetate_tab_original")
                    )
                }
            }

            // Responsive Light Table Stage + Layer Inspector
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 560.dp

                val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
                    Column(
                        modifier = stageMod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val density = LocalDensity.current.density
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(stageAspect)
                                .heightIn(min = 210.dp, max = 380.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            CheckerboardBackdrop(modifier = Modifier.fillMaxSize(), darkTone = true)

                            if (showOriginal) {
                                val origBmp = rememberLocalImageBitmap(payload.originalImagePath)
                                if (origBmp != null) {
                                    Image(
                                        bitmap = origBmp,
                                        contentDescription = "Original attached photo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(8.dp)
                                    )
                                }
                            } else {
                                val visibleLayers = payload.layers.filter { it.visible }
                                val centerIndex = (visibleLayers.size - 1) / 2f
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    visibleLayers.forEachIndexed { idx, layer ->
                                        val layerBmp = rememberLocalImageBitmap(layer.filePath)
                                        val isSelected = selectedLayerId == layer.id
                                        val depthDelta = idx - centerIndex
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (explodeFraction > 0.08f) {
                                                Color(0x18FFFFFF)
                                            } else {
                                                Color.Transparent
                                            },
                                            border = when {
                                                isSelected && (explodeFraction > 0.05f || visibleLayers.size > 1) ->
                                                    BorderStroke(1.6.dp, MaterialTheme.colorScheme.primary)
                                                explodeFraction > 0.12f ->
                                                    BorderStroke(0.9.dp, Color(0x45FFFFFF))
                                                else -> null
                                            },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .zIndex(idx.toFloat())
                                                .graphicsLayer {
                                                    cameraDistance = 18f * density
                                                    rotationY = -26f * explodeFraction
                                                    rotationX = 11f * explodeFraction
                                                    translationX = depthDelta * (26.dp.toPx()) * explodeFraction
                                                    translationY = depthDelta * (-11.dp.toPx()) * explodeFraction
                                                    val s = 1f - (explodeFraction * 0.12f)
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                                .clickable { selectedLayerId = layer.id }
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                if (layerBmp != null) {
                                                    Image(
                                                        bitmap = layerBmp,
                                                        contentDescription = "${layer.zLabel} ${layer.label}",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (explodeFraction > 0.06f || isSelected) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            Color(0xCC11141C)
                                                        },
                                                        modifier = Modifier
                                                            .align(Alignment.TopStart)
                                                            .padding(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "${layer.zLabel} · ${layer.label}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isSelected) Color.White else Color(0xFFE5E7EB),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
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

                        // Explode Slider Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Explode",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = explodeSlider,
                                onValueChange = {
                                    showOriginal = false
                                    explodeSlider = it
                                },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("acetate_explode_slider")
                            )
                            Text(
                                text = "${explodeSlider.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val inspectorContent: @Composable (Modifier) -> Unit = { inspMod ->
                    Column(
                        modifier = inspMod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Layers · ${payload.widthPx} × ${payload.heightPx}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (payload.layers != payload.originalLayers && payload.originalLayers.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onUpdatePayload(
                                                payload.copy(layers = payload.originalLayers)
                                            )
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "Reset layers",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onDownloadZip(payload) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("acetate_download_zip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderZip,
                                        contentDescription = "Download ZIP",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(".ZIP", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Layer stack shown top-most foreground first -> Z0 Base at bottom
                        val displayLayers = payload.layers.asReversed()
                        displayLayers.forEach { layer ->
                            val actualIdx = payload.layers.indexOfFirst { it.id == layer.id }
                            val isSelected = selectedLayerId == layer.id
                            val thumbBmp = rememberLocalImageBitmap(layer.filePath)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 0.7.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedLayerId = layer.id }
                                    .testTag("acetate_layer_row_${layer.zLabel.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(0.7.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    ) {
                                        CheckerboardBackdrop(modifier = Modifier.fillMaxSize(), darkTone = true)
                                        if (thumbBmp != null) {
                                            Image(
                                                bitmap = thumbBmp,
                                                contentDescription = layer.label,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(2.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = layer.zLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = layer.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Reorder toward foreground (actualIdx + 1)
                                    IconButton(
                                        enabled = actualIdx in 0 until (payload.layers.size - 1),
                                        onClick = {
                                            if (actualIdx in 0 until (payload.layers.size - 1)) {
                                                val mutable = payload.layers.toMutableList()
                                                val moving = mutable.removeAt(actualIdx)
                                                mutable.add(actualIdx + 1, moving)
                                                val relabeled = mutable.mapIndexed { newIdx, it ->
                                                    it.copy(zLabel = "Z$newIdx")
                                                }
                                                onUpdatePayload(payload.copy(layers = relabeled))
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Bring layer forward",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    // Reorder toward background (actualIdx - 1)
                                    IconButton(
                                        enabled = actualIdx > 0,
                                        onClick = {
                                            if (actualIdx > 0) {
                                                val mutable = payload.layers.toMutableList()
                                                val moving = mutable.removeAt(actualIdx)
                                                mutable.add(actualIdx - 1, moving)
                                                val relabeled = mutable.mapIndexed { newIdx, it ->
                                                    it.copy(zLabel = "Z$newIdx")
                                                }
                                                onUpdatePayload(payload.copy(layers = relabeled))
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Send layer backward",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    // Visibility toggle
                                    IconButton(
                                        onClick = {
                                            val updated = payload.layers.map {
                                                if (it.id == layer.id) it.copy(visible = !it.visible) else it
                                            }
                                            onUpdatePayload(payload.copy(layers = updated))
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = if (layer.visible) "Hide ${layer.label}" else "Show ${layer.label}",
                                            tint = if (layer.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    // Individual PNG download
                                    IconButton(
                                        onClick = { onDownloadLayerPng(layer) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Download ${layer.label} PNG",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    if (payload.layers.size > 1) {
                                        IconButton(
                                            onClick = {
                                                val filtered = payload.layers.filterNot { it.id == layer.id }
                                                    .mapIndexed { idx, item -> item.copy(zLabel = "Z$idx") }
                                                onUpdatePayload(payload.copy(layers = filtered))
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${layer.label}",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        stageContent(Modifier.weight(0.52f))
                        inspectorContent(Modifier.weight(0.48f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        stageContent(Modifier.fillMaxWidth())
                        inspectorContent(Modifier.fillMaxWidth())
                    }
                }
            }

            // Bottom Background & Relight Studio
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !activeBgTabRelight,
                                onClick = { activeBgTabRelight = false },
                                label = { Text("New background") },
                                modifier = Modifier.testTag("acetate_new_bg_tab")
                            )
                            FilterChip(
                                selected = activeBgTabRelight,
                                onClick = { activeBgTabRelight = true },
                                label = { Text("Relight stack") },
                                modifier = Modifier.testTag("acetate_relight_tab")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("1K", "2K").forEach { res ->
                                FilterChip(
                                    selected = payload.selectedResolution == res,
                                    onClick = {
                                        onUpdatePayload(payload.copy(selectedResolution = res))
                                    },
                                    label = { Text(res) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AcetatePresets.forEach { preset ->
                            FilterChip(
                                selected = bgPrompt.equals(preset, ignoreCase = true),
                                onClick = {
                                    bgPrompt = preset
                                    onApplyBackground(payload, preset, activeBgTabRelight, payload.selectedResolution)
                                },
                                enabled = !isUpdatingBackground,
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = bgPrompt,
                        onValueChange = { bgPrompt = it },
                        placeholder = { Text("Describe a background...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("acetate_background_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = SurpriseBackgrounds[surpriseIndex % SurpriseBackgrounds.size]
                                surpriseIndex++
                                bgPrompt = next
                                onApplyBackground(payload, next, activeBgTabRelight, payload.selectedResolution)
                            },
                            enabled = !isUpdatingBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Surprise me",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Surprise me")
                        }

                        Button(
                            onClick = {
                                val targetPrompt = bgPrompt.trim()
                                    .ifBlank { AcetatePresets.first() }
                                onApplyBackground(payload, targetPrompt, activeBgTabRelight, payload.selectedResolution)
                            },
                            enabled = !isUpdatingBackground,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("acetate_apply_background_button")
                        ) {
                            if (isUpdatingBackground) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Rendering ${payload.selectedResolution}…", maxLines = 1)
                            } else {
                                Text(
                                    if (activeBgTabRelight) "Relight (${payload.selectedResolution})" else "Generate (${payload.selectedResolution})",
                                    maxLines = 1
                                )
                            }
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
    }
}
