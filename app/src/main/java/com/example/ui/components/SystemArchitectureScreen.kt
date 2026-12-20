package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProvider
import com.example.data.model.ByokSettings
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily

private data class ArchitectureProviderStatus(
    val provider: AiProvider,
    val roleLabel: String,
    val isReady: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SystemArchitectureScreen(
    byokSettings: ByokSettings,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    fun isProviderReady(provider: AiProvider): Boolean {
        if (!byokSettings.isProviderEnabled(provider)) return false
        return if (provider == AiProvider.GEMINI) {
            byokSettings.allGeminiKeys().isNotEmpty()
        } else {
            byokSettings.activeKeysFor(provider).isNotEmpty()
        }
    }

    val llmNodes = listOf(
        ArchitectureProviderStatus(AiProvider.GEMINI, "Chat · Vision · Imagen · Veo", isProviderReady(AiProvider.GEMINI)),
        ArchitectureProviderStatus(AiProvider.ANTHROPIC, "Claude Reasoning & Vision", isProviderReady(AiProvider.ANTHROPIC)),
        ArchitectureProviderStatus(AiProvider.OPENAI, "ChatGPT & Image API", isProviderReady(AiProvider.OPENAI)),
        ArchitectureProviderStatus(AiProvider.DEEPSEEK, "DeepSeek Chat & Reasoner", isProviderReady(AiProvider.DEEPSEEK)),
        ArchitectureProviderStatus(AiProvider.APINEX, "claude-fable-5.2 · opus-5.5", isProviderReady(AiProvider.APINEX)),
        ArchitectureProviderStatus(AiProvider.OPENROUTER, "Multi-Model Aggregator", isProviderReady(AiProvider.OPENROUTER)),
        ArchitectureProviderStatus(AiProvider.GROQ, "Ultra-Fast LLM & Whisper STT", isProviderReady(AiProvider.GROQ)),
        ArchitectureProviderStatus(AiProvider.KILO, "Coding Gateway", isProviderReady(AiProvider.KILO)),
        ArchitectureProviderStatus(AiProvider.CLOUDFLARE, "Workers Edge AI", isProviderReady(AiProvider.CLOUDFLARE)),
        ArchitectureProviderStatus(AiProvider.Z_AI, "GLM Reasoning", isProviderReady(AiProvider.Z_AI)),
        ArchitectureProviderStatus(AiProvider.KIMI, "Long Context LLM", isProviderReady(AiProvider.KIMI)),
        ArchitectureProviderStatus(AiProvider.GROK, "xAI Grok", isProviderReady(AiProvider.GROK))
    )

    val imageVideoNodes = listOf(
        ArchitectureProviderStatus(AiProvider.NANO_BANANA, "Photo Gen & 2-Photo Edit", isProviderReady(AiProvider.NANO_BANANA)),
        ArchitectureProviderStatus(AiProvider.SEEDREAM_ARK, "Seedream 4.5 & Seedance", isProviderReady(AiProvider.SEEDREAM_ARK)),
        ArchitectureProviderStatus(AiProvider.KLING, "Kling T2V / I2V", isProviderReady(AiProvider.KLING)),
        ArchitectureProviderStatus(AiProvider.RUNWAY, "Runway Gen-4 / Gen-3", isProviderReady(AiProvider.RUNWAY)),
        ArchitectureProviderStatus(AiProvider.FAL_AI, "fal.ai Flux & Video", isProviderReady(AiProvider.FAL_AI)),
        ArchitectureProviderStatus(AiProvider.PIAPI_MINIMAX, "MiniMax PiAPI I2V", isProviderReady(AiProvider.PIAPI_MINIMAX)),
        ArchitectureProviderStatus(AiProvider.ATLASCLOUD, "AtlasCloud Wan / Kling", isProviderReady(AiProvider.ATLASCLOUD))
    )

    val voiceAndKnowledgeNodes = listOf(
        ArchitectureProviderStatus(AiProvider.ELEVENLABS, "Voice & Read-Aloud TTS", isProviderReady(AiProvider.ELEVENLABS)),
        ArchitectureProviderStatus(AiProvider.MINIMAX_MUSIC, "Music AI Generation", isProviderReady(AiProvider.MINIMAX_MUSIC)),
        ArchitectureProviderStatus(AiProvider.SEARCH_API, "Tavily / Serper Grounding", isProviderReady(AiProvider.SEARCH_API)),
        ArchitectureProviderStatus(AiProvider.SUPABASE, "Cloud Storage & History", isProviderReady(AiProvider.SUPABASE)),
        ArchitectureProviderStatus(AiProvider.PEXELS, "Pexels Stock Media", isProviderReady(AiProvider.PEXELS)),
        ArchitectureProviderStatus(AiProvider.PIXABAY, "Pixabay Stock Media", isProviderReady(AiProvider.PIXABAY))
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("architecture_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to chat stream"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "System Architecture",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = EditorialSerifFamily),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Read-only live runtime overview · Zero keys exposed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Layer 1: Frontend & Smart Intent Router
                ArchitectureLayerCard(
                    stepBadge = "01",
                    title = "Frontend & Smart Intent Router",
                    subtitle = "Unified mobile chat stream, voice input & automatic intent dispatch",
                    icon = Icons.Rounded.AccountTree
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Chat · Fast & Pro",
                            "Image & 2-Photo Edit",
                            "Video & I2V",
                            "/recapvideo Burmese",
                            "Slash Commands (/voice, /score, /bolder)"
                        ).forEach { tag ->
                            ArchitecturePillTag(label = tag)
                        }
                    }
                }

                ArchitectureFlowConnector()

                // Layer 2: Models (LLM, Image, Video & Audio)
                ArchitectureLayerCard(
                    stepBadge = "02",
                    title = "Models (LLM, Image, Video & Audio)",
                    subtitle = "Live readiness status from the centralized pool (credentials remain hidden)",
                    icon = Icons.Rounded.AutoAwesome
                ) {
                    Text(
                        text = "LLM & Reasoning Engines",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        llmNodes.forEach { node ->
                            ArchitectureProviderRow(node = node)
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Text(
                        text = "Image & Video Generation Engines",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        imageVideoNodes.forEach { node ->
                            ArchitectureProviderRow(node = node)
                        }
                    }
                }

                ArchitectureFlowConnector()

                // Layer 3: Knowledge, Context & Media Pipeline
                ArchitectureLayerCard(
                    stepBadge = "03",
                    title = "Knowledge, Context & Media Pipeline",
                    subtitle = "Context builder, live search grounding, speech & Media3 rendering",
                    icon = Icons.Rounded.Layers
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        voiceAndKnowledgeNodes.forEach { node ->
                            ArchitectureProviderRow(node = node)
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Context Memory Builder",
                            "Media3 Transformer & ExoPlayer",
                            "Multi-Page PDF Engine",
                            "ZIP / Docs Inspector"
                        ).forEach { tag ->
                            ArchitecturePillTag(label = tag)
                        }
                    }
                }

                ArchitectureFlowConnector()

                // Layer 4: Data & Failover Layer
                ArchitectureLayerCard(
                    stepBadge = "04",
                    title = "Data & Automatic Failover Layer",
                    subtitle = "Real execution only — strict No-Fake protection & instant provider failover",
                    icon = Icons.Rounded.Shield
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "402 / Balance Auto-Failover",
                            "401 / 429 / 503 Key Rotation",
                            "Firestore Encrypted Sync",
                            "Inline 0%-100% Stream Progress"
                        ).forEach { tag ->
                            ArchitecturePillTag(label = tag)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ArchitectureLayerCard(
    stepBadge: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stepBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun ArchitectureProviderRow(node: ArchitectureProviderStatus) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BrandLogoImage(
                resId = node.provider.iconRes(),
                contentDescription = node.provider.displayName,
                size = 22.dp,
                isCircular = true
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.provider.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = node.roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val badgeColor = if (node.isReady) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (node.isReady) EmeraldSuccess.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = if (node.isReady) "Active" else "Not Configured",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ArchitecturePillTag(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ArchitectureFlowConnector() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}
