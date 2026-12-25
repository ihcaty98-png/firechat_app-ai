package com.example.data.model

import androidx.annotation.Keep
import com.example.BuildConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

enum class StudioMode(val label: String) {
    CHAT("Chat"),
    RECAP("One-Click Recap"),
    IMAGE_TO_VIDEO("Image-to-Video"),
    VIDEO_EDITOR("Video Editor");

    companion object {
        fun fromRaw(raw: String?): StudioMode =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class AspectRatioOption(val label: String, val widthRatio: Int, val heightRatio: Int) {
    PORTRAIT_9_16("9:16", 9, 16),
    LANDSCAPE_16_9("16:9", 16, 9),
    SQUARE_1_1("1:1", 1, 1),
    PORTRAIT_3_4("3:4", 3, 4),
    LANDSCAPE_4_3("4:3", 4, 3),
    PORTRAIT_4_5("4:5", 4, 5),
    LANDSCAPE_5_4("5:4", 5, 4),
    PORTRAIT_1_4("1:4", 1, 4),
    LANDSCAPE_4_1("4:1", 4, 1),
    PORTRAIT_1_8("1:8", 1, 8),
    LANDSCAPE_8_1("8:1", 8, 1);

    companion object {
        private val SUPPORTED_RATIOS = listOf(
            "16:9", "1:1", "4:3", "5:4", "1:4", "4:1", "1:8", "8:1", "9:16", "3:4", "4:5"
        )

        fun fromLabel(raw: String?): AspectRatioOption =
            entries.firstOrNull { it.label == raw } ?: PORTRAIT_9_16

        fun resolveFromPromptOrDefault(prompt: String, defaultRatio: AspectRatioOption): String {
            for (r in SUPPORTED_RATIOS) {
                val pattern = Regex("(?<!\\d)${Regex.escape(r)}(?!\\d)")
                if (pattern.containsMatchIn(prompt)) return r
            }
            return defaultRatio.label
        }
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class BurmeseVoiceProfile(
    val displayName: String,
    val styleTag: String,
    val pitch: Float,
    val baseRate: Float,
    val geminiVoiceName: String
) {
    NATURAL_FEMALE("Burmese Natural Female", "Warm & Clear", 1.04f, 0.96f, "Kore"),
    NATURAL_MALE("Burmese Natural Male", "Calm & Deep", 0.92f, 0.95f, "Charon"),
    STORYTELLING_MALE("Burmese Storytelling", "Cinema Recap", 0.95f, 0.92f, "Fenrir"),
    ENERGETIC_HOST("Burmese Energetic", "Viral Shorts", 1.08f, 1.06f, "Puck");

    companion object {
        fun fromDisplayName(raw: String?): BurmeseVoiceProfile =
            entries.firstOrNull { it.displayName == raw } ?: STORYTELLING_MALE
    }
}

enum class ProviderCapabilityCategory(val label: String, val summary: String) {
    CHAT_REASONING("AI Chat & Coding", "Gemini, Claude, ChatGPT, DeepSeek, APInex, FreeModel, OpenRouter"),
    IMAGE_EDIT("Image & Vision", "Imagen, Seedream 4.5 (Ark), Nano Banana, OpenAI Image, Claude Vision"),
    VIDEO_I2V("Video (I2V & T2V)", "FreeModel Video, Kling, Runway, fal.ai, Seedance, Veo, MiniMax PiAPI, AtlasCloud"),
    VOICE_SPEECH("Voice & Speech", "ElevenLabs TTS, Groq Whisper STT & MiniMax Music"),
    SEARCH_STORAGE_TOOLS("Web Search, Storage & Tools", "Search API (Tavily/Serper), Supabase Storage & PostgreSQL, MCP"),
    STOCK_MEDIA("Stock Media", "Pexels & Pixabay Stock Photos & Video"),
    MAKECODE_BUILDER("MakeCode Builder", "Firecrawl Web Scraping, E2B Sandbox & Vercel Cloud Preview")
}

enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val presetModels: List<String>,
    val baseUrl: String,
    val keyHint: String,
    val isChatCapable: Boolean = true,
    val category: ProviderCapabilityCategory = ProviderCapabilityCategory.CHAT_REASONING
) {
    GEMINI(
        displayName = "Gemini",
        defaultModel = "gemini-2.5-flash",
        presetModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-3-flash-preview",
            "gemini-2.5-pro",
            "gemini-3.8-flash"
        ),
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIza... or AQ....",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    OPENAI(
        displayName = "ChatGPT",
        defaultModel = "gpt-4o",
        presetModels = listOf("gpt-4o", "gpt-4o-mini", "o3-mini", "gpt-6.3-astra"),
        baseUrl = "https://api.openai.com/v1",
        keyHint = "sk-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    APINEX(
        displayName = "APInex",
        defaultModel = "claude-opus-5.5",
        presetModels = listOf("claude-opus-5.5", "claude-fable-5.2", "claude-sonnet-4-5"),
        baseUrl = "https://api.apinex.bond/v1",
        keyHint = "sk-apx...",
        isChatCapable = true,
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    FREEMODEL(
        displayName = "FreeModel",
        defaultModel = "claude-opus-5-5",
        presetModels = listOf("claude-opus-5-5"),
        baseUrl = "https://freemodel.in/v1",
        keyHint = "fm_...",
        isChatCapable = true,
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultModel = "anthropic/claude-sonnet-4.5",
        presetModels = listOf(
            "anthropic/claude-sonnet-4.5",
            "openai/gpt-4o",
            "google/gemini-2.5-pro",
            "deepseek/deepseek-r1",
            "google/gemini-nano-banana-3"
        ),
        baseUrl = "https://openrouter.ai/api/v1",
        keyHint = "sk-or-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    GEMINI_AGENT(
        displayName = "Gemini Agent",
        defaultModel = "antigravity-preview-09-2026",
        presetModels = listOf("antigravity-preview-09-2026"),
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIza... or AQ....",
        isChatCapable = false,
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    ANTHROPIC(
        displayName = "Claude",
        defaultModel = "claude-sonnet-4-5",
        presetModels = listOf("claude-sonnet-4-5", "claude-3-7-sonnet-latest"),
        baseUrl = "https://api.anthropic.com/v1",
        keyHint = "sk-ant-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    GROK(
        displayName = "Grok",
        defaultModel = "grok-3",
        presetModels = listOf("grok-3", "grok-3-mini"),
        baseUrl = "https://api.x.ai/v1",
        keyHint = "xai-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    GROQ(
        displayName = "Groq",
        defaultModel = "llama-3.3-70b-versatile",
        presetModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "deepseek-r1-distill-llama-70b"
        ),
        baseUrl = "https://api.groq.com/openai/v1",
        keyHint = "gsk_...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    KILO(
        displayName = "Kilo AI",
        defaultModel = "anthropic/claude-sonnet-4",
        presetModels = listOf(
            "anthropic/claude-sonnet-4",
            "openai/gpt-4o",
            "google/gemini-2.5-flash"
        ),
        baseUrl = "https://api.kilo.ai/api/gateway",
        keyHint = "kilo_...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    CLOUDFLARE(
        displayName = "Cloudflare AI",
        defaultModel = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
        presetModels = listOf(
            "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
            "@cf/qwen/qwq-32b",
            "@cf/google/gemma-3-12b-it"
        ),
        baseUrl = "https://api.cloudflare.com/client/v4",
        keyHint = "accountId|apiToken",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    Z_AI(
        displayName = "Z.ai",
        defaultModel = "glm-4.5",
        presetModels = listOf("glm-4.5", "glm-4.5-flash", "glm-4-plus"),
        baseUrl = "https://api.z.ai/api/paas/v4",
        keyHint = "zai_...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    KIMI(
        displayName = "Kimi",
        defaultModel = "moonshot-v1-8k",
        presetModels = listOf("moonshot-v1-8k", "moonshot-v1-32k", "kimi-k2-0711-preview"),
        baseUrl = "https://api.moonshot.ai/v1",
        keyHint = "sk-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        defaultModel = "deepseek-chat",
        presetModels = listOf("deepseek-chat", "deepseek-reasoner"),
        baseUrl = "https://api.deepseek.com/v1",
        keyHint = "sk-...",
        category = ProviderCapabilityCategory.CHAT_REASONING
    ),
    GEMINI_NANO_BANANA(
        displayName = "Gemini Nano Banana",
        defaultModel = "gemini-nano-banana-3",
        presetModels = listOf(
            "gemini-nano-banana-3",
            "gemini-nano-banana-2.1",
            "gemini-3.1-flash-lite-image",
            "gemini-3.1-flash-image",
            "gemini-3-pro-image",
            "gemini-2.5-flash-image"
        ),
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIza... or AQ....",
        isChatCapable = false,
        category = ProviderCapabilityCategory.IMAGE_EDIT
    ),
    NANO_BANANA(
        displayName = "Nano Banana",
        defaultModel = "gemini-nano-banana-3",
        presetModels = listOf(
            "gemini-nano-banana-3",
            "gemini-nano-banana-2.1",
            "gemini-3.1-flash-image",
            "gemini-3.1-flash-lite-image",
            "gemini-3-pro-image",
            "gemini-2.5-flash-image",
            "nano-banana-2",
            "nano-banana-pro"
        ),
        baseUrl = "https://api.nanobananaapi.ai/api/v1",
        keyHint = "AIza... / AQ... or nb_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.IMAGE_EDIT
    ),
    SEEDREAM_ARK(
        displayName = "Seedream / Seedance",
        defaultModel = "seedream-4-5-251128",
        presetModels = listOf(
            "seedream-4-5-251128",
            "doubao-seedream-4-5-251128",
            "doubao-seedance-1-0-pro-250528"
        ),
        baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
        keyHint = "Ark API Key",
        isChatCapable = false,
        category = ProviderCapabilityCategory.IMAGE_EDIT
    ),
    KLING(
        displayName = "Kling AI",
        defaultModel = "kling-v1-6",
        presetModels = listOf("kling-v1-6", "kling-v1-5", "kling-v2-master"),
        baseUrl = "https://api.klingai.com/v1",
        keyHint = "Kling Bearer Token or Access|Secret",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    RUNWAY(
        displayName = "Runway",
        defaultModel = "gen4_turbo",
        presetModels = listOf("gen4_turbo", "gen3a_turbo"),
        baseUrl = "https://api.dev.runwayml.com/v1",
        keyHint = "key_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    FAL_AI(
        displayName = "fal.ai",
        defaultModel = "fal-ai/kling-video/v1.6/standard/image-to-video",
        presetModels = listOf(
            "fal-ai/kling-video/v1.6/standard/image-to-video",
            "fal-ai/minimax/video-01/image-to-video",
            "fal-ai/flux/dev"
        ),
        baseUrl = "https://queue.fal.run",
        keyHint = "KeyId:Secret",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    PIAPI_MINIMAX(
        displayName = "MiniMax PiAPI",
        defaultModel = "Qubico/minimax-h3",
        presetModels = listOf("Qubico/minimax-h3", "img2video", "Qubico/minimax-h2", "video-01"),
        baseUrl = "https://api.piapi.ai/api/v1",
        keyHint = "PiAPI X-API-KEY",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    ATLASCLOUD(
        displayName = "AtlasCloud",
        defaultModel = "alibaba/wan-2.1/t2v-720p",
        presetModels = listOf(
            "alibaba/wan-2.1/t2v-720p",
            "alibaba/wan-2.1/i2v-720p",
            "kwaivgi/kling-v1.6-std/t2v"
        ),
        baseUrl = "https://api.atlascloud.ai/api/v1",
        keyHint = "atlas_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    FREEMODEL_VIDEO(
        displayName = "FreeModel Video",
        defaultModel = "veo-3.1",
        presetModels = listOf("veo-3.1"),
        baseUrl = "https://freemodel.in/v1",
        keyHint = "fm_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    KIE_AI(
        displayName = "Kie AI",
        defaultModel = "ltx/2-5-fast-text-to-video",
        presetModels = listOf(
            "ltx/2-5-fast-text-to-video",
            "veo-3-1",
            "kling-4-0/image"
        ),
        baseUrl = "https://api.kie.ai",
        keyHint = "Kie API Key",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    GEMINI_OMNI_FLASH(
        displayName = "Gemini Omni Flash",
        defaultModel = "gemini-omni-1.2-flash",
        presetModels = listOf("gemini-omni-1.2-flash"),
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIza... or AQ....",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VIDEO_I2V
    ),
    MINIMAX_MUSIC(
        displayName = "MiniMax Music",
        defaultModel = "music-1.5",
        presetModels = listOf("music-1.5", "music-01"),
        baseUrl = "https://api.minimax.io/v1",
        keyHint = "minimax_... or eyJ...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VOICE_SPEECH
    ),
    ELEVENLABS(
        displayName = "ElevenLabs",
        defaultModel = "eleven_multilingual_v2",
        presetModels = listOf("eleven_multilingual_v2", "eleven_turbo_v2_5", "eleven_flash_v2_5"),
        baseUrl = "https://api.elevenlabs.io/v1",
        keyHint = "sk_... (xi-api-key)",
        isChatCapable = false,
        category = ProviderCapabilityCategory.VOICE_SPEECH
    ),
    SEARCH_API(
        displayName = "Search API",
        defaultModel = "tavily-search",
        presetModels = listOf("tavily-search", "serper-google"),
        baseUrl = "https://api.tavily.com",
        keyHint = "tvly-... or Serper Key",
        isChatCapable = false,
        category = ProviderCapabilityCategory.SEARCH_STORAGE_TOOLS
    ),
    SUPABASE(
        displayName = "Supabase",
        defaultModel = "supabase-storage-postgres",
        presetModels = listOf("supabase-storage-postgres"),
        baseUrl = "https://your-project.supabase.co",
        keyHint = "https://ref.supabase.co|apiKey",
        isChatCapable = false,
        category = ProviderCapabilityCategory.SEARCH_STORAGE_TOOLS
    ),
    PEXELS(
        displayName = "Pexels",
        defaultModel = "pexels-v1",
        presetModels = listOf("pexels-v1"),
        baseUrl = "https://api.pexels.com/v1",
        keyHint = "Pexels API Key",
        isChatCapable = false,
        category = ProviderCapabilityCategory.STOCK_MEDIA
    ),
    PIXABAY(
        displayName = "Pixabay",
        defaultModel = "pixabay-v1",
        presetModels = listOf("pixabay-v1"),
        baseUrl = "https://pixabay.com/api",
        keyHint = "Pixabay API Key",
        isChatCapable = false,
        category = ProviderCapabilityCategory.STOCK_MEDIA
    ),
    FIRECRAWL(
        displayName = "Firecrawl",
        defaultModel = "firecrawl-v1",
        presetModels = listOf("firecrawl-v1"),
        baseUrl = "https://api.firecrawl.dev/v1",
        keyHint = "fc-...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.MAKECODE_BUILDER
    ),
    E2B(
        displayName = "E2B Sandbox",
        defaultModel = "e2b-code-interpreter",
        presetModels = listOf("e2b-code-interpreter"),
        baseUrl = "https://api.e2b.dev",
        keyHint = "e2b_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.MAKECODE_BUILDER
    ),
    VERCEL(
        displayName = "Vercel",
        defaultModel = "vercel-v13",
        presetModels = listOf("vercel-v13"),
        baseUrl = "https://api.vercel.com",
        keyHint = "Vercel API Token",
        isChatCapable = false,
        category = ProviderCapabilityCategory.MAKECODE_BUILDER
    ),
    GATEWAY(
        displayName = "Gateway",
        defaultModel = "gpt-4o-mini",
        presetModels = listOf("gpt-4o-mini", "gpt-4o", "gemini-2.5-flash"),
        baseUrl = BuildConfig.FIRECHAT_GATEWAY_URL.ifBlank { "https://api.openai.com/v1" },
        keyHint = "xpl_...",
        isChatCapable = false,
        category = ProviderCapabilityCategory.CHAT_REASONING
    );

    companion object {
        fun fromRaw(raw: String?): AiProvider {
            if (raw.equals("GATEWAY", ignoreCase = true)) return GEMINI
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GEMINI
        }
    }

    fun capabilityTags(): List<String> = when (this) {
        GEMINI -> listOf("Chat", "Image", "Video", "MakeCode")
        GEMINI_AGENT -> listOf("Agent", "Sandbox", "Files")
        OPENAI -> listOf("Chat", "Image", "MakeCode")
        OPENROUTER -> listOf("Chat", "Image", "MakeCode")
        ANTHROPIC, GROK, KILO -> listOf("Chat", "Vision", "MakeCode")
        FREEMODEL -> listOf("Chat", "Vision", "MakeCode")
        APINEX, DEEPSEEK, CLOUDFLARE, Z_AI, KIMI -> listOf("Chat")
        GROQ -> listOf("Chat", "Whisper STT", "MakeCode")
        GEMINI_NANO_BANANA -> listOf("Image", "8K", "Transparent PNG")
        NANO_BANANA -> listOf("Image")
        SEEDREAM_ARK -> listOf("Image", "Video")
        FAL_AI -> listOf("Image", "Video")
        PIAPI_MINIMAX -> listOf("Video", "Image")
        KLING, RUNWAY -> listOf("Video")
        ATLASCLOUD -> listOf("Video", "Image")
        FREEMODEL_VIDEO -> listOf("Video", "I2V", "T2V")
        KIE_AI -> listOf("Image", "Video", "T2V")
        GEMINI_OMNI_FLASH -> listOf("Video", "I2V", "Extend")
        ELEVENLABS -> listOf("Voice TTS")
        MINIMAX_MUSIC -> listOf("Music")
        SEARCH_API -> listOf("Web Search")
        SUPABASE -> listOf("DB", "Storage")
        PEXELS, PIXABAY -> listOf("Stock Media")
        FIRECRAWL -> listOf("Web Scrape", "MakeCode")
        E2B -> listOf("Sandbox", "MakeCode")
        VERCEL -> listOf("Deploy", "MakeCode")
        GATEWAY -> emptyList()
    }

    fun supportsImageTest(): Boolean = this in setOf(
        GEMINI, GEMINI_NANO_BANANA, KIE_AI, OPENAI, FAL_AI, SEEDREAM_ARK, NANO_BANANA, PIAPI_MINIMAX, OPENROUTER, ATLASCLOUD, GROK
    )

    fun supportsVideoTest(): Boolean = this in setOf(
        GEMINI, GEMINI_OMNI_FLASH, KIE_AI, FREEMODEL_VIDEO, FAL_AI, PIAPI_MINIMAX, KLING, RUNWAY, SEEDREAM_ARK, ATLASCLOUD
    )
}

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val description: String
) {
    GEMINI_3_8_FLASH("gemini-3.8-flash", "gemini-3.8-flash", "Default fast multimodal chat, recap & subtitles"),
    GEMINI_2_5_FLASH("gemini-2.5-flash", "gemini-2.5-flash", "Balanced multimodal vision & storytelling"),
    GEMINI_2_5_PRO("gemini-2.5-pro", "gemini-2.5-pro", "Deep reasoning & Burmese storytelling"),
    GEMINI_2_5_FLASH_LITE("gemini-2.5-flash-lite", "gemini-2.5-flash-lite", "Ultra-fast interactive responses"),
    GEMINI_2_5_FLASH_IMAGE("gemini-2.5-flash-image", "gemini-2.5-flash-image", "Image creation, editing & viral thumbnails");

    companion object {
        fun fromModelId(raw: String?): AiModelOption =
            entries.firstOrNull { it.modelId == raw } ?: GEMINI_3_8_FLASH
    }
}

enum class CoinActionCost(val label: String, val coins: Int) {
    CHAT_TURN("Chat", 1),
    IMAGE_EDIT("Photo Edit", 4),
    ONE_CLICK_RECAP("Recap", 8),
    BURMESE_DUB("Burmese Dub", 5),
    IMAGE_TO_VIDEO("I2V Clip", 10),
    EXPORT_4K("4K Export", 6)
}

@Serializable
data class ApiKeyEntry(
    val id: String,
    val label: String,
    val apiKey: String,
    val enabled: Boolean = true,
    val lastStatus: String? = null
)

@Serializable
enum class McpAuthType(val label: String) {
    NONE("None"),
    API_KEY("API Key"),
    BEARER("Bearer"),
    BASIC("Basic"),
    CUSTOM("Custom Header"),
    OAUTH("OAuth");

    companion object {
        fun fromRaw(raw: String?): McpAuthType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: BEARER
    }
}

@Serializable
enum class McpConnectionStatus(val label: String) {
    CONNECTED("Connected"),
    NEEDS_AUTH("Needs Auth"),
    CONNECTING("Connecting"),
    DISCONNECTED("Disconnected"),
    ERROR("Error")
}

@Serializable
data class McpServerConfig(
    val id: String,
    val name: String,
    val description: String = "",
    val iconName: String = "hub",
    val url: String = "",
    val authType: McpAuthType = McpAuthType.BEARER,
    val authHeader: String = "Authorization",
    val token: String = "",
    val enabled: Boolean = true,
    val transport: String = "STREAMABLE_HTTPS",
    val status: McpConnectionStatus = McpConnectionStatus.DISCONNECTED,
    val statusMessage: String = "",
    val discoveredTools: List<String> = emptyList(),
    val warningNote: String? = null
) {
    companion object {
        const val HIGGSFIELD_URL = "https://mcp.higgsfield.ai/mcp"
        const val RUNCRATE_URL = "https://runcrate.ai/mcp.md"

        fun higgsfieldPreset(token: String = ""): McpServerConfig = McpServerConfig(
            id = "mcp_higgsfield",
            name = "Higgsfield MCP",
            description = "Media & creative MCP server",
            iconName = "movie",
            url = HIGGSFIELD_URL,
            authType = if (token.isBlank()) McpAuthType.NONE else McpAuthType.BEARER,
            authHeader = "Authorization",
            token = token.trim(),
            enabled = true,
            transport = "STREAMABLE_HTTPS"
        )

        fun runcratePreset(token: String = ""): McpServerConfig = McpServerConfig(
            id = "mcp_runcrate",
            name = "Runcrate AI MCP",
            description = "Cloud workspace & shell MCP",
            iconName = "terminal",
            url = RUNCRATE_URL,
            authType = if (token.isBlank()) McpAuthType.NONE else McpAuthType.BEARER,
            authHeader = "Authorization",
            token = token.trim(),
            enabled = true,
            transport = "STREAMABLE_HTTPS"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val greetingName: String = "Ko",
    val preferredMode: String = StudioMode.CHAT.name,
    val preferredModel: String = ByokSettings.DEFAULT_GEMINI_MODEL,
    val preferredVoice: String = BurmeseVoiceProfile.STORYTELLING_MALE.displayName,
    val preferredAspectRatio: String = AspectRatioOption.PORTRAIT_9_16.label,
    val darkThemeMode: String = ThemePreference.SYSTEM.name,
    val personalPreferences: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Studio Session",
    val mode: String = StudioMode.CHAT.name,
    val lastMessagePreview: String = "",
    val sourceUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val role: String = "USER",
    val text: String = "",
    val attachmentType: String = "NONE",
    val attachmentLabel: String? = null,
    val localMediaPath: String? = null,
    val modelUsed: String? = null,
    val artifactJson: String? = null,
    val stepsJson: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecapProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Recap",
    val sourceUrl: String? = null,
    val localVideoPath: String? = null,
    val exportedVideoPath: String? = null,
    val localThumbnailPath: String? = null,
    val originalTranscript: String? = null,
    val burmeseScript: String? = null,
    val hookHeadline: String? = null,
    val voiceProfile: String = BurmeseVoiceProfile.STORYTELLING_MALE.displayName,
    val aspectRatio: String = AspectRatioOption.PORTRAIT_9_16.label,
    val resolution: String = "1080p",
    val blurEnabled: Boolean = true,
    val blurX: Double = 0.08,
    val blurY: Double = 0.76,
    val blurWidth: Double = 0.84,
    val blurHeight: Double = 0.14,
    val blurIntensity: Double = 0.78,
    val antiCopyrightEnabled: Boolean = true,
    val watermarkText: String = "Firechatai",
    val voiceVolume: Double = 1.0,
    val bgmVolume: Double = 0.2,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val subtitleJson: String? = null,
    val providerVideoId: String? = null,
    val status: String = "DRAFT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Serializable
data class SubtitleCue(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val englishText: String,
    val burmeseText: String
)

@Serializable
data class BlurBoxState(
    val enabled: Boolean = true,
    val x: Float = 0.08f,
    val y: Float = 0.76f,
    val width: Float = 0.84f,
    val height: Float = 0.14f,
    val intensity: Float = 0.78f
)

enum class ChatTierMode(
    val label: String,
    val badge: String,
    val maxTokens: Int
) {
    LOW_CHAT("Low", "Fast", 1280),
    BALANCED_CHAT("Chat", "Balanced", 2560),
    PRO_CHAT("Pro", "100% Pro", 4096),
    MAKE_CODE("MakeCode", "Builder", 8192);

    companion object {
        fun fromRaw(raw: String?): ChatTierMode = when {
            raw.equals("LOW_CHAT", ignoreCase = true) -> LOW_CHAT
            raw.equals("BALANCED_CHAT", ignoreCase = true) -> BALANCED_CHAT
            raw.equals("MAKE_CODE", ignoreCase = true) -> MAKE_CODE
            raw.equals("PRO_CHAT", ignoreCase = true) -> PRO_CHAT
            else -> PRO_CHAT
        }
    }
}

enum class StudioSpecialtyMode(
    val label: String,
    val badge: String,
    val slashHint: String
) {
    NONE("Standard", "Chat", ""),
    ADVISOR_1PRO("1Pro Advisor", "Content + Video", "/advisor"),
    PROMPT_IDEA("Prompt Idea", "Structured", "/promptidea"),
    MUSIC_STUDIO("Music Studio", "Lyrics + Audio", "/musicstudio")
}

@Serializable
data class SharedAdminConfig(
    val allowZeroKeyUserAccess: Boolean = true,
    val allowProChat: Boolean = true,
    val allowMakeCode: Boolean = true,
    val allowImageGeneration: Boolean = true,
    val allowBurmeseRecap: Boolean = true,
    val allowVideoWorkflows: Boolean = true,
    val makeCodeInstructions: String = "",
    val sharedRuncrateEnabled: Boolean = true,
    val sharedRuncrateUrl: String = McpServerConfig.RUNCRATE_URL,
    val sharedRuncrateToken: String = "",
    val providerEndpoints: Map<String, String> = emptyMap(),
    val enabledProviders: Map<String, Boolean> = emptyMap(),
    val sharedKeyPools: Map<String, List<ApiKeyEntry>> = emptyMap(),
    val defaultModelOverrides: Map<String, String> = emptyMap(),
    val customModelsByProvider: Map<String, List<String>> = emptyMap(),
    val preferredImageProvider: String = "",
    val preferredImageKeyId: String = "",
    val preferredImageModel: String = "",
    val preferredVideoProvider: String = "",
    val preferredVideoKeyId: String = "",
    val preferredVideoModel: String = "",
    val sharedMcpServers: List<McpServerConfig> = emptyList(),
    val geminiAgentId: String = "antigravity-preview-09-2026",
    val geminiAgentBaseAgent: String = "antigravity-preview-09-2026",
    val geminiAgentSystemInstruction: String = "",
    val geminiAgentWorkspaceMarkdown: String = "",
    val geminiAgentRepoUrl: String = "",
    val googleWorkspaceOAuthClientId: String = "",
    val googleWorkspaceRedirectUri: String = "",
    val autoModelRoutingEnabled: Boolean = true,
    val loginBackgroundVideoUrl: String = "",
    val telegramBotToken: String = "",
    val telegramBotEnabled: Boolean = false,
    val telegramBotUsername: String = "",
    val telegramAllowVisionEdit: Boolean = true,
    val telegramAllowCreativeTools: Boolean = true,
    val telegramAllowExtraction: Boolean = true,
    val telegramAllowVoiceAudio: Boolean = true,
    val telegramAllowMusic: Boolean = true,
    val vipPlans: List<VipPlanConfig> = VipMembershipPolicy.defaultPlans(),
    val myanmarPaymentConfig: MyanmarPaymentConfig = MyanmarPaymentConfig(),
    val updatedByEmail: String = "",
    val updatedAtMs: Long = 0L
) {
    companion object {
        const val ADMIN_EMAIL = "ommarwin20241998@gmail.com"
        const val SECONDARY_ADMIN_EMAIL = "firechatmyanmar@gmail.com"
        val ADMIN_EMAILS = setOf(ADMIN_EMAIL, SECONDARY_ADMIN_EMAIL)
        const val CONFIG_COLLECTION = "shared_config"
        const val CONFIG_DOC_ID = "studio_admin"
        const val ADMIN_SECRETS_DOC_ID = "admin_secrets"
        const val ZERO_KEY_META_FLAG = "__zero_key_access"
        const val GOV_PRO_CHAT_FLAG = "__gov_pro_chat"
        const val GOV_MAKECODE_FLAG = "__gov_makecode"
        const val GOV_IMAGE_GEN_FLAG = "__gov_image_gen"
        const val GOV_BURMESE_RECAP_FLAG = "__gov_burmese_recap"
        const val GOV_VIDEO_WORKFLOWS_FLAG = "__gov_video_workflows"
        const val MAKECODE_INSTRUCTIONS_META = "__makecode_instructions"
        const val RUNCRATE_ENABLED_FLAG = "__runcrate_enabled"
        const val RUNCRATE_URL_META = "__runcrate_url"
        const val RUNCRATE_TOKEN_META = "__runcrate_token"
        const val ENDPOINT_PREFIX = "__endpoint_"
        const val CUSTOM_MODELS_PREFIX = "__custom_models_"
        const val PREFERRED_IMAGE_PROVIDER_META = "__preferred_image_provider"
        const val PREFERRED_IMAGE_KEY_ID_META = "__preferred_image_key_id"
        const val PREFERRED_IMAGE_MODEL_META = "__preferred_image_model"
        const val PREFERRED_VIDEO_PROVIDER_META = "__preferred_video_provider"
        const val PREFERRED_VIDEO_KEY_ID_META = "__preferred_video_key_id"
        const val PREFERRED_VIDEO_MODEL_META = "__preferred_video_model"
        const val SHARED_MCP_SERVERS_META = "__shared_mcp_servers"
        const val GEMINI_AGENT_ID_META = "__gemini_agent_id"
        const val GEMINI_AGENT_BASE_META = "__gemini_agent_base"
        const val GEMINI_AGENT_SYSTEM_META = "__gemini_agent_system"
        const val GEMINI_AGENT_AGENTS_MD_META = "__gemini_agent_agents_md"
        const val GEMINI_AGENT_REPO_META = "__gemini_agent_repo"
        const val GOOGLE_WORKSPACE_OAUTH_CLIENT_ID_META = "__google_workspace_oauth_client_id"
        const val GOOGLE_WORKSPACE_REDIRECT_URI_META = "__google_workspace_redirect_uri"
        const val AUTO_MODEL_ROUTING_FLAG = "__auto_model_routing"
        const val LOGIN_BG_VIDEO_URL_META = "__login_bg_video_url"
        const val TELEGRAM_BOT_TOKEN_META = "__telegram_bot_token"
        const val TELEGRAM_BOT_USERNAME_META = "__telegram_bot_username"
        const val TELEGRAM_BOT_ENABLED_FLAG = "__telegram_bot_enabled"
        const val TELEGRAM_VISION_FLAG = "__telegram_vision"
        const val TELEGRAM_CREATIVE_FLAG = "__telegram_creative"
        const val TELEGRAM_EXTRACT_FLAG = "__telegram_extract"
        const val TELEGRAM_VOICE_FLAG = "__telegram_voice"
        const val TELEGRAM_MUSIC_FLAG = "__telegram_music"
        const val VIP_PLANS_CONFIG_META = "__vip_plans_config"
        const val MYANMAR_PAYMENT_CONFIG_META = "__myanmar_payment_config"

        fun isAdminEmail(email: String?): Boolean {
            val clean = email?.trim()?.lowercase().orEmpty()
            return clean.isNotEmpty() && clean in ADMIN_EMAILS
        }
    }
}

data class AdminUserSummary(
    val uid: String,
    val email: String = "",
    val greetingName: String,
    val preferredMode: String,
    val preferredModel: String,
    val personalPreferences: String,
    val updatedAtMs: Long,
    val vipTier: VipTier = VipTier.FREE,
    val vipExpiresAtMs: Long = 0L,
    val vipActivationSource: String = ""
)

data class ByokSettings(
    val geminiApiKey: String = "",
    val selectedGeminiModel: String = DEFAULT_GEMINI_MODEL,
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val chatTierMode: ChatTierMode = ChatTierMode.PRO_CHAT,
    val providerKeyPools: Map<AiProvider, List<ApiKeyEntry>> = emptyMap(),
    val providerSelectedModels: Map<AiProvider, String> = AiProvider.entries.associateWith { it.defaultModel },
    val mcpServers: List<McpServerConfig> = emptyList(),
    val coinBalance: Int = DEFAULT_STARTING_COINS,
    val sharedAdminConfig: SharedAdminConfig = SharedAdminConfig()
) {
    fun isProviderEnabled(provider: AiProvider): Boolean {
        if (provider == AiProvider.GATEWAY) return false
        return sharedAdminConfig.enabledProviders[provider.name] ?: true
    }

    fun endpointFor(provider: AiProvider): String =
        sharedAdminConfig.providerEndpoints[provider.name]
            ?.trim()
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.trimEnd('/')
            ?: provider.baseUrl.trimEnd('/')

    fun effectiveMcpServers(): List<McpServerConfig> {
        val adminSharedMcp = if (sharedAdminConfig.allowZeroKeyUserAccess) {
            sharedAdminConfig.sharedMcpServers.filter { it.url.isNotBlank() }
        } else {
            emptyList()
        }
        val combined = buildList {
            addAll(adminSharedMcp)
            mcpServers.forEach { local ->
                if (none { it.id == local.id || (local.url.isNotBlank() && it.url.equals(local.url, ignoreCase = true)) }) {
                    add(local)
                }
            }
        }.toMutableList()
        if (sharedAdminConfig.allowZeroKeyUserAccess &&
            sharedAdminConfig.sharedRuncrateEnabled &&
            sharedAdminConfig.sharedRuncrateUrl.isNotBlank() &&
            combined.none { it.url.equals(sharedAdminConfig.sharedRuncrateUrl.trim(), ignoreCase = true) }
        ) {
            combined.add(
                McpServerConfig(
                    id = "shared_runcrate",
                    name = "Runcrate AI MCP",
                    description = "Workspace command & file bridge",
                    iconName = "terminal",
                    url = sharedAdminConfig.sharedRuncrateUrl.trim(),
                    authType = if (sharedAdminConfig.sharedRuncrateToken.isBlank()) McpAuthType.NONE else McpAuthType.BEARER,
                    authHeader = "Authorization",
                    token = sharedAdminConfig.sharedRuncrateToken.trim(),
                    enabled = true,
                    transport = "STREAMABLE_HTTPS"
                )
            )
        }
        return combined
    }

    fun keysFor(provider: AiProvider): List<ApiKeyEntry> {
        val pool = providerKeyPools[provider].orEmpty()
        if (pool.isNotEmpty()) return pool
        if (provider == AiProvider.GEMINI && geminiApiKey.trim().isNotEmpty()) {
            return listOf(
                ApiKeyEntry(
                    id = "gemini_primary",
                    label = "Primary Key",
                    apiKey = geminiApiKey.trim(),
                    enabled = true
                )
            )
        }
        return emptyList()
    }

    private fun sharedKeysFor(provider: AiProvider): List<String> {
        if (!sharedAdminConfig.allowZeroKeyUserAccess) return emptyList()
        return sharedAdminConfig.sharedKeyPools[provider.name]
            .orEmpty()
            .filter { it.enabled && it.apiKey.trim().isNotEmpty() }
            .map { it.apiKey.trim() }
    }

    private fun zeroKeyBuiltinGeminiOrNull(): String? =
        if (sharedAdminConfig.allowZeroKeyUserAccess) builtinGeminiKeyOrNull() else null

    fun activeKeysFor(provider: AiProvider): List<String> {
        if (!isProviderEnabled(provider)) return emptyList()
        val poolKeys = keysFor(provider)
            .filter { it.enabled && it.apiKey.trim().isNotEmpty() }
            .map { it.apiKey.trim() }
        val adminShared = sharedKeysFor(provider)
        val builtIn = when (provider) {
            AiProvider.GEMINI -> zeroKeyBuiltinGeminiOrNull()
            else -> null
        }
        return (poolKeys + adminShared + listOfNotNull(builtIn)).distinct()
    }

    /**
     * Orders active keys for a video provider so an admin-selected / successfully tested primary
     * video key ID runs first, followed by all remaining enabled keys in the pool.
     */
    fun prioritizedVideoKeysFor(provider: AiProvider): List<String> {
        val baseKeys = activeKeysFor(provider)
        if (baseKeys.isEmpty()) return emptyList()
        val prefKeyId = sharedAdminConfig.preferredVideoKeyId.trim()
        if (prefKeyId.isEmpty() || !sharedAdminConfig.preferredVideoProvider.equals(provider.name, ignoreCase = true)) {
            return baseKeys
        }
        val preferredEntryKey = (keysFor(provider) + sharedAdminConfig.sharedKeyPools[provider.name].orEmpty())
            .firstOrNull { it.enabled && it.id == prefKeyId && it.apiKey.trim().isNotEmpty() }
            ?.apiKey
            ?.trim()
            ?: return baseKeys
        return (listOf(preferredEntryKey) + baseKeys).distinct()
    }

    /**
     * Orders active keys for an image provider so an admin-selected / successfully tested primary
     * image key ID runs first, followed by all remaining enabled keys in the pool.
     */
    fun prioritizedImageKeysFor(provider: AiProvider): List<String> {
        val baseKeys = activeKeysFor(provider)
        if (baseKeys.isEmpty()) return emptyList()
        val prefKeyId = sharedAdminConfig.preferredImageKeyId.trim()
        if (prefKeyId.isEmpty() || !sharedAdminConfig.preferredImageProvider.equals(provider.name, ignoreCase = true)) {
            return baseKeys
        }
        val preferredEntryKey = (keysFor(provider) + sharedAdminConfig.sharedKeyPools[provider.name].orEmpty())
            .firstOrNull { it.enabled && it.id == prefKeyId && it.apiKey.trim().isNotEmpty() }
            ?.apiKey
            ?.trim()
            ?: return baseKeys
        return (listOf(preferredEntryKey) + baseKeys).distinct()
    }

    private fun isGoogleEndpoint(provider: AiProvider): Boolean {
        val ep = endpointFor(provider).trim()
        return ep.isBlank() || ep.contains("googleapis.com", ignoreCase = true)
    }

    /**
     * Collects EVERY active Gemini-compatible key (AIza... or AQ....) across the Gemini pool,
     * admin shared pools, the legacy primary field, any other provider pools where a key is Gemini-compatible,
     * and the built-in config key. Incompatible foreign keys (e.g. sk-...) are excluded when targeting googleapis.com.
     */
    fun allGeminiKeys(): List<String> {
        if (!isProviderEnabled(AiProvider.GEMINI)) {
            return emptyList()
        }
        val requireGoogleKey = isGoogleEndpoint(AiProvider.GEMINI)
        val direct = activeKeysFor(AiProvider.GEMINI)
            .filter { !requireGoogleKey || isGeminiCompatibleKey(it) }
        val sharedEntries = if (sharedAdminConfig.allowZeroKeyUserAccess) {
            sharedAdminConfig.sharedKeyPools.values.flatten()
        } else {
            emptyList()
        }
        val crossPool = (providerKeyPools.values.flatten() + sharedEntries)
            .filter { it.enabled }
            .map { it.apiKey.trim() }
            .filter { isGeminiCompatibleKey(it) }
        return (direct + crossPool + listOfNotNull(zeroKeyBuiltinGeminiOrNull())).distinct()
    }

    /**
     * Collects Gemini-compatible keys specifically for Image workflows independently of Chat toggles:
     * works whenever Gemini Nano Banana, Gemini, or Nano Banana is enabled in Admin Control.
     */
    fun allGeminiImageKeys(): List<String> {
        val geminiNanoEnabled = isProviderEnabled(AiProvider.GEMINI_NANO_BANANA)
        val nanoEnabled = isProviderEnabled(AiProvider.NANO_BANANA)
        val geminiEnabled = isProviderEnabled(AiProvider.GEMINI)
        if (!geminiNanoEnabled && !nanoEnabled && !geminiEnabled) return emptyList()
        val requireGoogleNano = isGoogleEndpoint(AiProvider.GEMINI_NANO_BANANA)
        val dedicatedGeminiNano = if (geminiNanoEnabled) {
            activeKeysFor(AiProvider.GEMINI_NANO_BANANA)
                .filter { !requireGoogleNano || isGeminiCompatibleKey(it) }
        } else emptyList()
        val nanoGemini = if (nanoEnabled) {
            activeKeysFor(AiProvider.NANO_BANANA)
                .filter { isGeminiCompatibleKey(it) }
        } else emptyList()
        val requireGoogleGemini = isGoogleEndpoint(AiProvider.GEMINI)
        val geminiDirect = if (geminiEnabled) {
            activeKeysFor(AiProvider.GEMINI)
                .filter { !requireGoogleGemini || isGeminiCompatibleKey(it) }
        } else emptyList()
        val crossPool = if (geminiEnabled || geminiNanoEnabled) {
            val sharedEntries = if (sharedAdminConfig.allowZeroKeyUserAccess) {
                sharedAdminConfig.sharedKeyPools.values.flatten()
            } else emptyList()
            (providerKeyPools.values.flatten() + sharedEntries)
                .filter { it.enabled }
                .map { it.apiKey.trim() }
                .filter { isGeminiCompatibleKey(it) }
        } else emptyList()
        return (dedicatedGeminiNano + nanoGemini + geminiDirect + crossPool +
            listOfNotNull(if (geminiEnabled || geminiNanoEnabled) zeroKeyBuiltinGeminiOrNull() else null)).distinct()
    }

    fun allGeminiAgentKeys(): List<String> {
        if (!isProviderEnabled(AiProvider.GEMINI_AGENT)) return emptyList()
        val requireGoogle = isGoogleEndpoint(AiProvider.GEMINI_AGENT)
        val dedicated = activeKeysFor(AiProvider.GEMINI_AGENT)
            .filter { !requireGoogle || isGeminiCompatibleKey(it) }
        val geminiFallback = if (isProviderEnabled(AiProvider.GEMINI)) allGeminiKeys() else emptyList()
        return (dedicated + geminiFallback).distinct()
    }

    fun allGeminiOmniFlashKeys(): List<String> {
        if (!isProviderEnabled(AiProvider.GEMINI_OMNI_FLASH)) return emptyList()
        val requireGoogle = isGoogleEndpoint(AiProvider.GEMINI_OMNI_FLASH)
        val dedicated = activeKeysFor(AiProvider.GEMINI_OMNI_FLASH)
            .filter { !requireGoogle || isGeminiCompatibleKey(it) }
        val geminiFallback = if (isProviderEnabled(AiProvider.GEMINI)) allGeminiKeys() else emptyList()
        return (dedicated + geminiFallback).distinct()
    }

    fun activeModelFor(provider: AiProvider): String {
        val target = if (provider == AiProvider.GATEWAY) AiProvider.GEMINI else provider
        val adminOverride = sharedAdminConfig.defaultModelOverrides[target.name]?.trim()?.takeIf { it.isNotEmpty() }
        val raw = providerSelectedModels[target]
            ?: adminOverride
            ?: if (target == AiProvider.GEMINI) selectedGeminiModel else target.defaultModel
        val base = if (target == AiProvider.GEMINI) sanitizeModelId(raw) else raw.trim().ifBlank { target.defaultModel }
        if (chatTierMode == ChatTierMode.LOW_CHAT && target == AiProvider.GEMINI && "pro" in base.lowercase()) {
            return "gemini-2.5-flash-lite"
        }
        if (target == AiProvider.APINEX) {
            return if (chatTierMode == ChatTierMode.LOW_CHAT && base.equals("claude-opus-5.5", ignoreCase = true)) {
                "claude-fable-5.2"
            } else {
                base
            }
        }
        return base
    }

    fun availableModelsFor(provider: AiProvider, fetchedLive: List<String> = emptyList()): List<String> {
        val custom = sharedAdminConfig.customModelsByProvider[provider.name].orEmpty()
        val selected = activeModelFor(provider)
        return (provider.presetModels + custom + fetchedLive + listOf(selected))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val currentProviderModel: String
        get() = activeModelFor(activeProvider)

    val hasValidKeyFormat: Boolean
        get() = AiProvider.entries.any { it != AiProvider.GATEWAY && activeKeysFor(it).isNotEmpty() }

    val hasGeminiKey: Boolean
        get() = allGeminiKeys().isNotEmpty()

    val hasAnyChatProviderKey: Boolean
        get() = fallbackProviderCandidates().isNotEmpty() ||
            allGeminiAgentKeys().isNotEmpty() ||
            (isExperientialAstraModel(currentProviderModel) && builtinExplabsKeyOrNull() != null)

    val hasAnyImageProviderKey: Boolean
        get() = allGeminiImageKeys().isNotEmpty() ||
            activeKeysFor(AiProvider.KIE_AI).isNotEmpty() ||
            activeKeysFor(AiProvider.FAL_AI).isNotEmpty() ||
            activeKeysFor(AiProvider.OPENAI).isNotEmpty() ||
            activeKeysFor(AiProvider.SEEDREAM_ARK).isNotEmpty() ||
            activeKeysFor(AiProvider.NANO_BANANA).isNotEmpty() ||
            activeKeysFor(AiProvider.PIAPI_MINIMAX).isNotEmpty() ||
            activeKeysFor(AiProvider.OPENROUTER).isNotEmpty() ||
            activeKeysFor(AiProvider.KILO).isNotEmpty() ||
            activeKeysFor(AiProvider.GROK).isNotEmpty() ||
            activeKeysFor(AiProvider.ATLASCLOUD).isNotEmpty()

    val hasAnyVideoProviderKey: Boolean
        get() = activeKeysFor(AiProvider.KIE_AI).isNotEmpty() ||
            allGeminiOmniFlashKeys().isNotEmpty() ||
            activeKeysFor(AiProvider.FREEMODEL_VIDEO).isNotEmpty() ||
            activeKeysFor(AiProvider.PIAPI_MINIMAX).isNotEmpty() ||
            activeKeysFor(AiProvider.KLING).isNotEmpty() ||
            activeKeysFor(AiProvider.RUNWAY).isNotEmpty() ||
            activeKeysFor(AiProvider.FAL_AI).isNotEmpty() ||
            activeKeysFor(AiProvider.SEEDREAM_ARK).isNotEmpty() ||
            activeKeysFor(AiProvider.ATLASCLOUD).isNotEmpty() ||
            allGeminiKeys().isNotEmpty()

    val hasAnyVoiceTtsKey: Boolean
        get() = activeKeysFor(AiProvider.ELEVENLABS).isNotEmpty() ||
            allGeminiKeys().isNotEmpty() ||
            activeKeysFor(AiProvider.OPENAI).isNotEmpty()

    val hasAnySearchApiKey: Boolean
        get() = activeKeysFor(AiProvider.SEARCH_API).isNotEmpty()

    val hasAnyStockMediaKey: Boolean
        get() = activeKeysFor(AiProvider.PEXELS).isNotEmpty() ||
            activeKeysFor(AiProvider.PIXABAY).isNotEmpty()

    val hasAnyMakeCodeProviderKey: Boolean
        get() = hasAnyChatProviderKey

    val hasFirecrawlKey: Boolean
        get() = activeKeysFor(AiProvider.FIRECRAWL).isNotEmpty()

    val hasE2bKey: Boolean
        get() = activeKeysFor(AiProvider.E2B).isNotEmpty()

    val hasVercelToken: Boolean
        get() = activeKeysFor(AiProvider.VERCEL).isNotEmpty()

    fun allActivePoolKeysDistinct(): List<String> {
        val localKeys = AiProvider.entries
            .filter { isProviderEnabled(it) }
            .flatMap { prov -> keysFor(prov) }
            .filter { it.enabled && it.apiKey.trim().isNotEmpty() }
            .map { it.apiKey.trim() }
        val sharedKeys = AiProvider.entries
            .filter { isProviderEnabled(it) }
            .flatMap { prov -> sharedKeysFor(prov) }
        val builtInGemini = if (isProviderEnabled(AiProvider.GEMINI)) zeroKeyBuiltinGeminiOrNull() else null
        return (localKeys + sharedKeys + listOfNotNull(builtInGemini)).distinct()
    }

    val totalActiveKeyCount: Int
        get() = allActivePoolKeysDistinct().size

    fun combinedKeyEntriesCount(): Int = allActivePoolKeysDistinct().size

    fun fallbackProviderCandidates(): List<Pair<AiProvider, List<String>>> {
        val rawPrimary = if (activeProvider == AiProvider.GATEWAY) AiProvider.GEMINI else activeProvider
        val primary = if (isProviderEnabled(rawPrimary) && rawPrimary.isChatCapable) rawPrimary else AiProvider.GEMINI
        val preferredFailoverOrder = listOf(
            AiProvider.GEMINI,
            AiProvider.FREEMODEL,
            AiProvider.OPENROUTER,
            AiProvider.GROQ,
            AiProvider.DEEPSEEK,
            AiProvider.OPENAI,
            AiProvider.ANTHROPIC,
            AiProvider.GROK,
            AiProvider.APINEX,
            AiProvider.KILO,
            AiProvider.CLOUDFLARE,
            AiProvider.Z_AI,
            AiProvider.KIMI
        )
        val ordered = buildList {
            if (isProviderEnabled(primary)) add(primary)
            preferredFailoverOrder
                .filter { it.isChatCapable && isProviderEnabled(it) && it !in this }
                .forEach { add(it) }
            AiProvider.entries
                .filter { it.isChatCapable && isProviderEnabled(it) && it !in this }
                .forEach { add(it) }
        }
        return buildList {
            if (isExperientialAstraModel(currentProviderModel)) {
                val explabsKey = builtinExplabsKeyOrNull()
                if (explabsKey != null && ordered.firstOrNull() == primary) {
                    val primaryKeys = if (primary == AiProvider.GEMINI) allGeminiKeys() else activeKeysFor(primary)
                    add(primary to (listOf(explabsKey) + primaryKeys).distinct())
                }
            }
            ordered.forEach { prov ->
                if (none { it.first == prov }) {
                    val keys = if (prov == AiProvider.GEMINI) allGeminiKeys() else activeKeysFor(prov)
                    if (keys.isNotEmpty()) add(prov to keys)
                }
            }
        }
    }

    fun allCombinedPoolKeys(): List<Pair<AiProvider, String>> =
        fallbackProviderCandidates().flatMap { (prov, keys) -> keys.map { prov to it } }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_STARTING_COINS = 250
        val PRESET_MODELS = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-3-flash-preview",
            "gemini-2.5-pro",
            "gemini-3.8-flash"
        )

        fun isDeprecatedModel(modelId: String): Boolean {
            val lower = modelId.trim().removePrefix("models/").lowercase()
            return lower.startsWith("gemini-3.7") ||
                lower.startsWith("gemini-2.0") ||
                lower.startsWith("gemini-1.5") ||
                lower.startsWith("gemini-1.0") ||
                lower == "gemini-pro"
        }

        fun sanitizeModelId(modelId: String?): String {
            val clean = modelId?.trim()?.removePrefix("models/")?.takeIf { it.isNotEmpty() }
                ?: return DEFAULT_GEMINI_MODEL
            return if (isDeprecatedModel(clean)) DEFAULT_GEMINI_MODEL else clean
        }

        fun builtinGeminiKeyOrNull(): String? {
            val k = BuildConfig.GEMINI_API_KEY.trim()
            return if (k.isNotEmpty() && k != "GEMINI_API_KEY_DEFAULT_VALUE") k else null
        }

        fun isGatewayUrlValidForKey(rawKey: String): Boolean {
            val cleanKey = rawKey.trim()
            if (cleanKey.isEmpty() || cleanKey == "FIRECHAT_GATEWAY_KEY_DEFAULT_VALUE") return false
            val url = AiProvider.GATEWAY.baseUrl.trim()
            if (!url.startsWith("http", ignoreCase = true)) return false
            if (url.contains("api.openai.com", ignoreCase = true) &&
                (cleanKey.startsWith("xpl_") || cleanKey.startsWith("AIza") || cleanKey.startsWith("AQ."))
            ) {
                return false
            }
            return true
        }

        const val EXPERIENTIAL_LABS_V1_BASE = "https://api.experientiallabs.ai/v1"
        const val EXPERIENTIAL_ASTRA_MODEL = "gpt-6.3-astra"

        fun isExperientialAstraModel(modelId: String?): Boolean {
            val clean = modelId?.trim()?.lowercase().orEmpty()
            return clean == EXPERIENTIAL_ASTRA_MODEL || clean == "openai/$EXPERIENTIAL_ASTRA_MODEL"
        }

        fun isRestrictedOpenRouterImageDefault(modelId: String?): Boolean {
            val clean = modelId?.trim()?.lowercase().orEmpty()
            return clean in setOf(
                "google/gemini-2.5-flash-image",
                "google/gemini-3.1-flash-image-preview",
                "black-forest-labs/flux.2-pro",
                "black-forest-labs/flux.2-flex",
                "openai/gpt-image-1"
            )
        }

        fun builtinExplabsKeyOrNull(): String? {
            val fromBuildConfig = runCatching { BuildConfig.EXPLABS_API_KEY.trim() }.getOrDefault("")
            if (fromBuildConfig.isNotEmpty() && fromBuildConfig != "EXPLABS_API_KEY_DEFAULT_VALUE") {
                return fromBuildConfig
            }
            val fromEnv = runCatching { System.getenv("EXPLABS_API_KEY")?.trim().orEmpty() }.getOrDefault("")
            return fromEnv.takeIf { it.isNotEmpty() && it != "EXPLABS_API_KEY_DEFAULT_VALUE" }
        }

        fun builtinGatewayKeyOrNull(): String? {
            val k = BuildConfig.FIRECHAT_GATEWAY_KEY.trim()
            return if (isGatewayUrlValidForKey(k)) k else null
        }

        fun detectProviderForKey(rawKey: String): AiProvider? {
            val k = rawKey.trim()
            return when {
                k.startsWith("AIza") || k.startsWith("AQ.") -> AiProvider.GEMINI
                k.startsWith("fm_") -> AiProvider.FREEMODEL
                k.startsWith("fc-") -> AiProvider.FIRECRAWL
                k.startsWith("e2b_") -> AiProvider.E2B
                k.startsWith("sk-apx") || k.startsWith("apx-") -> AiProvider.APINEX
                k.startsWith("gsk_") -> AiProvider.GROQ
                k.startsWith("kilo_") -> AiProvider.KILO
                k.startsWith("zai_") -> AiProvider.Z_AI
                k.startsWith("nb_") -> AiProvider.NANO_BANANA
                k.startsWith("atlas_") -> AiProvider.ATLASCLOUD
                k.startsWith("tvly-") -> AiProvider.SEARCH_API
                k.startsWith("sbp_") -> AiProvider.SUPABASE
                k.contains("supabase.co", ignoreCase = true) && k.contains("|") -> AiProvider.SUPABASE
                k.startsWith("key_") && k.length > 24 -> AiProvider.RUNWAY
                k.startsWith("fal_") -> AiProvider.FAL_AI
                k.startsWith("sk_") && k.length >= 28 -> AiProvider.ELEVENLABS
                k.startsWith("sk-or-") -> AiProvider.OPENROUTER
                k.startsWith("sk-ant-") -> AiProvider.ANTHROPIC
                k.startsWith("xai-") -> AiProvider.GROK
                k.contains("|") && k.length > 20 -> AiProvider.CLOUDFLARE
                k.startsWith("sk-") -> AiProvider.OPENAI
                else -> null
            }
        }

        fun isGeminiCompatibleKey(rawKey: String): Boolean {
            val k = rawKey.trim()
            return k.startsWith("AIza") || k.startsWith("AQ.")
        }

        fun validateKeyProviderCompatibility(
            provider: AiProvider,
            rawKey: String,
            effectiveEndpoint: String
        ): String? {
            val k = rawKey.trim()
            if (k.isEmpty()) return null
            val targetsGoogle = effectiveEndpoint.isBlank() ||
                effectiveEndpoint.contains("googleapis.com", ignoreCase = true)
            val isGoogleFamily = provider in listOf(
                AiProvider.GEMINI,
                AiProvider.GEMINI_NANO_BANANA,
                AiProvider.GEMINI_AGENT,
                AiProvider.GEMINI_OMNI_FLASH
            )
            if (isGoogleFamily && targetsGoogle && !isGeminiCompatibleKey(k)) {
                val detected = detectProviderForKey(k)
                val masked = com.example.core.SecretRedactor.maskKey(k)
                val targetHint = if (detected != null) {
                    "This looks like a ${detected.displayName} key ($masked). Move it to ${detected.displayName} instead of ${provider.displayName}."
                } else {
                    "Key $masked is not a Google AIza/AQ key for ${provider.displayName}."
                }
                return "Key-Endpoint mismatch prevented: $targetHint"
            }
            if (provider in listOf(
                    AiProvider.OPENROUTER,
                    AiProvider.OPENAI,
                    AiProvider.GROQ,
                    AiProvider.DEEPSEEK,
                    AiProvider.ANTHROPIC,
                    AiProvider.ELEVENLABS,
                    AiProvider.FAL_AI,
                    AiProvider.KIE_AI,
                    AiProvider.RUNWAY,
                    AiProvider.FREEMODEL,
                    AiProvider.FREEMODEL_VIDEO
                ) && isGeminiCompatibleKey(k)
            ) {
                val masked = com.example.core.SecretRedactor.maskKey(k)
                return "Key-Endpoint mismatch prevented: $masked is a Google Gemini key — add it under Gemini instead of ${provider.displayName}."
            }
            return null
        }
    }
}

enum class PdfVisualStyle(
    val id: String,
    val displayName: String,
    val summary: String
) {
    EDITORIAL("editorial", "Editorial", "Warm paper, vermilion + powder blue accents, serif italics"),
    SOFT("soft", "Soft", "Generous white space, pastel green cards, friendly sans"),
    NOIR("noir", "Noir", "Charcoal grid, lime accents, Playfair-style display"),
    BLUEPRINT("blueprint", "Blueprint", "Royal blue, monospace technical type, diagram grid"),
    MODERN("modern", "Modern", "Terracotta cover, staggered grotesque, geometric shapes");

    companion object {
        fun fromRaw(raw: String?): PdfVisualStyle {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull {
                it.id == clean || it.name.equals(clean, ignoreCase = true)
            } ?: EDITORIAL
        }
    }
}

enum class VideoBorderStyle(val label: String) {
    NONE("No Border"),
    SOLID("Clean Solid"),
    GRADIENT("Gradient Glow"),
    DOUBLE("Double Frame"),
    ROUNDED_AMBIENT("Rounded Ambient")
}

enum class VideoColorGrade(val label: String) {
    NONE("Natural"),
    VIVID("Vivid"),
    TEAL_ORANGE("Teal & Orange"),
    NOIR_BW("Noir B&W"),
    WARM_SUNSET("Warm Sunset"),
    CRISP_STUDIO("Crisp Studio"),
    CINEMA("Cinema Moody")
}

enum class CaptionStyleOption(val label: String) {
    PILL("Dark Pill"),
    OUTLINE("Clean Outline"),
    BAR("Banner Bar")
}

enum class CaptionPosition(val label: String) {
    BOTTOM("Bottom"),
    CENTER("Center"),
    TOP("Top")
}

enum class VideoMotionPreset(val label: String) {
    ZOOM_IN("Slow Push-In"),
    ZOOM_OUT("Cinematic Pull-Out"),
    PAN_RIGHT("Smooth Pan"),
    ORBIT_DRIFT("Handheld Orbit"),
    PULSE_ZOOM("Beat Zoom Pulse"),
    STATIC("Locked Static")
}

@Serializable
data class RealEstateGraphicsSpec(
    val enabled: Boolean = false,
    val price: String = "",
    val location: String = "",
    val sizeSqft: String = "",
    val bedsBaths: String = "",
    val propertyType: String = "Luxury Residence",
    val agentCta: String = "DM or Call for Private Tour",
    val animationStyle: String = "SLIDE_IN"
)

@Serializable
data class VideoEditSpec(
    val specId: String = "SPEC 01",
    val commandLabel: String = "/effects profile",
    val preset: String = "profile",
    val aspectRatio: String = "9:16",
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val speedMultiplier: Float = 1.0f,
    val motionPreset: VideoMotionPreset = VideoMotionPreset.ZOOM_IN,
    val zoomIntensity: Float = 0.14f,
    val colorGrade: VideoColorGrade = VideoColorGrade.CRISP_STUDIO,
    val vignetteStrength: Float = 0.25f,
    val borderStyle: VideoBorderStyle = VideoBorderStyle.NONE,
    val borderColorHex: Int = 0xFFD97757.toInt(),
    val borderWidthDp: Float = 10f,
    val blurBox: BlurBoxState = BlurBoxState(enabled = false),
    val captionsEnabled: Boolean = false,
    val captionStyle: CaptionStyleOption = CaptionStyleOption.PILL,
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val captionColorHex: Int = 0xFFFFFFFF.toInt(),
    val cues: List<SubtitleCue> = emptyList(),
    val realEstate: RealEstateGraphicsSpec = RealEstateGraphicsSpec(),
    val lowerThirdTitle: String? = null,
    val hookHeadline: String? = null,
    val progressBarEnabled: Boolean = false,
    val originalVolume: Float = 1.0f,
    val dubVolume: Float = 0.0f
)

@Serializable
data class RecapTransformConfig(
    val enableBurmeseDubbing: Boolean = true,
    val enableBurmeseSubtitles: Boolean = true,
    val enableWatermarkBlurBox: Boolean = true,
    val enableMovingAntiCopyWatermark: Boolean = true,
    val watermarkText: String = "Firechatai",
    val aspectRatioOverride: String = "",
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val pacingSpeedMultiplier: Float = 1.0f,
    val colorGrade: VideoColorGrade = VideoColorGrade.CRISP_STUDIO,
    val resolution: String = "1080p",
    val antiCopyrightTransformEnabled: Boolean = true
)

@Serializable
enum class AgentStepStatus { PENDING, ACTIVE, DONE, ERROR }

@Serializable
data class AgentStepItem(
    val id: String,
    val title: String,
    val detail: String = "",
    val status: AgentStepStatus = AgentStepStatus.PENDING
)

@Serializable
enum class MessageArtifactType {
    PDF,
    VIDEO,
    EDITABLE_DOC,
    SKILL,
    WEB_BUNDLE,
    PRO_DIAGNOSTIC,
    PHONE_PERMISSION,
    ADB_WORKSPACE,
    COMMAND_APPROVAL,
    WORKSPACE_BROWSER,
    ANIMATED_REEL,
    INTERACTIVE_WORKSPACE,
    ACETATE_LIGHT_TABLE,
    STICKER_PRESS,
    OMNI_TRANSITION,
    TEAM_RUN,
    ERROR
}

@Serializable
enum class InteractiveArtifactKind(val badgeLabel: String) {
    TRACKER("Tracker"),
    CHECKLIST("Checklist"),
    PLANNER("Planner"),
    QUIZ("Quiz"),
    FORM("Intake Form"),
    REVIEWER("Draft Reviewer"),
    WORKSPACE("Workspace"),
    CODE_APP("MakeCode App")
}

@Serializable
data class InteractiveArtifactItem(
    val id: String,
    val title: String,
    val note: String = "",
    val tag: String = "",
    val completed: Boolean = false,
    val selectedOption: String = "",
    val options: List<String> = emptyList(),
    val correctOption: String = ""
)

@Serializable
data class InteractiveArtifactField(
    val id: String,
    val label: String,
    val placeholder: String = "",
    val value: String = "",
    val multiline: Boolean = false
)

@Serializable
data class InteractiveArtifactPayload(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val kind: InteractiveArtifactKind = InteractiveArtifactKind.CHECKLIST,
    val items: List<InteractiveArtifactItem> = emptyList(),
    val fields: List<InteractiveArtifactField> = emptyList(),
    val aiActionLabel: String = "AI Summarize & Check",
    val aiActionPrompt: String = "Summarize progress, highlight open priorities, and suggest practical next steps.",
    val lastAiOutput: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val previewHtml: String = "",
    val sourceCode: String = "",
    val stackLabel: String = "",
    val scrapeSourceUrl: String = "",
    val sandboxStatus: String = ""
)

@Serializable
data class LinkedReferenceItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val statusBadge: String = "",
    val actionPrompt: String = ""
)

@Serializable
data class MotionBeatItem(
    val phase: String,
    val timeWindow: String,
    val curve: String,
    val detail: String
)

@Serializable
data class AnimatedReelPayload(
    val id: String,
    val title: String,
    val concept: String = "",
    val aspectRatio: String = "9:16",
    val durationSec: Int = 8,
    val paletteSummary: String = "",
    val soundDesignNote: String = "",
    val beats: List<MotionBeatItem> = emptyList(),
    val avoidRules: List<String> = emptyList(),
    val harnessChecks: List<String> = emptyList(),
    val htmlContent: String = ""
)

@Serializable
data class ChatErrorPayload(
    val message: String,
    val isApiKeyError: Boolean = false,
    val canRetry: Boolean = true,
    val retryPrompt: String = "",
    val retryMediaPaths: List<String> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
enum class PermissionDecisionStatus {
    PENDING,
    ALLOWED,
    DENIED
}

@Serializable
data class PhonePermissionPayload(
    val id: String,
    val requestedScopes: List<String> = emptyList(),
    val scopeNote: String = "Only the selected scopes above will be read when you tap Allow.",
    val status: PermissionDecisionStatus = PermissionDecisionStatus.PENDING,
    val originalPrompt: String = "",
    val resultSummary: String? = null
)

@Serializable
enum class CommandApprovalKind {
    ADB_SHELL,
    SSH
}

@Serializable
enum class CommandApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED,
    EXECUTED,
    FAILED
}

@Serializable
data class CommandApprovalPayload(
    val id: String,
    val kind: CommandApprovalKind = CommandApprovalKind.ADB_SHELL,
    val actionCategory: String = "SHELL",
    val target: String = "",
    val command: String = "",
    val explanation: String = "",
    val status: CommandApprovalStatus = CommandApprovalStatus.PENDING,
    val autoExecuteCountdownSec: Int = 0,
    val userEditedCommand: String? = null,
    val routineRuleName: String = "",
    val output: String? = null
)

@Serializable
data class WorkspaceFileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean = false,
    val sizeBytes: Long = 0L
)

@Serializable
data class WorkspaceBrowserPayload(
    val projectFolder: String = "default-project",
    val currentPath: String = "/",
    val bridgeUrl: String = "",
    val tailscaleUrl: String = "",
    val tailscaleConnected: Boolean = false,
    val entries: List<WorkspaceFileEntry> = emptyList(),
    val statusNote: String = ""
)

@Serializable
data class WorkspaceConfig(
    val projectFolder: String = "default-project",
    val adbPaired: Boolean = false,
    val adbHostPort: String = "",
    val adbDeviceSummary: String = "",
    val bridgeUrl: String = "",
    val tailscaleUrl: String = "",
    val sshTarget: String = ""
)

@Serializable
data class DiagnosticMetricItem(
    val label: String,
    val score: String,
    val detail: String = ""
)

@Serializable
data class ProDiagnosticPayload(
    val capabilityTitle: String,
    val headlineBadge: String = "",
    val overallScore: String = "",
    val summary: String = "",
    val metrics: List<DiagnosticMetricItem> = emptyList(),
    val paletteHexColors: List<String> = emptyList(),
    val recommendationChips: List<String> = emptyList(),
    val visualCompositePath: String? = null
)

@Serializable
data class WebImageResult(
    val imageUrl: String,
    val title: String = "",
    val sourceDomain: String = "",
    val sourcePageUrl: String = ""
)

@Serializable
data class WebLinkCardInfo(
    val url: String,
    val title: String,
    val domain: String,
    val summary: String = "",
    val previewImageUrl: String? = null
)

@Serializable
data class MessageArtifactInfo(
    val type: MessageArtifactType,
    val title: String,
    val subtitle: String = "",
    val filePath: String = "",
    val fileExtension: String = "",
    val pdfStyle: String? = null,
    val pageCount: Int = 1,
    val originalContent: String? = null,
    val editableContent: String? = null,
    val pdfSectionsJson: String? = null,
    val videoSpecJson: String? = null,
    val sourceVideoPath: String? = null,
    val sourceImagePath: String? = null,
    val projectId: String? = null,
    val videoId: String? = null,
    val videoProvider: String? = null,
    val webImages: List<WebImageResult> = emptyList(),
    val webLinks: List<WebLinkCardInfo> = emptyList(),
    val searchQueries: List<String> = emptyList(),
    val searchProvider: String = "",
    val isTransparentPng: Boolean = false,
    val followUpSuggestions: List<String> = emptyList(),
    val diagnosticJson: String? = null,
    val permissionJson: String? = null,
    val commandApprovalJson: String? = null,
    val workspaceJson: String? = null,
    val animatedReelJson: String? = null,
    val interactiveArtifactJson: String? = null,
    val acetateJson: String? = null,
    val stickerPressJson: String? = null,
    val omniTransitionJson: String? = null,
    val teamRunJson: String? = null,
    val linkedItems: List<LinkedReferenceItem> = emptyList(),
    val errorJson: String? = null,
    val attachedMediaPaths: List<String> = emptyList()
)

@Serializable
data class GeneratedVideoResult(
    val filePath: String,
    val providerName: String,
    val modelId: String,
    val videoId: String,
    val interactionId: String = ""
)

@Serializable
enum class AutoTaskCadence(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    ON_DEMAND("On Demand")
}

@Serializable
data class ScheduledAutoTask(
    val id: String,
    val title: String,
    val prompt: String,
    val cadence: AutoTaskCadence = AutoTaskCadence.DAILY,
    val enabled: Boolean = true,
    val variableNames: List<String> = emptyList(),
    val requiresApproval: Boolean = true,
    val autoCountdownSec: Int = 0,
    val actionCategory: String = "CHAT",
    val lastRunAtMs: Long? = null,
    val lastResultSummary: String = "",
    val createdAtMs: Long = 0L
)

@Serializable
enum class VoiceStudioPreset(
    val id: String,
    val label: String,
    val elevenLabsVoiceId: String,
    val geminiVoiceName: String,
    val openAiVoice: String,
    val styleTag: String
) {
    RACHEL("rachel", "Aria · Warm Clear", "21m00Tcm4TlvDq8ikWAM", "Kore", "nova", "Warm Studio"),
    ADAM("adam", "Orion · Deep Narrator", "pNInz6obpgDQGcFmaJgB", "Charon", "onyx", "Cinema Deep"),
    BELLA("bella", "Nova · Bright Host", "EXAVITQu4vr4xnSDxMaL", "Aoede", "shimmer", "Crisp Host"),
    STORY("story", "Zay · Burmese Storyteller", "TxGEqnHWrfWFTfGW9XjX", "Fenrir", "echo", "Burmese Recap"),
    CUSTOM_CLONE("custom_clone", "Cloned Reference Voice", "21m00Tcm4TlvDq8ikWAM", "Puck", "alloy", "Voice Sample");

    companion object {
        fun fromId(raw: String?): VoiceStudioPreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: RACHEL
    }
}

@Serializable
data class VoiceStudioSettings(
    val preset: VoiceStudioPreset = VoiceStudioPreset.RACHEL,
    val pace: Float = 1.0f,
    val expressiveness: Float = 0.7f,
    val speakRepliesAutomatically: Boolean = false,
    val referenceSamplePath: String? = null,
    val clonedElevenLabsVoiceId: String? = null
)

@Serializable
data class SharedMessageLink(
    val shareId: String = "",
    val shareUrl: String = "",
    val sessionId: String = "",
    val messageId: String = "",
    val authorUid: String = "",
    val authorName: String = "Firechat Ai",
    val role: String = "MODEL",
    val messageText: String = "",
    val promptText: String = "",
    val modelUsed: String = "",
    val attachmentType: String = "NONE",
    val createdAtMs: Long = System.currentTimeMillis()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
