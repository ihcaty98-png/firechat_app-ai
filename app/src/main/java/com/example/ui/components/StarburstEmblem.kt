package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TerracottaFlame
import com.example.ui.theme.WarmGold
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StarburstFlameEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animateSpin: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "starburst")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (animateSpin) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Firechat ai starburst emblem" }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = (this.size.minDimension / 2f) * 0.92f * pulse
        val innerR = outerR * 0.24f

        rotate(degrees = rotation, pivot = Offset(cx, cy)) {
            val rays = 10
            for (i in 0 until rays) {
                val angle = (i * (360.0 / rays)) * Math.PI / 180.0
                val halfSpread = 0.16
                val tipX = cx + (outerR * cos(angle)).toFloat()
                val tipY = cy + (outerR * sin(angle)).toFloat()
                val leftX = cx + (innerR * cos(angle - halfSpread)).toFloat()
                val leftY = cy + (innerR * sin(angle - halfSpread)).toFloat()
                val rightX = cx + (innerR * cos(angle + halfSpread)).toFloat()
                val rightY = cy + (innerR * sin(angle + halfSpread)).toFloat()

                val rayPath = Path().apply {
                    moveTo(cx, cy)
                    lineTo(leftX, leftY)
                    lineTo(tipX, tipY)
                    lineTo(rightX, rightY)
                    close()
                }
                drawPath(
                    path = rayPath,
                    brush = Brush.radialGradient(
                        colors = listOf(WarmGold, TerracottaFlame),
                        center = Offset(cx, cy),
                        radius = outerR
                    )
                )
            }
        }

        // Core geometric flame drop
        val flamePath = Path().apply {
            moveTo(cx, cy - outerR * 0.42f)
            cubicTo(
                cx + outerR * 0.34f, cy - outerR * 0.05f,
                cx + outerR * 0.30f, cy + outerR * 0.34f,
                cx, cy + outerR * 0.38f
            )
            cubicTo(
                cx - outerR * 0.30f, cy + outerR * 0.34f,
                cx - outerR * 0.34f, cy - outerR * 0.05f,
                cx, cy - outerR * 0.42f
            )
            close()
        }
        drawPath(
            path = flamePath,
            color = TerracottaFlame
        )
    }
}

@Composable
fun CircularPipelineProgressCard(
    progress: Float,
    stageLabel: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "pipelineProgress"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val activeColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(52.dp)
                ) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        val stroke = 4.5.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(activeColor, WarmGold, activeColor)),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Studio Pipeline Active",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel active task",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
