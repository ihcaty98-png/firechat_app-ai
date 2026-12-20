package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.StickerItem
import com.example.data.model.StickerPressPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun rememberStickerBitmap(path: String): ImageBitmap? {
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
fun StickerPressCard(
    payload: StickerPressPayload,
    isBusy: Boolean,
    statusMessage: String? = null,
    onAddSticker: (StickerPressPayload, String) -> Unit,
    onRemoveSticker: (StickerPressPayload, String) -> Unit,
    onDownloadStickerPng: (StickerItem, Boolean) -> Unit,
    onDownloadSheetPng: (StickerPressPayload, Boolean) -> Unit,
    onDownloadAllZip: (StickerPressPayload) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSheetTab by remember { mutableStateOf(false) }
    var showCheckerboard by remember { mutableStateOf(true) }
    var showDieCutBorder by remember { mutableStateOf(true) }
    var showKissCutGuides by remember { mutableStateOf(true) }
    var customStickerPrompt by remember(payload.id) { mutableStateOf("") }

    ClaySurface(
        cornerRadius = 20.dp,
        accentColor = MaterialTheme.colorScheme.secondary,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sticker_press_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Mode Switch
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
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Sticker Press",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sticker Press",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${payload.stickers.size} die-cut vinyl PNGs · 300 DPI ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !showSheetTab,
                        onClick = { showSheetTab = false },
                        label = { Text("Stickers") },
                        modifier = Modifier.testTag("sticker_tab_stickers")
                    )
                    FilterChip(
                        selected = showSheetTab,
                        onClick = { showSheetTab = true },
                        label = { Text("300 DPI Sheet") },
                        modifier = Modifier.testTag("sticker_tab_sheet")
                    )
                }
            }

            if (!showSheetTab) {
                // Visual Style Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showCheckerboard,
                        onClick = { showCheckerboard = !showCheckerboard },
                        label = { Text("Checkerboard") },
                        modifier = Modifier.testTag("sticker_toggle_checkerboard")
                    )
                    FilterChip(
                        selected = showDieCutBorder,
                        onClick = { showDieCutBorder = !showDieCutBorder },
                        label = { Text("White Vinyl Border") },
                        modifier = Modifier.testTag("sticker_toggle_border")
                    )
                }

                // Source Photo alongside Die-Cut Vinyl Stickers
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "source_photo") {
                        val srcBmp = rememberStickerBitmap(payload.sourceImagePath)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.width(126.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Source Photo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF141821)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (srcBmp != null) {
                                        Image(
                                            bitmap = srcBmp,
                                            contentDescription = "Source photo reference",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Text(
                                    text = "Input Reference",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(payload.stickers, key = { it.id }) { sticker ->
                        val previewPath = if (showDieCutBorder && sticker.borderedPngPath.isNotBlank()) {
                            sticker.borderedPngPath
                        } else {
                            sticker.rawPngPath
                        }
                        val stickerBmp = rememberStickerBitmap(previewPath)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(152.dp)
                                .testTag("sticker_card_${sticker.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sticker.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (payload.stickers.size > 1) {
                                        IconButton(
                                            onClick = { onRemoveSticker(payload, sticker.id) },
                                            enabled = !isBusy,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove ${sticker.label}",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(0.7.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (showCheckerboard) {
                                        CheckerboardBackdrop(modifier = Modifier.fillMaxSize(), darkTone = true)
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF13161E)))
                                    }
                                    if (stickerBmp != null) {
                                        Image(
                                            bitmap = stickerBmp,
                                            contentDescription = "${sticker.label} die-cut PNG",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(6.dp)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onDownloadStickerPng(sticker, showDieCutBorder) },
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Download PNG",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PNG", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Add (+) New Sticker Inline Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customStickerPrompt,
                        onValueChange = { customStickerPrompt = it },
                        placeholder = { Text("Add sticker pose/theme...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sticker_add_prompt_input")
                    )
                    Button(
                        onClick = {
                            val nextIdea = customStickerPrompt.trim().ifBlank { "Playful thumbs-up expression with subtle sparkle star" }
                            onAddSticker(payload, nextIdea)
                            customStickerPrompt = ""
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sticker_add_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Sticker",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", maxLines = 1)
                        }
                    }
                }
            } else {
                // 300 DPI Printable Sheet Tab
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showKissCutGuides,
                        onClick = { showKissCutGuides = !showKissCutGuides },
                        label = { Text("Kiss-Cut Dashed Guides") },
                        modifier = Modifier.testTag("sticker_toggle_kiss_cut_guides")
                    )
                    Text(
                        text = "2480 × 3508 px · 300 DPI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val activeSheetPath = if (showKissCutGuides && payload.sheetGuidesPath.isNotBlank()) {
                    payload.sheetGuidesPath
                } else {
                    payload.sheetCleanPath
                }
                val sheetBmp = rememberStickerBitmap(activeSheetPath)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 380.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(8.dp)) {
                        if (sheetBmp != null) {
                            Image(
                                bitmap = sheetBmp,
                                contentDescription = "300 DPI Printable Sticker Sheet",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "Generating 300 DPI printable sheet…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray
                            )
                        }
                    }
                }

                Button(
                    onClick = { onDownloadSheetPng(payload, showKissCutGuides) },
                    enabled = !isBusy && activeSheetPath.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sticker_download_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = "Download 300 DPI Sheet",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download Sticker Sheet (300 DPI)")
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = { onDownloadAllZip(payload) },
                enabled = payload.stickers.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .testTag("sticker_download_zip_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = "Download All Stickers ZIP",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download All Stickers (.ZIP)")
            }
        }
    }
}
