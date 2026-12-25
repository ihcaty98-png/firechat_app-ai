package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ChartDisplayKind
import com.example.core.ParsedChartSeries
import com.example.core.ParsedDiffBlock
import com.example.core.ParsedTableData
import com.example.core.parseStructuredVisual
import com.example.data.model.ChatMessage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import java.util.Locale

private val ChartPalette = listOf(
    Color(0xFF7C3AED),
    Color(0xFF38BDF8),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFF43F5E),
    Color(0xFFA78BFA),
    Color(0xFF2DD4BF)
)

@Composable
fun ResponseDataVisualsCard(
    rawText: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(rawText) { parseStructuredVisual(rawText) }
    if (!parsed.hasAnyVisual) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (parsed.kpis.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                parsed.kpis.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = StudioMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        parsed.charts.forEach { series ->
            InteractiveCanvasChartCard(series = series)
        }

        parsed.tables.forEach { table ->
            ScrollableStructuredTableCard(table = table)
        }

        parsed.diffs.forEach { diffBlock ->
            StructuredDiffViewerCard(diff = diffBlock)
        }
    }
}

@Composable
private fun InteractiveCanvasChartCard(series: ParsedChartSeries) {
    var selectedKind by remember(series.title) { mutableStateOf(ChartDisplayKind.BAR) }
    val maxVal = remember(series.values) { (series.values.maxOrNull() ?: 1f).coerceAtLeast(1f) }
    val totalVal = remember(series.values) { series.values.sum().coerceAtLeast(1f) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = series.title.ifBlank { "Chart" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChartDisplayKind.entries.forEach { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            label = {
                                Text(
                                    text = when (kind) {
                                        ChartDisplayKind.BAR -> "Bar"
                                        ChartDisplayKind.LINE -> "Line"
                                        ChartDisplayKind.PIE -> "Pie"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            when (selectedKind) {
                ChartDisplayKind.BAR -> {
                    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .padding(top = 4.dp)
                    ) {
                        val n = series.values.size.coerceAtLeast(1)
                        val slotW = size.width / n
                        val barW = (slotW * 0.56f).coerceAtLeast(10f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height - 2f),
                            end = Offset(size.width, size.height - 2f),
                            strokeWidth = 1.dp.toPx()
                        )
                        series.values.forEachIndexed { idx, v ->
                            val frac = (v / maxVal).coerceIn(0.04f, 1f)
                            val barH = (size.height - 12.dp.toPx()) * frac
                            val left = idx * slotW + (slotW - barW) / 2f
                            val top = size.height - barH
                            drawRoundRect(
                                color = ChartPalette[idx % ChartPalette.size],
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }

                ChartDisplayKind.LINE -> {
                    val lineColor = ChartPalette[0]
                    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height - 2f),
                            end = Offset(size.width, size.height - 2f),
                            strokeWidth = 1.dp.toPx()
                        )
                        val count = series.values.size
                        val stepX = if (count > 1) size.width / (count - 1) else size.width
                        val path = Path()
                        val points = series.values.mapIndexed { idx, v ->
                            val x = if (count > 1) idx * stepX else size.width / 2f
                            val y = size.height - ((v / maxVal).coerceIn(0f, 1f) * (size.height - 14.dp.toPx())) - 6.dp.toPx()
                            Offset(x, y)
                        }
                        points.forEachIndexed { idx, pt ->
                            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        points.forEachIndexed { idx, pt ->
                            drawCircle(
                                color = ChartPalette[idx % ChartPalette.size],
                                radius = 4.5.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                ChartDisplayKind.PIE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Canvas(modifier = Modifier.size(120.dp)) {
                            var startAngle = -90f
                            val strokeW = 24.dp.toPx()
                            series.values.forEachIndexed { idx, v ->
                                val sweep = (v / totalVal) * 360f
                                drawArc(
                                    color = ChartPalette[idx % ChartPalette.size],
                                    startAngle = startAngle,
                                    sweepAngle = sweep.coerceAtLeast(2f),
                                    useCenter = false,
                                    style = Stroke(width = strokeW)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            series.labels.take(5).forEachIndexed { idx, lbl ->
                                val pct = ((series.values[idx] / totalVal) * 100f).toInt()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(ChartPalette[idx % ChartPalette.size])
                                    )
                                    Text(
                                        text = "$lbl ($pct%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                series.labels.forEachIndexed { idx, lbl ->
                    val valNum = series.values.getOrNull(idx) ?: 0f
                    val valText = if (valNum % 1f == 0f) valNum.toInt().toString() else String.format(Locale.US, "%.1f", valNum)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ChartPalette[idx % ChartPalette.size].copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$lbl: $valText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollableStructuredTableCard(table: ParsedTableData) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                table.headers.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(min = 84.dp, max = 180.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            table.rows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (rIdx % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f)
                        )
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    table.headers.indices.forEach { colIdx ->
                        Text(
                            text = row.getOrNull(colIdx).orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = StudioMonoFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(min = 84.dp, max = 180.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StructuredDiffViewerCard(diff: ParsedDiffBlock) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E131D),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = diff.title,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = StudioMonoFamily,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF93C5FD)
            )
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                diff.lines.forEach { dl ->
                    val bg = when (dl.kind) {
                        '+' -> EmeraldSuccess.copy(alpha = 0.16f)
                        '-' -> CrimsonError.copy(alpha = 0.16f)
                        else -> Color.Transparent
                    }
                    val fg = when (dl.kind) {
                        '+' -> EmeraldSuccess
                        '-' -> CrimsonError
                        else -> Color(0xFFE2E8F0)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = dl.lineNumberLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            color = fg.copy(alpha = 0.7f),
                            modifier = Modifier.width(34.dp)
                        )
                        Text(
                            text = "${dl.kind} ${dl.content}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = StudioMonoFamily,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ResponseConfidenceAndFeedbackToolbar(
    message: ChatMessage,
    isCopied: Boolean,
    isPinned: Boolean,
    feedbackVote: String?,
    isTranslated: Boolean,
    isTranslating: Boolean,
    onCopyMessage: () -> Unit,
    onRegenerateMessage: () -> Unit,
    onReadAloudMessage: () -> Unit,
    onExportMessage: () -> Unit,
    onCopyShareLink: () -> Unit,
    onSaveAsRoutine: () -> Unit,
    onTogglePin: () -> Unit,
    onSubmitFeedback: (rating: String, detail: String) -> Unit,
    onToggleTranslate: () -> Unit,
    onQuoteReply: () -> Unit
) {
    var showDownvoteDialog by remember(message.id) { mutableStateOf(false) }
    var feedbackNote by remember(message.id) { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Confidence badge strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = EmeraldSuccess.copy(alpha = 0.12f),
                border = BorderStroke(0.6.dp, EmeraldSuccess.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Grounded Reply",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (isPinned) {
                Text(
                    text = "Pinned",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Scrollable 48dp touch-target toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ToolbarPillAction(
                icon = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                label = if (isCopied) "Copied" else "Copy",
                tint = if (isCopied) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                onClick = onCopyMessage
            )
            ToolbarPillAction(
                icon = Icons.Rounded.ThumbUp,
                label = "Helpful",
                tint = if (feedbackVote == "UP") EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSubmitFeedback("UP", "") }
            )
            ToolbarPillAction(
                icon = Icons.Rounded.ThumbDown,
                label = "Issue",
                tint = if (feedbackVote == "DOWN") CrimsonError else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { showDownvoteDialog = true }
            )
            ToolbarPillAction(
                icon = Icons.Rounded.Translate,
                label = if (isTranslating) "Translating…" else if (isTranslated) "Original" else "MY/EN",
                tint = if (isTranslated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                isLoading = isTranslating,
                onClick = onToggleTranslate
            )
            ToolbarPillAction(
                icon = if (isPinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = if (isPinned) "Saved" else "Pin",
                tint = if (isPinned) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onTogglePin
            )
            ToolbarPillAction(
                icon = Icons.Rounded.FormatQuote,
                label = "Quote",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onQuoteReply
            )
            ToolbarPillAction(
                icon = Icons.Rounded.Refresh,
                label = "Regenerate",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onRegenerateMessage
            )
            ToolbarPillAction(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                label = "Read",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onReadAloudMessage
            )
            ToolbarPillAction(
                icon = Icons.Rounded.Link,
                label = "Link",
                tint = Color(0xFF3B82F6),
                onClick = onCopyShareLink
            )
            ToolbarPillAction(
                icon = Icons.Rounded.Share,
                label = "Export",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onExportMessage
            )
            ToolbarPillAction(
                icon = Icons.Rounded.Schedule,
                label = "Routine",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onSaveAsRoutine
            )
        }
    }

    if (showDownvoteDialog) {
        AlertDialog(
            onDismissRequest = { showDownvoteDialog = false },
            title = { Text("Share Feedback") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "What could be improved in this reply?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = feedbackNote,
                        onValueChange = { feedbackNote = it },
                        label = { Text("Optional details") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitFeedback("DOWN", feedbackNote.trim())
                        showDownvoteDialog = false
                    }
                ) {
                    Text("Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownvoteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ToolbarPillAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = tint)
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}
