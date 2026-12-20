package com.example.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AnimatedReelPayload
import com.example.data.model.MessageArtifactInfo
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import kotlinx.serialization.json.Json

private val reelJsonParser = Json { ignoreUnknownKeys = true }

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InlineAnimatedReelCard(
    artifact: MessageArtifactInfo,
    onOpenFullscreen: (ArtifactPayload) -> Unit,
    @Suppress("UNUSED_PARAMETER") onDownloadHtml: (MessageArtifactInfo) -> Unit
) {
    val payload = remember(artifact.animatedReelJson) {
        artifact.animatedReelJson?.let { raw ->
            runCatching { reelJsonParser.decodeFromString<AnimatedReelPayload>(raw) }.getOrNull()
        }
    } ?: return

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showMotionPlan by remember { mutableStateOf(false) }

    val ratioFloat = when (payload.aspectRatio.trim()) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        else -> 9f / 16f
    }

    ClaySurface(
        cornerRadius = 18.dp,
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inline_animated_reel_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = payload.title,
                            style = MaterialTheme.typography.titleSmall.withMyanmarSupport(payload.title),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Animated Motion Reel · ${payload.aspectRatio} · ${payload.durationSec}s Loop",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .then(
                            if (ratioFloat < 0.8f) Modifier.widthIn(max = 235.dp) else Modifier.fillMaxWidth()
                        )
                        .aspectRatio(ratioFloat)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                setBackgroundColor(android.graphics.Color.BLACK)
                                webViewClient = WebViewClient()
                                loadDataWithBaseURL(
                                    "https://firechat.local/",
                                    payload.htmlContent,
                                    "text/html",
                                    "utf-8",
                                    null
                                )
                                webViewRef = this
                            }
                        },
                        update = { view ->
                            webViewRef = view
                            if (view.tag != payload.id) {
                                view.tag = payload.id
                                view.loadDataWithBaseURL(
                                    "https://firechat.local/",
                                    payload.htmlContent,
                                    "text/html",
                                    "utf-8",
                                    null
                                )
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        webViewRef?.evaluateJavascript(
                            "if(window.__firechatReplay){window.__firechatReplay();}else{location.reload();}",
                            null
                        )
                    }
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Replay")
                }
                OutlinedButton(
                    onClick = {
                        onOpenFullscreen(
                            ArtifactPayload(
                                title = payload.title,
                                language = "html",
                                sourceCode = payload.htmlContent,
                                previewHtml = payload.htmlContent,
                                isRunnableWeb = true
                            )
                        )
                    }
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Fullscreen")
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMotionPlan = !showMotionPlan }
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Motion Plan (${payload.beats.size} beats)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (showMotionPlan) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Motion Plan",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showMotionPlan) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (payload.concept.isNotBlank()) {
                                Text(
                                    text = payload.concept,
                                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(payload.concept),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (payload.paletteSummary.isNotBlank() || payload.soundDesignNote.isNotBlank()) {
                                Text(
                                    text = "Palette: ${payload.paletteSummary} · Audio: ${payload.soundDesignNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            payload.beats.forEach { beat ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${beat.phase} (${beat.timeWindow})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = beat.curve,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = StudioMonoFamily,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (beat.detail.isNotBlank()) {
                                        Text(
                                            text = beat.detail,
                                            style = MaterialTheme.typography.bodySmall.withMyanmarSupport(beat.detail),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (payload.harnessChecks.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                Text(
                                    text = "The Harness QA Checks",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                                payload.harnessChecks.forEach { check ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = check,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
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
