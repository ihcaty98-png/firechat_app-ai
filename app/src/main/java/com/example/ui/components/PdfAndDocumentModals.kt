package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.PdfVisualStyle
import com.example.media.PdfDesignStudioEngine
import com.example.ui.theme.StudioMonoFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfMultiPagePreviewModal(
    artifact: MessageArtifactInfo,
    onSwitchStyle: (PdfVisualStyle) -> Unit,
    onDownloadPdf: (File, String) -> Unit,
    onSharePdf: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val activeStyle = remember(artifact.pdfStyle) { PdfVisualStyle.fromRaw(artifact.pdfStyle) }
    var pageBitmaps by remember(artifact.filePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember(artifact.filePath) { mutableStateOf(true) }

    LaunchedEffect(artifact.filePath) {
        isLoading = true
        pageBitmaps = PdfDesignStudioEngine.renderPdfPagesForPreview(File(artifact.filePath))
        isLoading = false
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RedPdfEmblemIcon(size = 28.dp)
                            Column {
                                Text(
                                    text = artifact.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeStyle.id} · ${pageBitmaps.size.coerceAtLeast(artifact.pageCount)} Page(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { onSharePdf(File(artifact.filePath)) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share PDF")
                        }
                        Button(
                            onClick = { onDownloadPdf(File(artifact.filePath), "${artifact.title}.pdf") },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download PDF")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close PDF preview")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF171615))
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RedPdfEmblemIcon(size = 22.dp)
                    PdfVisualStyle.entries.forEach { style ->
                        FilterChip(
                            selected = style == activeStyle,
                            onClick = { if (style != activeStyle) onSwitchStyle(style) },
                            label = { Text(style.id) }
                        )
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "Rendering paginated preview…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                } else if (pageBitmaps.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Unable to render PDF preview pages on this device — tap Download PDF to save.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(pageBitmaps) { index, bmp ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "PDF Page ${index + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(595f / 842f)
                                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF22201E))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Page ${index + 1} of ${pageBitmaps.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD6D2CA)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDiffEditorModal(
    artifact: MessageArtifactInfo,
    onSaveEditedContent: (updatedText: String) -> Unit,
    onDownloadDocument: (title: String, ext: String, content: String) -> Unit,
    onCompilePdf: (title: String, content: String, style: PdfVisualStyle) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editedText by remember(artifact.editableContent) {
        mutableStateOf(artifact.editableContent.orEmpty())
    }
    var selectedPdfStyle by remember { mutableStateOf(PdfVisualStyle.fromRaw(artifact.pdfStyle)) }
    val originalText = artifact.originalContent.orEmpty()
    val diffLines = remember(originalText, editedText) { computeLineDiff(originalText, editedText) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = artifact.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Live Document Editor & Diff",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        OutlinedButton(
                            onClick = { onSaveEditedContent(editedText) },
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close editor")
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
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Live Editor") },
                        icon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Diff View") },
                        icon = { Icon(Icons.Rounded.Difference, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = editedText,
                            onValueChange = { editedText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = StudioMonoFamily),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF141312)),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(diffLines) { _, line ->
                            val bg = when (line.type) {
                                DiffType.ADDED -> Color(0xFF173A24)
                                DiffType.REMOVED -> Color(0xFF421C1C)
                                DiffType.UNCHANGED -> Color.Transparent
                            }
                            val fg = when (line.type) {
                                DiffType.ADDED -> Color(0xFF86EFAC)
                                DiffType.REMOVED -> Color(0xFFFCA5A5)
                                DiffType.UNCHANGED -> Color(0xFFD6D2CA)
                            }
                            val prefix = when (line.type) {
                                DiffType.ADDED -> "+ "
                                DiffType.REMOVED -> "- "
                                DiffType.UNCHANGED -> "  "
                            }
                            Text(
                                text = "$prefix${line.text}",
                                fontFamily = StudioMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = fg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Surface(
                    tonalElevation = 3.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "PDF Style:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            PdfVisualStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = st == selectedPdfStyle,
                                    onClick = { selectedPdfStyle = st },
                                    label = { Text(st.id) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onDownloadDocument(
                                        artifact.title,
                                        artifact.fileExtension.ifBlank { "md" },
                                        editedText
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export .${artifact.fileExtension.ifBlank { "md" }}")
                            }
                            Button(
                                onClick = {
                                    onCompilePdf(artifact.title, editedText, selectedPdfStyle)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class DiffType { UNCHANGED, ADDED, REMOVED }
private data class DiffLine(val type: DiffType, val text: String)

private fun computeLineDiff(original: String, edited: String): List<DiffLine> {
    val origLines = original.lines()
    val editLines = edited.lines()
    if (original.isBlank()) {
        return editLines.map { DiffLine(DiffType.ADDED, it) }
    }
    val origSet = origLines.toSet()
    val editSet = editLines.toSet()
    val result = mutableListOf<DiffLine>()

    var i = 0
    var j = 0
    while (i < origLines.size || j < editLines.size) {
        val o = origLines.getOrNull(i)
        val e = editLines.getOrNull(j)
        when {
            o != null && e != null && o == e -> {
                result.add(DiffLine(DiffType.UNCHANGED, e))
                i++
                j++
            }
            o != null && o !in editSet -> {
                result.add(DiffLine(DiffType.REMOVED, o))
                i++
            }
            e != null && e !in origSet -> {
                result.add(DiffLine(DiffType.ADDED, e))
                j++
            }
            e != null -> {
                result.add(DiffLine(DiffType.ADDED, e))
                j++
            }
            else -> {
                if (o != null) result.add(DiffLine(DiffType.REMOVED, o))
                i++
            }
        }
        if (result.size > 400) break
    }
    return result
}
