package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.StreamingMessageState
import com.example.data.model.AgentStepItem
import com.example.data.model.AgentStepStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val StreamActivityStages = listOf(
    "Thinking",
    "Searching",
    "Browsing",
    "Reading",
    "Analyzing",
    "Planning",
    "Executing",
    "Verifying",
    "Streaming"
)

@Composable
fun StreamingThinkingIndicatorCard(
    streamState: StreamingMessageState?,
    streamText: String,
    activeSteps: List<AgentStepItem>,
    isProChat: Boolean,
    isTeamRun: Boolean,
    isAdminUser: Boolean,
    modifier: Modifier = Modifier
) {
    var thoughtExpanded by remember(streamState?.messageId) { mutableStateOf(false) }

    val stageLabel = remember(streamState?.activityStage, streamText, activeSteps) {
        when {
            !streamState?.activityStage.isNullOrBlank() -> streamState!!.activityStage
            activeSteps.any { it.status == AgentStepStatus.ACTIVE } ->
                inferStageFromStep(activeSteps.first { it.status == AgentStepStatus.ACTIVE }.title)
            streamText.isNotBlank() -> "Streaming"
            else -> "Thinking"
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "streaming_orb_transition")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_phase"
    )
    val eqPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )

    val primaryAccent = if (isProChat) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary
    val secondaryAccent = Color(0xFF38BDF8)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.34f)),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("streaming_thinking_indicator_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Breathing AI Orb + Pulse Ring + Orbital Dots
                Canvas(modifier = Modifier.size(34.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.24f
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.20f),
                        radius = baseR * 1.45f * breathScale,
                        center = center
                    )
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.55f),
                        radius = baseR * 1.25f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.9f), primaryAccent),
                            center = center,
                            radius = baseR * breathScale
                        ),
                        radius = baseR * breathScale.coerceAtMost(1.08f),
                        center = center
                    )
                    for (dotIdx in 0 until 3) {
                        val rad = ((orbitAngle + dotIdx * 120f) * PI / 180.0).toFloat()
                        val orbitR = baseR * 1.55f
                        drawCircle(
                            color = if (dotIdx == 0) secondaryAccent else primaryAccent,
                            radius = 2.1.dp.toPx(),
                            center = Offset(
                                x = center.x + cos(rad) * orbitR,
                                y = center.y + sin(rad) * orbitR
                            )
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$stageLabel…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        // Mini Wave Equalizer
                        Canvas(
                            modifier = Modifier
                                .width(26.dp)
                                .height(14.dp)
                        ) {
                            val barCount = 4
                            val barW = size.width / (barCount * 2f)
                            for (i in 0 until barCount) {
                                val amp = 0.35f + 0.65f * ((sin(eqPhase + i * 1.2f) + 1f) * 0.5f)
                                val barH = size.height * amp
                                drawRoundRect(
                                    color = primaryAccent,
                                    topLeft = Offset(x = i * barW * 2f, y = (size.height - barH) / 2f),
                                    size = Size(width = barW, height = barH),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThinkingMetaBadge(
                            label = if (isProChat) "Pro Reasoning" else "Adaptive Reply",
                            accent = primaryAccent
                        )
                        if (isTeamRun) {
                            ThinkingMetaBadge(
                                label = "Multi-Agent Team",
                                accent = secondaryAccent
                            )
                        }
                        if (isAdminUser && streamState != null) {
                            if (streamState.modelUsed.isNotBlank()) {
                                ThinkingMetaBadge(
                                    label = streamState.modelUsed.take(28),
                                    accent = EmeraldSuccess
                                )
                            }
                            if (streamState.tokenEstimate > 0) {
                                ThinkingMetaBadge(
                                    label = "~${streamState.tokenEstimate} tok",
                                    accent = AmberWarning
                                )
                            }
                        }
                    }
                }

                if (activeSteps.isNotEmpty() || !streamState?.thinkingSummary.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { thoughtExpanded = !thoughtExpanded }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("toggle_thinking_timeline_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = "Toggle thinking details",
                            tint = primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = if (thoughtExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Real-time activity stage strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreamActivityStages.forEach { stage ->
                    val isCurrent = stage.equals(stageLabel, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isCurrent) {
                            primaryAccent.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
                        },
                        border = if (isCurrent) BorderStroke(1.dp, primaryAccent.copy(alpha = 0.65f)) else null
                    ) {
                        Text(
                            text = stage,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Morphing shimmer placeholder while waiting for first characters
            if (streamText.isBlank()) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    drawRoundRect(color = trackColor, cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    val sweepW = size.width * 0.42f
                    val startX = (size.width + sweepW) * shimmerPhase - sweepW
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, primaryAccent.copy(alpha = 0.45f), Color.Transparent),
                            startX = startX,
                            endX = startX + sweepW
                        ),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }

            AnimatedVisibility(visible = thoughtExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!streamState?.thinkingSummary.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = streamState!!.thinkingSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    activeSteps.forEach { step ->
                        val stepColor = when (step.status) {
                            AgentStepStatus.DONE -> EmeraldSuccess
                            AgentStepStatus.ACTIVE -> primaryAccent
                            AgentStepStatus.ERROR -> MaterialTheme.colorScheme.error
                            AgentStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (step.status == AgentStepStatus.DONE) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = stepColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(stepColor)
                                )
                            }
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (step.detail.isNotBlank()) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = stepColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingMetaBadge(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.4f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

private fun inferStageFromStep(title: String): String {
    val low = title.lowercase()
    return when {
        "search" in low -> "Searching"
        "brows" in low || "web" in low || "url" in low -> "Browsing"
        "read" in low || "attach" in low || "file" in low -> "Reading"
        "analy" in low -> "Analyzing"
        "plan" in low -> "Planning"
        "exec" in low || "run" in low || "build" in low -> "Executing"
        "verif" in low || "check" in low -> "Verifying"
        else -> "Thinking"
    }
}
