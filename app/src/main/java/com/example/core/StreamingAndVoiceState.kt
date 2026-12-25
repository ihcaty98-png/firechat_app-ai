package com.example.core

import androidx.compose.runtime.Immutable

@Immutable
data class StreamingMessageState(
    val messageId: String = "",
    val sessionId: String = "",
    val text: String = "",
    val modelUsed: String = "Firechat Ai",
    val isLockedComplete: Boolean = false,
    val activityStage: String = "Thinking",
    val thinkingSummary: String = "",
    val confidencePercent: Int = 92,
    val tokenEstimate: Int = 0
)

@Immutable
data class LiveCallCameraState(
    val cameraEnabled: Boolean = false,
    val lensFacingFront: Boolean = false,
    val supportsConcurrentDual: Boolean = false,
    val dualPipEnabled: Boolean = false,
    val isInspectingFrame: Boolean = false,
    val lastInspectedSummary: String = ""
)

enum class ChartDisplayKind {
    BAR,
    LINE,
    PIE
}

@Immutable
data class ParsedTableData(
    val headers: List<String>,
    val rows: List<List<String>>
)

@Immutable
data class ParsedChartSeries(
    val title: String,
    val labels: List<String>,
    val values: List<Float>,
    val unit: String = ""
)

@Immutable
data class ParsedDiffLine(
    val lineNumberLabel: String,
    val kind: Char, // '+', '-', ' '
    val content: String
)

@Immutable
data class ParsedDiffBlock(
    val title: String,
    val lines: List<ParsedDiffLine>
)

@Immutable
data class ParsedStructuredVisual(
    val tables: List<ParsedTableData> = emptyList(),
    val charts: List<ParsedChartSeries> = emptyList(),
    val diffs: List<ParsedDiffBlock> = emptyList(),
    val kpis: List<Pair<String, String>> = emptyList()
) {
    val hasAnyVisual: Boolean
        get() = tables.isNotEmpty() || charts.isNotEmpty() || diffs.isNotEmpty() || kpis.isNotEmpty()
}

/**
 * Monotonically merges incoming stream snapshots or chunks into [existing] so text
 * never regresses, gets wiped during provider failover, or drops partial tokens.
 */
fun mergeStreamingChunk(existing: String, incoming: String): String {
    if (incoming.isBlank()) return existing
    if (existing.isBlank()) return incoming
    if (incoming == existing) return existing
    if (incoming.startsWith(existing)) return incoming
    if (existing.startsWith(incoming)) return existing

    // Handle overlapping boundary chunks cleanly if provider restarts partial delta
    val maxOverlap = minOf(existing.length, incoming.length, 64)
    for (overlap in maxOverlap downTo 4) {
        if (existing.endsWith(incoming.substring(0, overlap))) {
            return existing + incoming.substring(overlap)
        }
    }

    // If incoming is substantially longer replacement (e.g. corrected cumulative buffer), keep longer
    return if (incoming.length >= existing.length) {
        incoming
    } else {
        existing
    }
}

fun parseStructuredVisual(rawText: String): ParsedStructuredVisual {
    if (rawText.isBlank()) return ParsedStructuredVisual()
    val tables = mutableListOf<ParsedTableData>()
    val charts = mutableListOf<ParsedChartSeries>()
    val diffs = mutableListOf<ParsedDiffBlock>()
    val kpis = mutableListOf<Pair<String, String>>()

    val lines = rawText.lines()
    var i = 0
    while (i < lines.size) {
        val line = lines[i].trim()
        // Parse markdown pipe tables
        if (line.startsWith("|") && line.contains("|") && i + 1 < lines.size) {
            val sep = lines[i + 1].trim()
            if (sep.startsWith("|") && sep.contains("---")) {
                val headers = splitMarkdownRow(line)
                val rows = mutableListOf<List<String>>()
                var j = i + 2
                while (j < lines.size) {
                    val rowLine = lines[j].trim()
                    if (!rowLine.startsWith("|")) break
                    val parsedRow = splitMarkdownRow(rowLine)
                    if (parsedRow.isNotEmpty()) {
                        rows += parsedRow.take(headers.size)
                    }
                    j++
                }
                if (headers.size >= 2 && rows.isNotEmpty()) {
                    tables += ParsedTableData(headers = headers, rows = rows.take(25))
                    extractChartFromTable(headers, rows)?.let { charts += it }
                }
                i = j
                continue
            }
        }

        // Parse fenced CSV / TSV blocks
        if (line.startsWith("```csv", ignoreCase = true)) {
            val csvLines = mutableListOf<String>()
            var j = i + 1
            while (j < lines.size && !lines[j].trim().startsWith("```")) {
                if (lines[j].isNotBlank()) csvLines += lines[j]
                j++
            }
            if (csvLines.size >= 2) {
                val headers = csvLines.first().split(",").map { it.trim().trim('"') }.filter { it.isNotBlank() }
                val rows = csvLines.drop(1).map { r ->
                    r.split(",").map { it.trim().trim('"') }
                }.filter { it.size >= 2 }
                if (headers.size >= 2 && rows.isNotEmpty()) {
                    tables += ParsedTableData(headers = headers, rows = rows.take(25))
                    extractChartFromTable(headers, rows)?.let { charts += it }
                }
            }
            i = j + 1
            continue
        }

        // Parse fenced diff blocks
        if (line.startsWith("```diff", ignoreCase = true)) {
            val diffLines = mutableListOf<ParsedDiffLine>()
            var oldLn = 1
            var newLn = 1
            var j = i + 1
            while (j < lines.size && !lines[j].trim().startsWith("```")) {
                val raw = lines[j]
                when {
                    raw.startsWith("@@") || raw.startsWith("---") || raw.startsWith("+++") -> Unit
                    raw.startsWith("+") -> {
                        diffLines += ParsedDiffLine("+$newLn", '+', raw.drop(1))
                        newLn++
                    }
                    raw.startsWith("-") -> {
                        diffLines += ParsedDiffLine("-$oldLn", '-', raw.drop(1))
                        oldLn++
                    }
                    else -> {
                        diffLines += ParsedDiffLine("$newLn", ' ', raw.removePrefix(" "))
                        oldLn++
                        newLn++
                    }
                }
                j++
            }
            if (diffLines.isNotEmpty()) {
                diffs += ParsedDiffBlock(title = "Code Diff", lines = diffLines.take(60))
            }
            i = j + 1
            continue
        }
        i++
    }

    // Extract label: numeric / percentage bullet pairs if no table chart existed
    if (charts.isEmpty()) {
        val bulletLabels = mutableListOf<String>()
        val bulletValues = mutableListOf<Float>()
        val bulletRegex = Regex("""^[-*•]\s+\*{0,2}([^:*\n]{2,32})\*{0,2}\s*[:—-]\s*([+-]?\d+(?:[.,]\d+)?%?)(?:\s+[^\n]*)?$""")
        lines.forEach { rawLine ->
            val match = bulletRegex.find(rawLine.trim()) ?: return@forEach
            val label = match.groupValues[1].trim()
            val numRaw = match.groupValues[2].replace(",", "").removeSuffix("%")
            val num = numRaw.toFloatOrNull() ?: return@forEach
            if (label.isNotBlank() && num >= 0f && bulletLabels.size < 8) {
                bulletLabels += label
                bulletValues += num
            }
        }
        if (bulletLabels.size >= 3) {
            charts += ParsedChartSeries(
                title = "Data Breakdown",
                labels = bulletLabels,
                values = bulletValues
            )
        }
    }

    // Real KPI summary cards when numeric table or chart rows exist
    charts.firstOrNull()?.let { firstChart ->
        if (firstChart.values.isNotEmpty()) {
            val total = firstChart.values.sum()
            val maxIdx = firstChart.values.indices.maxByOrNull { firstChart.values[it] } ?: 0
            kpis += "Peak" to "${firstChart.labels.getOrNull(maxIdx).orEmpty()} (${formatCompactMetric(firstChart.values[maxIdx])})"
            kpis += "Total" to formatCompactMetric(total)
            kpis += "Items" to firstChart.values.size.toString()
        }
    }

    return ParsedStructuredVisual(
        tables = tables,
        charts = charts,
        diffs = diffs,
        kpis = kpis.take(3)
    )
}

private fun splitMarkdownRow(line: String): List<String> =
    line.trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split("|")
        .map { it.trim().replace("**", "") }

private fun extractChartFromTable(headers: List<String>, rows: List<List<String>>): ParsedChartSeries? {
    if (headers.size < 2 || rows.size < 2) return null
    val numericColIdx = (1 until headers.size).firstOrNull { colIdx ->
        val parsed = rows.mapNotNull { row ->
            row.getOrNull(colIdx)?.let(::parseLeadingNumeric)
        }
        parsed.size >= 2 && parsed.any { it > 0f }
    } ?: return null

    val labels = mutableListOf<String>()
    val values = mutableListOf<Float>()
    rows.take(10).forEach { row ->
        val lbl = row.getOrNull(0).orEmpty().take(18)
        val valNum = row.getOrNull(numericColIdx)?.let(::parseLeadingNumeric)
        if (lbl.isNotBlank() && valNum != null && valNum >= 0f) {
            labels += lbl
            values += valNum
        }
    }
    return if (values.size >= 2) {
        ParsedChartSeries(
            title = headers[numericColIdx],
            labels = labels,
            values = values
        )
    } else null
}

private fun parseLeadingNumeric(raw: String): Float? {
    val clean = raw.trim().replace(",", "").replace("$", "").replace("%", "").replace("MMK", "", ignoreCase = true).trim()
    val match = Regex("""^-?\d+(?:\.\d+)?""").find(clean)?.value ?: return null
    return match.toFloatOrNull()
}

private fun formatCompactMetric(v: Float): String {
    return if (v % 1f == 0f) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)
}
