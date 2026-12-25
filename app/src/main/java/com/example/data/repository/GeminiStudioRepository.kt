package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.util.Log
import com.example.core.SecretRedactor
import com.example.data.model.AcetateLayerItem
import com.example.data.model.AcetateLightTablePayload
import com.example.data.model.AiProvider
import com.example.data.model.AspectRatioOption
import com.example.data.model.BlurBoxState
import com.example.data.model.ByokSettings
import com.example.data.model.CaptionPosition
import com.example.data.model.CaptionStyleOption
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTierMode
import com.example.data.model.GeneratedVideoResult
import com.example.data.model.InteractiveArtifactField
import com.example.data.model.InteractiveArtifactItem
import com.example.data.model.InteractiveArtifactKind
import com.example.data.model.InteractiveArtifactPayload
import com.example.data.model.LinkedReferenceItem
import com.example.data.model.McpServerConfig
import com.example.data.model.PdfVisualStyle
import com.example.data.model.RealEstateGraphicsSpec
import com.example.data.model.StickerItem
import com.example.data.model.StickerPressPayload
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoBorderStyle
import com.example.data.model.VideoColorGrade
import com.example.data.model.VideoEditSpec
import com.example.data.model.VideoMotionPreset
import com.example.data.model.VoiceStudioPreset
import com.example.data.model.VoiceStudioSettings
import com.example.data.model.WebLinkCardInfo
import com.example.media.PdfSection
import com.example.media.StickerSheetAndZipHelper
import com.example.media.StructuredPdfDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class MissingOrInvalidApiKeyException(message: String) : IllegalStateException(message)
class Quota429ImageException(message: String) : IllegalStateException(message)

data class ChatRouteConfig(
    val baseUrl: String,
    val modelId: String,
    val bearerKey: String,
    val isAstraRoute: Boolean
)

data class RecapAnalysisResult(
    val originalTranscript: String,
    val burmeseScript: String,
    val hookHeadline: String,
    val cues: List<SubtitleCue>,
    val suggestedBlurBox: BlurBoxState,
    val segmentSummaries: List<String> = emptyList(),
    val analyzedDurationMs: Long = 0L
)

data class GeneratedImageOutcome(
    val bitmap: Bitmap,
    val modelUsed: String,
    val responseText: String = "",
    val groundedLinks: List<WebLinkCardInfo> = emptyList(),
    val searchQueries: List<String> = emptyList(),
    val interactionId: String = "",
    val isTransparentPng: Boolean = false
)

data class GeminiAgentWorkspaceFile(
    val name: String,
    val relativePath: String,
    val localFilePath: String,
    val mimeType: String
)

data class GeminiAgentRunOutcome(
    val interactionId: String,
    val environmentId: String,
    val markdownText: String,
    val files: List<GeminiAgentWorkspaceFile> = emptyList(),
    val agentId: String
)

class GeminiStudioRepository {

    private val tlsSpecs = listOf(
        okhttp3.ConnectionSpec.MODERN_TLS,
        okhttp3.ConnectionSpec.CLEARTEXT
    )

    private val httpClient = OkHttpClient.Builder()
        .connectionSpecs(tlsSpecs)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val mcpClient = OkHttpClient.Builder()
        .connectionSpecs(tlsSpecs)
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun clientForAttempt(callTimeoutSec: Long, readTimeoutSec: Long): OkHttpClient =
        httpClient.newBuilder()
            .connectTimeout(minOf(20L, callTimeoutSec), TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(minOf(45L, callTimeoutSec), TimeUnit.SECONDS)
            .callTimeout(callTimeoutSec, TimeUnit.SECONDS)
            .build()

    private fun isTimeoutOrNetworkError(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any {
            it is SocketTimeoutException ||
                it is InterruptedIOException ||
                it is java.net.UnknownHostException ||
                it is java.net.ConnectException ||
                it is javax.net.ssl.SSLException ||
                it is javax.net.ssl.SSLHandshakeException ||
                it is java.net.ProtocolException ||
                it is java.io.EOFException ||
                it is IOException
        }

    private fun resolveVisionModelForProvider(provider: AiProvider, rawModelId: String): String {
        val clean = rawModelId.trim().ifBlank { provider.defaultModel }
        val lower = clean.lowercase()
        val alreadyVision = "gpt-4o" in lower || "claude" in lower || "gemini" in lower ||
            "vision" in lower || "vl" in lower || "pixtral" in lower ||
            "llama-4" in lower || "llama-3.2" in lower || "grok-2-vision" in lower ||
            "glm-4v" in lower
        if (alreadyVision) return clean
        return when (provider) {
            AiProvider.OPENAI -> "gpt-4o"
            AiProvider.OPENROUTER -> "google/gemini-2.5-flash"
            AiProvider.KILO -> "google/gemini-2.5-flash"
            AiProvider.GROQ -> "meta-llama/llama-4-scout-17b-16e-instruct"
            AiProvider.GROK -> "grok-2-vision-1212"
            AiProvider.CLOUDFLARE -> "@cf/meta/llama-3.2-11b-vision-instruct"
            AiProvider.Z_AI -> "glm-4v-plus"
            AiProvider.KIMI -> "moonshot-v1-8k-vision-preview"
            else -> clean
        }
    }

    private fun buildModelFallbackChain(
        primaryModelId: String,
        chatTierMode: ChatTierMode = ChatTierMode.PRO_CHAT
    ): List<String> {
        val sanitizedPrimary = ByokSettings.sanitizeModelId(primaryModelId)
        val ordered = if (chatTierMode == ChatTierMode.LOW_CHAT) {
            listOf(
                "gemini-2.5-flash-lite",
                sanitizedPrimary,
                "gemini-2.5-flash",
                "gemini-3-flash-preview"
            )
        } else {
            listOf(
                sanitizedPrimary,
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite",
                "gemini-3-flash-preview",
                "gemini-3.8-flash"
            )
        }
        return ordered.filter { it.isNotBlank() && !ByokSettings.isDeprecatedModel(it) }.distinct()
    }

    fun resolveChatRouteConfig(
        provider: AiProvider,
        selectedModelId: String,
        customEndpoint: String,
        candidateKey: String
    ): ChatRouteConfig {
        if (ByokSettings.isExperientialAstraModel(selectedModelId)) {
            val explabsKey = ByokSettings.builtinExplabsKeyOrNull()
                ?: throw MissingOrInvalidApiKeyException(
                    "Missing EXPLABS_API_KEY in AI Studio Secrets / BuildConfig for model gpt-6.3-astra."
                )
            return ChatRouteConfig(
                baseUrl = ByokSettings.EXPERIENTIAL_LABS_V1_BASE,
                modelId = ByokSettings.EXPERIENTIAL_ASTRA_MODEL,
                bearerKey = explabsKey,
                isAstraRoute = true
            )
        }
        if (provider == AiProvider.CLOUDFLARE) {
            val (cfBase, cfBearer) = ByokVaultRepository.resolveCloudflareEndpointAndToken(candidateKey, customEndpoint)
            return ChatRouteConfig(
                baseUrl = cfBase,
                modelId = selectedModelId.trim().ifBlank { provider.defaultModel },
                bearerKey = cfBearer,
                isAstraRoute = false
            )
        }
        val rawUrl = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: provider.baseUrl.trimEnd('/')
        val effectiveUrl = if (provider == AiProvider.APINEX) {
            ByokVaultRepository.normalizeApinexV1Base(rawUrl)
        } else {
            rawUrl
        }
        return ChatRouteConfig(
            baseUrl = effectiveUrl,
            modelId = selectedModelId.trim().ifBlank { provider.defaultModel },
            bearerKey = candidateKey.trim(),
            isAstraRoute = false
        )
    }

    private fun requireKeys(rawKeys: List<String>, provider: AiProvider): List<String> {
        val clean = ApiKeyPoolScheduler.prioritizeKeys(rawKeys)
        if (clean.isEmpty()) {
            throw MissingOrInvalidApiKeyException(
                "Please add an active ${provider.displayName} API Key in AI Hub & Model settings."
            )
        }
        return clean
    }

    private fun isApiKeyRejected(httpCode: Int, errorBody: String): Boolean {
        if (httpCode == 401) return true
        val lower = errorBody.lowercase()
        return "api_key_invalid" in lower ||
            "api key not valid" in lower ||
            "invalid api key" in lower ||
            "invalid_api_key" in lower ||
            "authentication_error" in lower ||
            "api key expired" in lower ||
            (httpCode == 400 && "key" in lower && "invalid" in lower) ||
            (httpCode == 403 && ("api key" in lower || "permission_denied" in lower))
    }

    private fun isKeyRotationEligible(httpCode: Int, errorBody: String): Boolean {
        if (httpCode in listOf(401, 402, 403, 429, 500, 502, 503, 504)) return true
        val lower = errorBody.lowercase()
        return "quota" in lower ||
            "rate limit" in lower ||
            "rate_limit" in lower ||
            "resource_exhausted" in lower ||
            "insufficient_quota" in lower ||
            "overloaded" in lower ||
            "more credits" in lower ||
            "max_tokens" in lower
    }

    private fun isModelFallbackEligible(httpCode: Int, errorBody: String): Boolean {
        if (httpCode in listOf(404, 429, 500, 502, 503, 504)) return true
        val lower = errorBody.lowercase()
        return "not found" in lower ||
            "no longer available" in lower ||
            "not supported for generatecontent" in lower ||
            "overloaded" in lower ||
            "high demand" in lower ||
            "quota" in lower ||
            "rate limit" in lower ||
            "unavailable" in lower
    }

    private fun parseAffordableMaxTokens(errorBody: String, currentLimit: Int): Int? {
        val match = Regex("""can only afford\s+(\d+)""", RegexOption.IGNORE_CASE).find(errorBody)
            ?: Regex("""afford\s+up\s+to\s+(\d+)""", RegexOption.IGNORE_CASE).find(errorBody)
        val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (parsed != null && parsed in 128 until currentLimit) {
            return (parsed - 32).coerceAtLeast(128)
        }
        return when {
            currentLimit > 2048 -> 2048
            currentLimit > 1024 -> 1024
            currentLimit > 512 -> 512
            else -> null
        }
    }

    private fun discoverLiveFlashModels(
        apiKey: String,
        exclude: Set<String>,
        wantImage: Boolean = false,
        geminiEndpointBase: String = GEMINI_BASE
    ): List<String> {
        return runCatching {
            val base = geminiEndpointBase.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                ?: GEMINI_BASE
            val req = Request.Builder()
                .url("$base/models")
                .addHeader("x-goog-api-key", apiKey.trim())
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching emptyList()
                val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("models") ?: JSONArray()
                val discovered = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGen = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGen = true
                            break
                        }
                    }
                    if (!supportsGen) continue
                    val id = item.optString("name").removePrefix("models/").trim()
                    val lower = id.lowercase()
                    if (!lower.startsWith("gemini-")) continue
                    if (ByokSettings.isDeprecatedModel(id)) continue
                    if (id in exclude) continue
                    if ("embedding" in lower || "tts" in lower || "robotics" in lower ||
                        "computer-use" in lower || "native-audio" in lower || "aqa" in lower
                    ) continue

                    if (wantImage) {
                        if ("image" in lower || "nano-banana" in lower) discovered.add(id)
                    } else {
                        if ("image" !in lower) discovered.add(id)
                    }
                }
                discovered.distinct().sortedWith(
                    compareBy<String>(
                        { if ("flash" in it && "lite" !in it) 0 else 1 },
                        { if ("flash" in it) 0 else 1 },
                        { if ("pro" in it) 0 else 1 },
                        { it }
                    )
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchActiveMcpContext(servers: List<McpServerConfig>): String = withContext(Dispatchers.IO) {
        val activeHttp = servers.filter { it.enabled && it.url.isNotBlank() }
        if (activeHttp.isEmpty()) return@withContext ""
        val lines = mutableListOf<String>()
        for (srv in activeHttp.take(4)) {
            runCatching {
                val (_, tools) = com.example.media.McpConnectorEngine.initializeAndListTools(srv)
                if (tools.isNotEmpty()) {
                    val toolSummary = tools.take(10).joinToString(", ") { t ->
                        if (t.description.isNotBlank()) "${t.name} (${t.description.take(48)})" else t.name
                    }
                    lines.add("MCP[${srv.name}] tools: $toolSummary")
                } else {
                    lines.add("MCP[${srv.name}] connected (${srv.url})")
                }
            }
        }
        if (lines.isEmpty()) "" else "\nConnected Remote MCP Servers & Tools:\n" + lines.joinToString("\n")
    }

    /**
     * Streams chat reply across the selected provider and automatically fails over across
     * key pools, safe downgraded max_tokens on HTTP 402, fallback models on 404/503/429,
     * and secondary configured providers if the primary provider is exhausted.
     */
    fun streamChatWithAutoFailover(
        settings: ByokSettings,
        prompt: String,
        historyMessages: List<ChatMessage>,
        attachedImages: List<Bitmap> = emptyList(),
        attachedAudioBytes: ByteArray? = null,
        attachedAudioMime: String = "audio/mp4",
        mcpContext: String = "",
        personalPreferences: String = "",
        chatTierMode: ChatTierMode = settings.chatTierMode,
        onModelAutoMigrated: suspend (AiProvider, String) -> Unit = { _, _ -> },
        onGroundingLinks: suspend (List<WebLinkCardInfo>) -> Unit = {},
        onFailoverNotice: suspend (String) -> Unit = {}
    ): Flow<String> = flow {
        val candidates = settings.fallbackProviderCandidates()
        val agentKeys = settings.allGeminiAgentKeys()
        if (candidates.isEmpty() && agentKeys.isEmpty()) {
            throw MissingOrInvalidApiKeyException(
                "Please add an active API Key in Admin Control."
            )
        }

        val activeChatCandidates = candidates.filter { (prov, keys) ->
            prov.isChatCapable && prov != AiProvider.GATEWAY && keys.isNotEmpty()
        }
        var lastError: Exception? = null
        var anyRejectedOnly = true
        val attemptErrors = mutableListOf<String>()
        val failoverNotices = mutableListOf<String>()

        fun formatProviderSkipNotice(provider: AiProvider, detail: String): String {
            val lower = detail.lowercase()
            val is402 = "402" in lower || hasExhaustedBalanceMessage(lower)
            return if (is402) {
                val billingHint = if (provider == AiProvider.OPENAI) {
                    " — check https://platform.openai.com/settings/organization/billing"
                } else ""
                "${provider.displayName} (402 Insufficient Balance$billingHint)"
            } else {
                "${provider.displayName} (${detail.take(80)})"
            }
        }

        for ((idx, candidate) in activeChatCandidates.withIndex()) {
            val (provider, keys) = candidate
            val hasBackupAfterThis = idx < activeChatCandidates.lastIndex
            val targetModel = settings.activeModelFor(provider)
            var emitted = false
            var bestEmittedText = ""
            try {
                streamMultiProviderChatReply(
                    provider = provider,
                    apiKeys = keys,
                    selectedModelId = targetModel,
                    prompt = prompt,
                    historyMessages = historyMessages,
                    attachedImages = attachedImages,
                    attachedAudioBytes = attachedAudioBytes,
                    attachedAudioMime = attachedAudioMime,
                    mcpContext = mcpContext,
                    personalPreferences = personalPreferences,
                    chatTierMode = chatTierMode,
                    customEndpoint = settings.endpointFor(provider),
                    skipCoolingModelPairs = hasBackupAfterThis,
                    onModelAutoMigrated = { workingModel ->
                        onModelAutoMigrated(provider, workingModel)
                    },
                    onGroundingLinks = onGroundingLinks
                ).collect { chunk ->
                    if (chunk.isNotBlank() && (chunk.length >= bestEmittedText.length || bestEmittedText.isBlank())) {
                        emitted = true
                        bestEmittedText = chunk
                        emit(chunk)
                    }
                }
                if (emitted) {
                    if (failoverNotices.isNotEmpty()) {
                        onFailoverNotice(
                            "Skipped ${failoverNotices.distinct().joinToString(", ")} → failed over to ${provider.displayName}"
                        )
                    }
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: MissingOrInvalidApiKeyException) {
                if (emitted && bestEmittedText.isNotBlank()) return@flow
                val detail = SecretRedactor.sanitize(e.message ?: "Rejected key")
                attemptErrors.add("${provider.displayName} ($targetModel): $detail")
                failoverNotices.add(formatProviderSkipNotice(provider, detail))
                Log.w(TAG, "${provider.displayName} keys unavailable, rotating to next provider...")
                lastError = e
            } catch (e: Exception) {
                if (emitted && bestEmittedText.isNotBlank()) return@flow
                anyRejectedOnly = false
                lastError = e
                val detail = SecretRedactor.sanitize(e.message ?: "Failed")
                attemptErrors.add("${provider.displayName} ($targetModel): $detail")
                failoverNotices.add(formatProviderSkipNotice(provider, detail))
                Log.w(
                    TAG,
                    "${provider.displayName} failed ($detail), failing over cleanly..."
                )
            }
        }

        if (activeChatCandidates.isEmpty() && agentKeys.isNotEmpty()) {
            val agentOutcome = runGeminiAgentWorkflow(
                apiKeys = agentKeys,
                agentId = settings.sharedAdminConfig.geminiAgentId.ifBlank {
                    settings.activeModelFor(AiProvider.GEMINI_AGENT)
                },
                prompt = prompt,
                workspaceOutDir = null,
                attachedImages = attachedImages,
                customEndpoint = settings.endpointFor(AiProvider.GEMINI_AGENT)
            )
            if (agentOutcome.markdownText.isNotBlank()) {
                emit(agentOutcome.markdownText)
                return@flow
            }
        }

        val finalError = lastError
        if (anyRejectedOnly && finalError is MissingOrInvalidApiKeyException) {
            throw finalError
        }
        val attemptedSummary = attemptErrors.distinct().takeLast(5).joinToString(" • ")
        throw IllegalStateException(
            SecretRedactor.sanitize(
                attemptedSummary.ifBlank { finalError?.message.orEmpty() }
            ).ifBlank { "Unable to complete request across available models and keys. Tap Retry." }
        )
    }.flowOn(Dispatchers.IO)

    fun streamMultiProviderChatReply(
        provider: AiProvider,
        apiKeys: List<String>,
        selectedModelId: String,
        prompt: String,
        historyMessages: List<ChatMessage>,
        attachedImages: List<Bitmap> = emptyList(),
        attachedAudioBytes: ByteArray? = null,
        attachedAudioMime: String = "audio/mp4",
        mcpContext: String = "",
        personalPreferences: String = "",
        chatTierMode: ChatTierMode = ChatTierMode.PRO_CHAT,
        customEndpoint: String = "",
        skipCoolingModelPairs: Boolean = false,
        onModelAutoMigrated: suspend (String) -> Unit = {},
        onGroundingLinks: suspend (List<WebLinkCardInfo>) -> Unit = {}
    ): Flow<String> = flow {
        val isAstraModel = ByokSettings.isExperientialAstraModel(selectedModelId)
        val keys = if (isAstraModel) {
            listOf(
                ByokSettings.builtinExplabsKeyOrNull()
                    ?: throw MissingOrInvalidApiKeyException(
                        "Missing EXPLABS_API_KEY in AI Studio Secrets / BuildConfig for model gpt-6.3-astra."
                    )
            )
        } else {
            requireKeys(apiKeys, provider)
        }
        val attemptCallSec = when (chatTierMode) {
            ChatTierMode.LOW_CHAT -> 45L
            ChatTierMode.MAKE_CODE -> 120L
            else -> 75L
        }
        val attemptReadSec = when (chatTierMode) {
            ChatTierMode.LOW_CHAT -> 35L
            ChatTierMode.MAKE_CODE -> 105L
            else -> 60L
        }
        val attemptClient = clientForAttempt(attemptCallSec, attemptReadSec)
        val tierDirective = when (chatTierMode) {
            ChatTierMode.LOW_CHAT -> " Keep responses crisp, direct, and concise."
            ChatTierMode.BALANCED_CHAT -> " Respond clearly, naturally, and in well-structured paragraphs or short bullets."
            ChatTierMode.MAKE_CODE -> " You are acting in MakeCode Builder mode as a Principal Full-Stack Engineer: return clean, runnable React/TypeScript/Tailwind/HTML code or exact valid JSON strictly matching the requested schema, handling edge cases, responsive accessibility, and complete interactive logic."
            ChatTierMode.PRO_CHAT -> " Write in a calm, clear, articulate editorial voice—smooth paragraph transitions, clean typography without decorative callout boxes, `>` quote spam, or robotic template labels. " +
                "Organize nuanced answers naturally with clear headings (`##` / `###`), concise bullets or numbered lists, and well-proportioned paragraphs. " +
                "When reporting multi-step work or progress, summarize completed work with clean `✓` lines and practical next actions without dumping unrequested code. " +
                "For software engineering, architecture, or debugging questions: reason like a Principal Software Engineer—trace root causes systematically (logs, HTTP status codes, race conditions, dependency/Gradle/config conflicts, schemas, security), provide complete runnable code without stubs in any requested language (Kotlin, TypeScript, Python, Go, Rust, SQL, Bash), and state clear verification steps and edge cases. " +
                "For teaching, study lessons, language coaching & exam prep (Burmese or English): deliver clear explanations with numbered headings, key rules, natural examples, side-by-side ✓ Correct vs ✗ Incorrect contrasts, compact Cue Cards, and practical memory tips. " +
                "For product strategy, planning, or video creative direction (topics, hooks, scripts, scene prompts): focus on original creative angles, retention pacing, and structured comparisons cleanly using Markdown tables (`| Column | Column |`) when comparing options. " +
                "ONLY when the user explicitly requests code, debugging, scripts, HTML/CSS/JS, or raw JSON: provide exact, complete runnable output in clean fenced code blocks. " +
                "For STEM & homework: show clean step-by-step derivations, SI units, and balanced equations. " +
                "For PDFs & long texts: cite exact quotes and [Page X] references accurately, or translate faithfully while preserving headings and structure."
        }
        val effectiveTokenBudget = if (chatTierMode == ChatTierMode.MAKE_CODE) {
            chatTierMode.maxTokens.coerceAtMost(8192)
        } else {
            chatTierMode.maxTokens.coerceAtMost(SAFE_DEFAULT_MAX_TOKENS)
        }
        val systemText = buildString {
            if (chatTierMode == ChatTierMode.MAKE_CODE) {
                append(
                    "You are Firechat ai MakeCode Builder, a Principal Software Engineer & React + TypeScript + Tailwind UI/app architect. " +
                        "NEVER invent fake API responses, tool runs, or deployment URLs. Follow exact JSON or code format instructions." +
                        tierDirective
                )
            } else {
                append(
                    "You are Firechat ai, a warm, articulate assistant and Principal Software Engineer fluent in both Burmese (Myanmar Unicode) and English. " +
                        "STRICT EXECUTION & 100% NO FAKE RULE: Do ONLY what the user explicitly requests. NEVER output programming code, HTML/CSS/JavaScript, scripts, boilerplate, or markdown code blocks (```) unless the user explicitly asks you to write, debug, or show code (or explicitly asks for raw JSON). " +
                        "When code or engineering analysis IS requested, deliver production-grade architecture, systematic root-cause debugging across HTTP/logs/dependencies, and complete runnable code with zero placeholder stubs. " +
                        "NEVER invent or guess a video_id, task_id, API key, or tool execution result—only cite exact verified IDs and tool outputs present in context. " +
                        "Write natural, engaging, well-paced prose for both reading and spoken voice. When asked for Burmese storytelling or recaps, use natural, vivid, idiomatic spoken Myanmar. " +
                        "ALWAYS distinguish honestly between real-time in-app/Live Workspace actions versus external background automation." +
                        tierDirective
                )
            }
            if (personalPreferences.isNotBlank()) {
                append("\n\nSaved User Personal Preferences (adapt explanations, examples, role, and language style accordingly):\n")
                append(personalPreferences.trim().take(1500))
            }
            if (mcpContext.isNotBlank()) {
                append(mcpContext)
            }
        }

        if (provider == AiProvider.GEMINI && !isAstraModel) {
            val contentsArray = JSONArray()
            val historySlice = if (chatTierMode == ChatTierMode.LOW_CHAT) 6 else 12
            historyMessages.takeLast(historySlice).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    contentsArray.put(
                        JSONObject()
                            .put("role", if (msg.role == "MODEL") "model" else "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    )
                }
            }

            val currentParts = JSONArray()
            attachedImages.take(5).forEach { bmp ->
                currentParts.put(encodeBitmapPart(bmp))
            }
            if (attachedAudioBytes != null && attachedAudioBytes.size <= MAX_INLINE_MEDIA_BYTES) {
                currentParts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", attachedAudioMime)
                            .put("data", Base64.encodeToString(attachedAudioBytes, Base64.NO_WRAP))
                    )
                )
            }
            currentParts.put(JSONObject().put("text", prompt))
            contentsArray.put(JSONObject().put("role", "user").put("parts", currentParts))

            val systemInstruction = JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", systemText))
            )

            val wantsGoogleSearch = (
                com.example.media.WebSearchAndLinkEngine.isWebSearchIntent(prompt) ||
                    shouldUseGoogleSearchGrounding(
                        prompt,
                        attachedImages.isNotEmpty() || attachedAudioBytes != null
                    )
                ) &&
                !prompt.contains("[MAKECODE", ignoreCase = true) &&
                !prompt.contains("[CONTENT-REFINING COMMAND", ignoreCase = true)

            fun buildGeminiChatPayload(useSearchTool: Boolean): String {
                val obj = JSONObject()
                    .put("system_instruction", systemInstruction)
                    .put("contents", contentsArray)
                    .put("generationConfig", JSONObject().put("maxOutputTokens", effectiveTokenBudget))
                if (useSearchTool) {
                    obj.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                return obj.toString()
            }

            val targetsGoogleEndpoint = customEndpoint.isBlank() || customEndpoint.contains("googleapis.com", ignoreCase = true)
            val geminiKeys = if (targetsGoogleEndpoint) {
                keys.filter { ByokSettings.isGeminiCompatibleKey(it) }
            } else keys
            if (geminiKeys.isEmpty()) {
                throw MissingOrInvalidApiKeyException(
                    "No Gemini-compatible (AIza/AQ.) API key is active for generativelanguage.googleapis.com."
                )
            }
            val initialModels = buildModelFallbackChain(selectedModelId, chatTierMode)
            val rejectedKeys = mutableSetOf<String>()
            val triedPairs = mutableSetOf<String>()
            val triedModels = mutableSetOf<String>()
            var lastError: Exception? = null
            var sawDiscoveryTrigger = false

            suspend fun attemptGeminiKeyAndModel(key: String, modelId: String, allowRetry503: Boolean): Boolean {
                triedModels.add(modelId)
                triedPairs.add("${key.trim()}::$modelId")
                var attempt = 0
                var useSearchTool = wantsGoogleSearch
                while (attempt < 2) {
                    currentCoroutineContext().ensureActive()
                    val geminiBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                        ?: GEMINI_BASE
                    val url = "$geminiBase/models/$modelId:streamGenerateContent?alt=sse"
                    val req = Request.Builder()
                        .url(url)
                        .addHeader("x-goog-api-key", key.trim())
                        .post(buildGeminiChatPayload(useSearchTool).toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    var emittedAny = false
                    val buffer = StringBuilder()
                    var retryWithBackoff = false
                    val collectedCitations = mutableListOf<WebLinkCardInfo>()

                    attemptClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) {
                            val errBody = res.body?.string().orEmpty()
                            if (res.code == 400 && useSearchTool && (
                                    "tool" in errBody.lowercase() ||
                                        "google_search" in errBody.lowercase() ||
                                        "not supported" in errBody.lowercase()
                                    )
                            ) {
                                useSearchTool = false
                                retryWithBackoff = true
                                return@use
                            }
                            if (isApiKeyRejected(res.code, errBody)) {
                                rejectedKeys.add(key)
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "HTTP ${res.code}")
                                lastError = MissingOrInvalidApiKeyException(
                                    "Gemini API key was rejected (HTTP ${res.code})."
                                )
                                return false
                            }
                            if (res.code == 429 || res.code == 402 || isInsufficientBalanceOrQuota(res.code, errBody)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "HTTP ${res.code} ($modelId)")
                                ApiKeyPoolScheduler.markKeyModelCooldown(key, modelId, 120_000L)
                                lastError = IllegalStateException(
                                    "Gemini ${res.code} on $modelId: ${SecretRedactor.sanitize(extractApiMessage(errBody))}"
                                )
                                return false
                            }
                            if (res.code in listOf(404, 408, 500, 502, 503, 504)) {
                                sawDiscoveryTrigger = true
                            }
                            if (res.code == 404) {
                                ApiKeyPoolScheduler.markKeyModelCooldown(key, modelId, 180_000L)
                                lastError = IllegalStateException("Gemini $modelId unavailable (404)")
                                return false
                            }
                            if (res.code in listOf(408, 503, 500, 502, 504) && allowRetry503 && attempt == 0) {
                                lastError = IllegalStateException("Gemini $modelId temporarily busy (${res.code})")
                                retryWithBackoff = true
                                return@use
                            }
                            if (res.code in listOf(408, 503, 500, 502, 504)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "HTTP ${res.code}")
                                ApiKeyPoolScheduler.markKeyModelCooldown(key, modelId, 60_000L)
                            }
                            lastError = IllegalStateException(
                                "Gemini $modelId unavailable (${res.code}): ${SecretRedactor.sanitize(extractApiMessage(errBody))}"
                            )
                            return false
                        }

                        val body = res.body ?: throw IllegalStateException("Empty stream response.")
                        BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val line = reader.readLine() ?: break
                                if (!line.startsWith("data:")) continue
                                val dataJson = line.removePrefix("data:").trim()
                                if (dataJson.isEmpty() || dataJson == "[DONE]") continue
                                val parsed = runCatching { JSONObject(dataJson) }.getOrNull() ?: continue
                                val deltaText = extractTextFromCandidate(parsed)
                                if (deltaText.isNotEmpty()) {
                                    buffer.append(deltaText)
                                    emittedAny = true
                                    emit(buffer.toString())
                                }
                                val (citations, _) = extractGroundingCitations(parsed)
                                if (citations.isNotEmpty()) {
                                    citations.forEach { link ->
                                        if (collectedCitations.none { it.url == link.url }) {
                                            collectedCitations.add(link)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (emittedAny) {
                        if (collectedCitations.isNotEmpty()) {
                            onGroundingLinks(collectedCitations)
                        }
                        return true
                    }
                    if (retryWithBackoff) {
                        attempt++
                        delay(550L * attempt)
                        continue
                    }
                    return false
                }
                return false
            }

            // Cascade per-model across ALL healthy/non-rejected keys so a 20/day 429 on gemini-3-flash
            // rotates across remaining keys immediately, then seamlessly drops to gemini-2.5-flash / 2.5-flash-lite.
            for (modelId in initialModels) {
                val activeKeys = geminiKeys.filter { it !in rejectedKeys }
                if (activeKeys.isEmpty()) break
                val freshForModel = activeKeys.filter { !ApiKeyPoolScheduler.isKeyModelCooling(it, modelId) }
                val candidatesForModel = when {
                    freshForModel.isNotEmpty() -> freshForModel
                    skipCoolingModelPairs -> emptyList()
                    else -> activeKeys
                }
                for (key in candidatesForModel) {
                    try {
                        if (attemptGeminiKeyAndModel(key, modelId, allowRetry503 = true)) {
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            if (modelId != selectedModelId.trim()) {
                                onModelAutoMigrated(modelId)
                            }
                            return@flow
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: MissingOrInvalidApiKeyException) {
                        rejectedKeys.add(key)
                        lastError = e
                    } catch (e: Exception) {
                        lastError = e
                        if (isTimeoutOrNetworkError(e)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Timeout/Network")
                        }
                    }
                }
            }

            // Live discovery fallback if models returned 404/5xx or remained unresolved
            val healthyDiscoveryKeys = geminiKeys.filter { it !in rejectedKeys }
            if (healthyDiscoveryKeys.isNotEmpty() && (sawDiscoveryTrigger || !skipCoolingModelPairs)) {
                val resolvedGeminiBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                    ?: GEMINI_BASE
                val discoveredModels = discoverLiveFlashModels(
                    apiKey = healthyDiscoveryKeys.first(),
                    exclude = triedModels,
                    geminiEndpointBase = resolvedGeminiBase
                )
                for (liveModel in discoveredModels.take(3)) {
                    val freshKeys = healthyDiscoveryKeys.filter { !ApiKeyPoolScheduler.isKeyModelCooling(it, liveModel) }
                        .ifEmpty { if (skipCoolingModelPairs) emptyList() else healthyDiscoveryKeys }
                    for (key in freshKeys) {
                        val pairKey = "${key.trim()}::$liveModel"
                        if (pairKey in triedPairs) continue
                        try {
                            if (attemptGeminiKeyAndModel(key, liveModel, allowRetry503 = false)) {
                                ApiKeyPoolScheduler.recordKeySuccess(key)
                                onModelAutoMigrated(liveModel)
                                return@flow
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            lastError = e
                            if (isTimeoutOrNetworkError(e)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Timeout/Network")
                            }
                        }
                    }
                }
            }

            if (rejectedKeys.size >= geminiKeys.size) {
                throw (lastError as? MissingOrInvalidApiKeyException)
                    ?: MissingOrInvalidApiKeyException("Your Gemini API Key(s) were rejected. Update them in AI Hub Settings.")
            }
            throw lastError ?: IllegalStateException("Gemini keys and fallback models exhausted; trying next provider.")
        } else if (provider == AiProvider.ANTHROPIC && !isAstraModel) {
            val messagesArray = JSONArray()
            historyMessages.takeLast(12).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    messagesArray.put(
                        JSONObject()
                            .put("role", if (msg.role == "MODEL") "assistant" else "user")
                            .put("content", msg.text)
                    )
                }
            }

            val userContent = JSONArray()
            attachedImages.take(5).forEach { bmp ->
                userContent.put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", encodeBitmapBase64(bmp))
                        )
                )
            }
            userContent.put(JSONObject().put("type", "text").put("text", prompt))
            messagesArray.put(JSONObject().put("role", "user").put("content", userContent))

            var lastError: Exception? = null
            for (key in keys) {
                var tokenBudget = effectiveTokenBudget
                var retries = 0
                while (retries < 3) {
                    currentCoroutineContext().ensureActive()
                    val payload = JSONObject()
                        .put("model", selectedModelId.trim().ifBlank { provider.defaultModel })
                        .put("max_tokens", tokenBudget)
                        .put("stream", true)
                        .put("system", systemText)
                        .put("messages", messagesArray)
                        .toString()

                    val anthBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                        ?: provider.baseUrl.trimEnd('/')
                    val req = Request.Builder()
                        .url("$anthBase/messages")
                        .addHeader("x-api-key", key.trim())
                        .addHeader("anthropic-version", "2023-06-01")
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    var emittedAny = false
                    val buffer = StringBuilder()
                    var shouldDowngradeTokens = false
                    var shouldBackoff = false
                    var moveToNextKey = false

                    try {
                        attemptClient.newCall(req).execute().use { res ->
                            if (!res.isSuccessful) {
                                val err = res.body?.string().orEmpty()
                                if (res.code == 402) {
                                    lastError = IllegalStateException("Claude credit/token limit (402): ${extractApiMessage(err)}")
                                    val exhausted = hasExhaustedBalanceMessage(err)
                                    val nextBudget = if (exhausted) null else parseAffordableMaxTokens(err, tokenBudget)
                                    if (!exhausted && nextBudget != null && retries == 0) {
                                        tokenBudget = nextBudget
                                        shouldDowngradeTokens = true
                                    } else {
                                        ApiKeyPoolScheduler.markKeyCooldown(key, 90_000L, "HTTP 402 Balance")
                                        moveToNextKey = true
                                    }
                                    return@use
                                }
                                if (isApiKeyRejected(res.code, err)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "HTTP ${res.code}")
                                    lastError = MissingOrInvalidApiKeyException("Claude API Key rejected (HTTP ${res.code}).")
                                    moveToNextKey = true
                                    return@use
                                }
                                if (res.code in listOf(403, 404, 405, 408, 429, 503, 529, 500, 502, 504) ||
                                    isInsufficientBalanceOrQuota(res.code, err)
                                ) {
                                    lastError = IllegalStateException("Claude HTTP ${res.code}: ${extractApiMessage(err)}")
                                    if (retries == 0 && res.code !in listOf(402, 403, 404, 405, 429) && !isInsufficientBalanceOrQuota(res.code, err)) {
                                        shouldBackoff = true
                                    } else {
                                        ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "HTTP ${res.code}")
                                        moveToNextKey = true
                                    }
                                    return@use
                                }
                                ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "HTTP ${res.code}")
                                lastError = IllegalStateException("Claude error (${res.code}): ${extractApiMessage(err)}")
                                moveToNextKey = true
                                return@use
                            }
                            val body = res.body ?: throw IllegalStateException("Empty response from Claude.")
                            BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val line = reader.readLine() ?: break
                                    if (!line.startsWith("data:")) continue
                                    val dataJson = line.removePrefix("data:").trim()
                                    if (dataJson.isEmpty() || dataJson == "[DONE]") continue
                                    val obj = runCatching { JSONObject(dataJson) }.getOrNull() ?: continue
                                    if (obj.optString("type") == "content_block_delta") {
                                        val delta = obj.optJSONObject("delta")?.optString("text").orEmpty()
                                        if (delta.isNotEmpty()) {
                                            buffer.append(delta)
                                            emittedAny = true
                                            emit(buffer.toString())
                                        }
                                    }
                                }
                            }
                        }
                        if (emittedAny) {
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            return@flow
                        }
                        if (shouldDowngradeTokens) {
                            retries++
                            continue
                        }
                        if (shouldBackoff) {
                            retries++
                            delay(650L * retries)
                            continue
                        }
                        if (moveToNextKey) break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isTimeoutOrNetworkError(e)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Timeout/Network")
                        }
                        lastError = e
                        break
                    }
                }
            }
            throw lastError ?: IllegalStateException("Failed to stream response from Claude.")
        } else {
            // OpenAI / Grok / OpenRouter with SAFE max_tokens=4096 + automatic HTTP 402 downgrade + key rotation
            val messagesArray = JSONArray().put(
                JSONObject().put("role", "system").put("content", systemText)
            )
            historyMessages.takeLast(12).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    messagesArray.put(
                        JSONObject()
                            .put("role", if (msg.role == "MODEL") "assistant" else "user")
                            .put("content", msg.text)
                    )
                }
            }

            if (attachedImages.isEmpty()) {
                messagesArray.put(JSONObject().put("role", "user").put("content", prompt))
            } else {
                val contentParts = JSONArray()
                attachedImages.take(5).forEach { bmp ->
                    contentParts.put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,${encodeBitmapBase64(bmp)}"))
                    )
                }
                contentParts.put(JSONObject().put("type", "text").put("text", prompt))
                messagesArray.put(JSONObject().put("role", "user").put("content", contentParts))
            }

            var lastError: Exception? = null
            val targetChatModel = when {
                isAstraModel -> ByokSettings.EXPERIENTIAL_ASTRA_MODEL
                attachedImages.isNotEmpty() -> resolveVisionModelForProvider(provider, selectedModelId)
                else -> selectedModelId.trim().ifBlank { provider.defaultModel }
            }
            for (key in keys) {
                var tokenBudget = effectiveTokenBudget
                var activeModel = targetChatModel
                var retries = 0
                while (retries < 3) {
                    currentCoroutineContext().ensureActive()
                    val routeConfig = resolveChatRouteConfig(
                        provider = provider,
                        selectedModelId = activeModel,
                        customEndpoint = customEndpoint,
                        candidateKey = key
                    )
                    val resolvedBaseUrl = routeConfig.baseUrl
                    val resolvedBearer = routeConfig.bearerKey
                    val requestModelId = routeConfig.modelId
                    val payload = JSONObject()
                        .put("model", requestModelId)
                        .put("max_tokens", tokenBudget)
                        .put("stream", true)
                        .put("messages", messagesArray)
                        .toString()

                    val reqBuilder = Request.Builder()
                        .url("$resolvedBaseUrl/chat/completions")
                        .addHeader("Authorization", "Bearer $resolvedBearer")
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    if (provider == AiProvider.OPENROUTER && !routeConfig.isAstraRoute) {
                        reqBuilder.addHeader("HTTP-Referer", "https://firechat.ai")
                        reqBuilder.addHeader("X-Title", "Firechat ai")
                    }

                    var emittedAny = false
                    val buffer = StringBuilder()
                    var shouldDowngradeTokens = false
                    var shouldBackoff = false
                    var moveToNextKey = false

                    try {
                        attemptClient.newCall(reqBuilder.build()).execute().use { res ->
                            if (!res.isSuccessful) {
                                val err = res.body?.string().orEmpty()
                                val routeLabel = if (routeConfig.isAstraRoute) "Experiential Labs" else provider.displayName
                                if (res.code == 402) {
                                    lastError = IllegalStateException("$routeLabel credit/token limit (402): ${extractApiMessage(err)}")
                                    val exhausted = hasExhaustedBalanceMessage(err)
                                    val nextBudget = if (exhausted) null else parseAffordableMaxTokens(err, tokenBudget)
                                    if (!exhausted && nextBudget != null && retries == 0) {
                                        Log.w(TAG, "HTTP 402 from $routeLabel, stepping max_tokens $tokenBudget -> $nextBudget")
                                        tokenBudget = nextBudget
                                        shouldDowngradeTokens = true
                                    } else {
                                        ApiKeyPoolScheduler.markKeyCooldown(key, 90_000L, "HTTP 402 Balance")
                                        moveToNextKey = true
                                    }
                                    return@use
                                }
                                if (isApiKeyRejected(res.code, err)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "HTTP ${res.code}")
                                    lastError = MissingOrInvalidApiKeyException("$routeLabel API Key rejected (HTTP ${res.code}).")
                                    moveToNextKey = true
                                    return@use
                                }
                                if (res.code in listOf(403, 404, 405, 408, 429, 500, 502, 503, 504) ||
                                    isInsufficientBalanceOrQuota(res.code, err) ||
                                    (res.code == 400 && ("model" in err.lowercase() || "vision" in err.lowercase() || "image" in err.lowercase()))
                                ) {
                                    lastError = IllegalStateException("$routeLabel HTTP ${res.code}: ${extractApiMessage(err)}")
                                    if (!routeConfig.isAstraRoute && retries == 0 && res.code in listOf(400, 404, 405, 503) && activeModel != provider.defaultModel && attachedImages.isEmpty()) {
                                        activeModel = provider.defaultModel
                                        shouldDowngradeTokens = true
                                    } else if (retries == 0 && res.code !in listOf(400, 402, 403, 404, 405, 429) && !isInsufficientBalanceOrQuota(res.code, err)) {
                                        shouldBackoff = true
                                    } else {
                                        ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "HTTP ${res.code}")
                                        moveToNextKey = true
                                    }
                                    return@use
                                }
                                ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "HTTP ${res.code}")
                                lastError = IllegalStateException("$routeLabel error (${res.code}): ${extractApiMessage(err)}")
                                moveToNextKey = true
                                return@use
                            }
                            val body = res.body ?: throw IllegalStateException("Empty stream from ${provider.displayName}.")
                            val rawLines = StringBuilder()
                            BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val line = reader.readLine() ?: break
                                    if (!line.startsWith("data:")) {
                                        if (rawLines.length < 180_000) rawLines.append(line).append('\n')
                                        continue
                                    }
                                    val dataJson = line.removePrefix("data:").trim()
                                    if (dataJson.isEmpty() || dataJson == "[DONE]") continue
                                    val obj = runCatching { JSONObject(dataJson) }.getOrNull() ?: continue
                                    val choice = obj.optJSONArray("choices")?.optJSONObject(0)
                                    val deltaObj = choice?.optJSONObject("delta")
                                    val msgObj = choice?.optJSONObject("message")
                                    val delta = deltaObj?.optString("content").orEmpty()
                                        .ifEmpty { msgObj?.optString("content").orEmpty() }
                                    if (delta.isNotEmpty()) {
                                        buffer.append(delta)
                                        emittedAny = true
                                        emit(buffer.toString())
                                    } else {
                                        val toolCalls = deltaObj?.optJSONArray("tool_calls") ?: msgObj?.optJSONArray("tool_calls")
                                        if (toolCalls != null && toolCalls.length() > 0 && buffer.isEmpty()) {
                                            buffer.append(toolCalls.toString())
                                            emittedAny = true
                                            emit(buffer.toString())
                                        }
                                    }
                                }
                            }
                            if (!emittedAny && rawLines.isNotBlank()) {
                                val parsedObj = runCatching { JSONObject(rawLines.toString().trim()) }.getOrNull()
                                val firstChoiceMsg = parsedObj?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                                val msgText = firstChoiceMsg?.optString("content").orEmpty()
                                    .ifBlank { parsedObj?.optString("output_text").orEmpty() }
                                    .ifBlank { firstChoiceMsg?.optJSONArray("tool_calls")?.takeIf { it.length() > 0 }?.toString().orEmpty() }
                                if (msgText.isNotEmpty()) {
                                    buffer.append(msgText)
                                    emittedAny = true
                                    emit(buffer.toString())
                                }
                            }
                        }
                        if (emittedAny) {
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            return@flow
                        }
                        if (shouldDowngradeTokens) {
                            retries++
                            continue
                        }
                        if (shouldBackoff) {
                            retries++
                            delay(650L * retries)
                            continue
                        }
                        if (moveToNextKey) break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (emittedAny && buffer.isNotBlank()) {
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            return@flow
                        }
                        if (isTimeoutOrNetworkError(e)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Timeout/Network")
                        }
                        lastError = e
                        break
                    }
                }
            }
            throw lastError ?: IllegalStateException("Failed to stream response from ${provider.displayName}.")
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateOrEditImage(
        apiKey: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16
    ): Bitmap = generateOrEditImagesWithPool(
        apiKeys = listOf(apiKey),
        prompt = prompt,
        sourceImages = listOfNotNull(sourceImage),
        aspectRatio = aspectRatio
    )

    private fun containsMyanmarScript(text: String): Boolean =
        text.any { ch ->
            ch in '\u1000'..'\u109F' || ch in '\uAA60'..'\uAA7F' || ch in '\uA9E0'..'\uA9FF'
        }

    private fun buildHeuristicEnglishVisualFallback(rawPrompt: String, sourceCount: Int): String {
        val hints = mutableListOf<String>()
        if ("ဖက်" in rawPrompt) hints.add("hugging each other warmly in a natural affectionate embrace")
        if ("နမ်း" in rawPrompt) hints.add("gently kissing")
        if ("လက်တွဲ" in rawPrompt || "လက်ကိုင်" in rawPrompt) hints.add("holding hands naturally")
        if ("ပြုံး" in rawPrompt || "ရယ်" in rawPrompt) hints.add("smiling warmly and naturally")
        if ("ဝတ်စုံ" in rawPrompt || "အင်္ကျီ" in rawPrompt) hints.add("wearing the requested outfit seamlessly")
        if ("နောက်ခံ" in rawPrompt) hints.add("replacing or blending the background cleanly")
        if ("ဖျက်" in rawPrompt || "ဖယ်" in rawPrompt) hints.add("cleanly removing the specified object or background")
        if ("လှ" in rawPrompt || "ချော" in rawPrompt) hints.add("natural flattering studio beauty portrait enhancement")
        if ("တွဲ" in rawPrompt || "ပေါင်း" in rawPrompt || sourceCount > 1) {
            hints.add("combining all attached subjects into one cohesive photorealistic frame")
        }
        val hintSummary = hints.distinct().joinToString(", ")
        return if (hintSummary.isNotBlank()) {
            "$hintSummary. Original user request: $rawPrompt"
        } else {
            rawPrompt
        }
    }

    private fun isAdOrDesignWithBurmeseText(rawPrompt: String, designEditMode: Boolean): Boolean {
        if (!containsMyanmarScript(rawPrompt)) return false
        if (designEditMode) return true
        val l = rawPrompt.lowercase()
        val keywords = listOf(
            "ad", "ads", "promo", "poster", "banner", "flyer", "campaign", "typography",
            "headline", "tagline", "card", "menu", "sale", "discount", "brochure",
            "ကြော်ငြာ", "ပိုစတာ", "ဘန်နာ", "စာသား", "ဆိုင်းဘုတ်", "လိုဂို", "ဒီဇိုင်း"
        )
        return keywords.any { it in l }
    }

    private suspend fun translateBurmeseVisualPromptToEnglish(
        keys: List<String>,
        fallbackSettings: ByokSettings?,
        rawPrompt: String,
        sourceCount: Int,
        designEditMode: Boolean,
        onProgressStatus: suspend (String) -> Unit
    ): String {
        if (!containsMyanmarScript(rawPrompt)) return rawPrompt
        val preserveBurmeseAdText = isAdOrDesignWithBurmeseText(rawPrompt, designEditMode)
        onProgressStatus(
            if (preserveBurmeseAdText) "Preparing Burmese design layout & headline..."
            else "Translating Burmese prompt to English..."
        )

        val sysHint = if (preserveBurmeseAdText) {
            "The user wants an advertisement, poster, banner, or graphic design containing Burmese (Myanmar Unicode) text. Translate the visual layout, product/scene, colors, lighting, and typography placement into vivid English, AND keep any exact Burmese headline/brand/CTA text in double quotes verbatim (never garble or transliterate the Burmese script). Keep on-image Burmese copy concise (1-6 words max per line) so it renders cleanly."
        } else if (sourceCount > 1) {
            "The user attached $sourceCount reference photos. Translate the Burmese image-editing command into one clear, natural English image-editing instruction that explicitly preserves the exact faces, skin tones, hair, and likeness of the subjects from all attached photos (Photo 1, Photo 2, etc.) and describes the requested pose, interaction, outfit, or scene accurately."
        } else if (sourceCount == 1) {
            if (designEditMode) {
                "The user attached a design/logo image. Translate the Burmese instruction into one crisp English graphic design editing instruction preserving core brand geometry and clean edges."
            } else {
                "The user attached 1 reference photo. Translate the Burmese edit request into one clear English photo-editing instruction preserving the subject's exact facial identity and likeness."
            }
        } else {
            "Translate and expand the Burmese visual prompt into one vivid, accurate English image-generation prompt."
        }

        val translationPrompt = """
            $sysHint
            Example: "ဖက်နေတဲ့ပုံလုပ်" with 2 photos -> "Create a natural, photorealistic photo combining the person from Photo 1 and the person from Photo 2 hugging each other in a warm, natural embrace while strictly preserving both people's exact facial features, skin tones, hairstyles, and proportions."
            Output ONLY the concise visual prompt (1-3 sentences, no markdown explanation).

            Burmese request: $rawPrompt
        """.trimIndent()

        // Try direct Gemini flash-lite keys first so translation never burns image quota
        val translateClient = clientForAttempt(12L, 10L)
        val translateGeminiBase = fallbackSettings?.endpointFor(AiProvider.GEMINI)
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.trimEnd('/')
            ?: GEMINI_BASE
        val candidateKeys = ApiKeyPoolScheduler.prioritizeKeys(
            (fallbackSettings?.allGeminiKeys().orEmpty() + keys).distinct()
        )
        for (key in candidateKeys.take(4)) {
            var skipKey = false
            for (textModel in listOf("gemini-2.5-flash-lite", "gemini-2.5-flash")) {
                if (skipKey) break
                val translated = runCatching {
                    val body = JSONObject()
                        .put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", translationPrompt))
                                )
                            )
                        )
                        .put(
                            "generationConfig",
                            JSONObject()
                                .put("temperature", 0.2)
                                .put("maxOutputTokens", 260)
                        )
                        .toString()
                    val req = Request.Builder()
                        .url("$translateGeminiBase/models/$textModel:generateContent")
                        .addHeader("x-goog-api-key", key.trim())
                        .post(body.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    translateClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) {
                            if (res.code in listOf(401, 402, 403, 408, 429, 504)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "Translate HTTP ${res.code}")
                                skipKey = true
                            }
                            return@use null
                        }
                        extractTextFromCandidate(JSONObject(res.body?.string().orEmpty()))
                            .trim()
                            .removeSurrounding("\"")
                            .takeIf { it.isNotBlank() && (preserveBurmeseAdText || !containsMyanmarScript(it)) }
                    }
                }.onFailure { err ->
                    if (isTimeoutOrNetworkError(err)) {
                        ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Translate Timeout")
                        skipKey = true
                    }
                }.getOrNull()
                if (!translated.isNullOrBlank()) {
                    Log.d(TAG, "Translated Burmese visual prompt (${translated.length} chars)")
                    return translated
                }
            }
        }

        if (fallbackSettings != null && fallbackSettings.fallbackProviderCandidates().isNotEmpty()) {
            val viaPool = runCatching {
                completeCombinedPoolText(
                    settings = fallbackSettings,
                    prompt = translationPrompt,
                    chatTierMode = ChatTierMode.LOW_CHAT
                ).trim().removeSurrounding("\"")
            }.getOrNull()
            if (!viaPool.isNullOrBlank() && (preserveBurmeseAdText || !containsMyanmarScript(viaPool))) {
                return viaPool
            }
        }

        return buildHeuristicEnglishVisualFallback(rawPrompt, sourceCount)
    }

    suspend fun generateOrEditImagesWithPool(
        apiKeys: List<String>,
        prompt: String,
        sourceImages: List<Bitmap> = emptyList(),
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        isDesignAsset: Boolean = false,
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): Bitmap = generateOrEditImagesDetailed(
        apiKeys = apiKeys,
        prompt = prompt,
        sourceImages = sourceImages,
        aspectRatio = aspectRatio,
        isDesignAsset = isDesignAsset,
        fallbackSettings = fallbackSettings,
        onProgressStatus = onProgressStatus
    ).bitmap

    private fun resolveNanoBananaImageSize(prompt: String): String {
        val lower = prompt.lowercase()
        return when {
            Regex("""\b(0\.5k|512px|512\s*px)\b""").containsMatchIn(lower) -> "512px"
            Regex("""\b8k\b""").containsMatchIn(lower) -> "8K"
            Regex("""\b4k\b""").containsMatchIn(lower) -> "4K"
            Regex("""\b2k\b""").containsMatchIn(lower) -> "2K"
            else -> "1K"
        }
    }

    private fun resolveThinkingLevelFromPrompt(prompt: String, tierMode: ChatTierMode): String? {
        val lower = prompt.lowercase()
        return when {
            "thinking high" in lower || "high thinking" in lower || "deep detail" in lower -> "HIGH"
            "thinking medium" in lower || "medium thinking" in lower -> "MEDIUM"
            "thinking minimal" in lower || "minimal thinking" in lower || "fast render" in lower -> "MINIMAL"
            tierMode == ChatTierMode.LOW_CHAT -> "MINIMAL"
            else -> null
        }
    }

    private fun shouldUseGoogleSearchGrounding(prompt: String, hasSources: Boolean): Boolean {
        if (hasSources) return false
        val lower = prompt.lowercase()
        val keywords = listOf(
            "current ", "today", "latest ", "real-world", "real world", "weather", "news",
            "stock ", "map of", "infographic", "accurate ", "landmark", "stadium", "skyline",
            "search ", "grounded", "fact ", "2025", "2026"
        )
        return keywords.any { it in lower }
    }

    private fun extractGroundingCitations(root: JSONObject): Pair<List<WebLinkCardInfo>, List<String>> {
        val grounding = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("groundingMetadata")
            ?: return emptyList<WebLinkCardInfo>() to emptyList()
        val queriesArr = grounding.optJSONArray("webSearchQueries")
        val queries = buildList {
            if (queriesArr != null) {
                for (i in 0 until queriesArr.length()) {
                    val q = queriesArr.optString(i).trim()
                    if (q.isNotBlank()) add(q)
                }
            }
        }
        val chunks = grounding.optJSONArray("groundingChunks") ?: JSONArray()
        val links = buildList {
            val seen = mutableSetOf<String>()
            for (i in 0 until chunks.length()) {
                val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                val url = web.optString("uri").trim()
                if (!url.startsWith("http", ignoreCase = true) || !seen.add(url)) continue
                val domain = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
                val title = web.optString("title").trim().ifBlank { domain.ifBlank { "Source ${size + 1}" } }
                add(WebLinkCardInfo(url = url, title = title, domain = domain))
            }
        }
        return links to queries
    }

    private fun discoverValidatedNanoBananaModels(
        geminiEndpointBase: String,
        apiKey: String,
        preferredAdminModel: String?
    ): Triple<Int, List<String>, List<String>> {
        return runCatching {
            val req = Request.Builder()
                .url("$geminiEndpointBase/models?pageSize=100")
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()
            clientForAttempt(12L, 12L).newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@runCatching Triple(res.code, emptyList<String>(), emptyList<String>())
                }
                val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("models") ?: JSONArray()
                val nanoModels = mutableListOf<String>()
                val imagenModels = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("name").removePrefix("models/").trim()
                    val lower = id.lowercase()
                    if (lower.startsWith("imagen-3.0") || "imagen-3.0" in lower || ByokSettings.isDeprecatedModel(id)) {
                        continue
                    }
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    val methodList = (0 until methods.length()).map { methods.optString(it) }
                    if ("nano-banana" in lower || ("gemini-" in lower && "image" in lower)) {
                        if (methodList.any { it.equals("generateContent", ignoreCase = true) }) {
                            nanoModels.add(id)
                        }
                    } else if (lower.startsWith("imagen-4")) {
                        if (methodList.any { it.equals("predict", ignoreCase = true) }) {
                            imagenModels.add(id)
                        }
                    }
                }
                val priority = buildList {
                    preferredAdminModel
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() && !it.startsWith("imagen-3.0", ignoreCase = true) }
                        ?.let { add(it) }
                    addAll(
                        listOf(
                            "gemini-nano-banana-3",
                            "gemini-nano-banana-2.1",
                            "gemini-3.1-flash-image",
                            "gemini-3.1-flash-lite-image",
                            "gemini-3-pro-image",
                            "gemini-2.5-flash-image"
                        )
                    )
                }.distinct()
                val sortedNano = nanoModels.distinct().sortedWith(
                    compareBy<String>(
                        { m -> val idx = priority.indexOfFirst { p -> m.equals(p, ignoreCase = true) }; if (idx >= 0) idx else 100 },
                        { it }
                    )
                )
                Triple(res.code, sortedNano, imagenModels.distinct())
            }
        }.getOrDefault(Triple(0, emptyList(), emptyList()))
    }

    suspend fun generateOrEditImagesDetailed(
        apiKeys: List<String>,
        prompt: String,
        sourceImages: List<Bitmap> = emptyList(),
        sourceVideoFrames: List<Bitmap> = emptyList(),
        historyMessages: List<ChatMessage> = emptyList(),
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        isDesignAsset: Boolean = false,
        previousInteractionId: String = "",
        transparentBackground: Boolean = false,
        requestTimeoutSec: Long = 55L,
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedImageOutcome = withContext(Dispatchers.IO) {
        val geminiImageBase = fallbackSettings?.endpointFor(AiProvider.GEMINI_NANO_BANANA)
            ?.takeIf { it != AiProvider.GEMINI_NANO_BANANA.baseUrl }
            ?: fallbackSettings?.endpointFor(AiProvider.GEMINI)
            ?: GEMINI_BASE
        val targetsGoogleImageEndpoint = geminiImageBase.contains("googleapis.com", ignoreCase = true)
        val mergedRawKeys = (apiKeys + fallbackSettings?.allGeminiImageKeys().orEmpty())
            .filter { !targetsGoogleImageEndpoint || ByokSettings.isGeminiCompatibleKey(it) }
            .distinct()
        val keys = ApiKeyPoolScheduler.prioritizeKeys(mergedRawKeys)
        val hasCrossProviderImage = fallbackSettings != null && (
            fallbackSettings.activeKeysFor(AiProvider.FAL_AI).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.KIE_AI).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.OPENAI).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.SEEDREAM_ARK).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.NANO_BANANA).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.PIAPI_MINIMAX).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.OPENROUTER).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.KILO).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.GROK).isNotEmpty() ||
                fallbackSettings.activeKeysFor(AiProvider.ATLASCLOUD).isNotEmpty()
            )
        if (keys.isEmpty() && !hasCrossProviderImage) {
            throw MissingOrInvalidApiKeyException(
                "No active image generation or editing keys are configured in Admin Control."
            )
        }

        val safeCallSec = requestTimeoutSec.coerceIn(36L, 180L)
        val safeReadSec = (safeCallSec - 4L).coerceAtLeast(32L)
        val imageAttemptClient = clientForAttempt(safeCallSec, safeReadSec)
        val resolvedRatio = AspectRatioOption.resolveFromPromptOrDefault(prompt, aspectRatio)
        val resolvedSize = resolveNanoBananaImageSize(prompt)
        val wantsTransparent = transparentBackground || Regex(
            """\b(transparent(\s+background)?|no\s+background|alpha\s+channel|cutout|die[- ]?cut\s+sticker|png\s+cutout|isolated\s+on\s+transparent)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(prompt)
        val requestedThinkingLevel = resolveThinkingLevelFromPrompt(
            prompt,
            fallbackSettings?.chatTierMode ?: ChatTierMode.PRO_CHAT
        )
        val aspectHint = "Output composition aspect ratio: $resolvedRatio."
        val designEditMode = isDesignAsset ||
            prompt.contains("[PRO STUDIO CAPABILITY: AI Logo", ignoreCase = true) ||
            prompt.contains("[PRO STUDIO CAPABILITY: Graphic", ignoreCase = true) ||
            prompt.contains("[BURMESE AD & DESIGN", ignoreCase = true)

        val clippedSources = sourceImages.take(14)
        val clippedVideoFrames = sourceVideoFrames.take(3)
        val effectivePrompt = translateBurmeseVisualPromptToEnglish(
            keys = keys,
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = clippedSources.size + clippedVideoFrames.size,
            designEditMode = designEditMode,
            onProgressStatus = onProgressStatus
        )
        val hasBurmeseRenderTarget = containsMyanmarScript(prompt) && (designEditMode || isAdOrDesignWithBurmeseText(prompt, designEditMode))
        val burmeseTypographyNote = if (hasBurmeseRenderTarget) {
            " MYANMAR TEXT ACCURACY: Render any quoted Burmese/Myanmar Unicode text crisply, accurately, and centered/aligned with clean modern Burmese display typography—never garble, overlap, or split Myanmar vowel marks."
        } else ""

        val finalInstruction = when {
            clippedSources.isNotEmpty() -> if (designEditMode) {
                buildString {
                    append("DESIGN & LOGO ITERATION INSTRUCTIONS: Use the attached design image as the visual foundation. ")
                    append("Preserve the core symbol geometry, brand balance, and crisp graphic identity unless asked to redesign it. ")
                    append("Apply ONLY the requested refinements accurately: \"$effectivePrompt\". ")
                    append("Render razor-sharp vector-clean edges, balanced negative space, crisp typography (when text is requested), and clean contrast. ")
                    append(burmeseTypographyNote)
                    append(" ")
                    append(aspectHint)
                }
            } else {
                buildString {
                    if (clippedSources.size > 1) {
                        append("MULTI-PHOTO COMPOSITING & EDITING INSTRUCTIONS: Reference all ${clippedSources.size} attached photos faithfully. ")
                        append("Strictly preserve the exact facial identity, eyes, nose, mouth, skin tone, hairstyle, age, and proportions of the person/subject in Photo 1 and Photo 2 (or apply Photo 2+ as outfit/style/scene reference as requested). ")
                    } else {
                        append("PHOTO EDITING INSTRUCTIONS: Strictly preserve the exact facial identity, bone structure, eyes, nose, mouth, skin tone, expression, age, and body proportions of the person or primary subject in Photo 1. ")
                    }
                    append("Apply ONLY the requested composition/edit accurately: \"$effectivePrompt\". ")
                    append("Maintain natural photorealistic lighting, realistic anatomy, cohesive color temperature, and seamless shadows.")
                    append(burmeseTypographyNote)
                    append(" ")
                    append(aspectHint)
                }
            }
            clippedVideoFrames.isNotEmpty() -> buildString {
                append("VIDEO-TO-IMAGE VISUAL CREATION: Reference these ${clippedVideoFrames.size} keyframes extracted from the user's attached video. ")
                append("Preserve characters, wardrobe, atmosphere, and key action while rendering the requested still/poster/artwork: \"$effectivePrompt\". ")
                append(burmeseTypographyNote)
                append(" ")
                append(aspectHint)
            }
            else -> "$effectivePrompt$burmeseTypographyNote\n$aspectHint"
        }

        val providerErrors = mutableListOf<String>()
        var lastError: Exception? = null
        val rejectedKeys = mutableSetOf<String>()
        val exhaustedKeyModels = mutableSetOf<String>()
        var saw429Quota = false
        var last429Detail = ""

        fun recordProviderFailure(providerName: String, err: Throwable) {
            val e = err as? Exception ?: IllegalStateException(err.message ?: "Provider error")
            lastError = e
            val clean = SecretRedactor.sanitize(e.message ?: "Failed")
            if (clean.isNotBlank()) {
                providerErrors.add("$providerName: $clean")
            }
        }

        val fallbackRatioOption = AspectRatioOption.fromLabel(resolvedRatio)
        val nonVideoSourcesHint = clippedSources.ifEmpty { clippedVideoFrames }
        val attemptedImageProviders = mutableSetOf<AiProvider>()

        suspend fun tryOpenRouterStandaloneOrFallback(statusLabel: String): GeneratedImageOutcome? {
            if (!attemptedImageProviders.add(AiProvider.OPENROUTER)) return null
            val openRouterKeys = fallbackSettings?.prioritizedImageKeysFor(AiProvider.OPENROUTER)
                ?: emptyList()
            if (openRouterKeys.isEmpty()) return null
            onProgressStatus(statusLabel)
            val orEndpoint = fallbackSettings?.endpointFor(AiProvider.OPENROUTER) ?: AiProvider.OPENROUTER.baseUrl
            val configuredOrModel = fallbackSettings?.activeModelFor(AiProvider.OPENROUTER)
                ?.trim()
                ?.takeIf { m ->
                    m.isNotBlank() &&
                        !ByokSettings.isDeprecatedModel(m) &&
                        !ByokSettings.isRestrictedOpenRouterImageDefault(m) &&
                        !m.equals("openai/gpt-image-1", ignoreCase = true) &&
                        ("image" in m.lowercase() || "banana" in m.lowercase() || "flux" in m.lowercase())
                }
            val orModels = buildList {
                if (configuredOrModel != null) add(configuredOrModel)
                add("google/gemini-nano-banana-3")
            }.distinct()
            for (orKey in openRouterKeys) {
                for (orModel in orModels) {
                    var keyExhaustedOrRejected = false
                    val bmp = runCatching {
                        attemptOpenRouterCompatibleImage(
                            client = imageAttemptClient,
                            baseUrl = orEndpoint,
                            apiKey = orKey,
                            modelId = orModel,
                            instruction = finalInstruction,
                            sourceImages = nonVideoSourcesHint,
                            isOpenRouter = true,
                            aspectRatio = fallbackRatioOption
                        )
                    }.onFailure { err ->
                        val lower = err.message.orEmpty().lowercase()
                        if ("401" in lower || "402" in lower || "403" in lower || "insufficient" in lower || "balance" in lower || "at least $1.00" in lower) {
                            keyExhaustedOrRejected = true
                        }
                        recordProviderFailure("OpenRouter ($orModel)", err)
                    }.getOrNull()
                    if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                        ApiKeyPoolScheduler.recordKeySuccess(orKey)
                        return GeneratedImageOutcome(bmp, orModel)
                    }
                    if (keyExhaustedOrRejected) break
                }
            }
            return null
        }

        suspend fun tryKieAiImagePool(statusLabel: String): GeneratedImageOutcome? {
            if (!attemptedImageProviders.add(AiProvider.KIE_AI)) return null
            val kieKeys = fallbackSettings?.prioritizedImageKeysFor(AiProvider.KIE_AI).orEmpty()
            if (kieKeys.isEmpty()) return null
            onProgressStatus(statusLabel)
            val kieEndpoint = fallbackSettings?.endpointFor(AiProvider.KIE_AI) ?: AiProvider.KIE_AI.baseUrl
            for (kKey in kieKeys) {
                val bmp = runCatching {
                    attemptKieAiImage(
                        client = imageAttemptClient,
                        baseUrl = kieEndpoint,
                        apiKey = kKey,
                        prompt = effectivePrompt,
                        sourceImages = nonVideoSourcesHint,
                        aspectRatio = fallbackRatioOption,
                        resolution = resolvedSize
                    )
                }.onFailure { recordProviderFailure("Kie AI", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(kKey)
                    return GeneratedImageOutcome(bmp, "kling-4-0/image (Kie AI)")
                }
            }
            return null
        }

        suspend fun tryFalImagePool(statusLabel: String): GeneratedImageOutcome? {
            if (!attemptedImageProviders.add(AiProvider.FAL_AI)) return null
            val falKeys = fallbackSettings?.prioritizedImageKeysFor(AiProvider.FAL_AI).orEmpty()
            if (falKeys.isEmpty()) return null
            onProgressStatus(statusLabel)
            val falEndpoint = fallbackSettings?.endpointFor(AiProvider.FAL_AI) ?: AiProvider.FAL_AI.baseUrl
            for (fKey in falKeys) {
                val bmp = runCatching {
                    attemptFalImage(
                        client = imageAttemptClient,
                        baseUrl = falEndpoint,
                        apiKey = fKey,
                        prompt = effectivePrompt,
                        sourceImages = nonVideoSourcesHint
                    )
                }.onFailure { recordProviderFailure("fal.ai", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(fKey)
                    return GeneratedImageOutcome(bmp, "fal.ai Flux")
                }
            }
            return null
        }

        suspend fun tryOpenAiImagePool(statusLabel: String): GeneratedImageOutcome? {
            if (!attemptedImageProviders.add(AiProvider.OPENAI)) return null
            val openAiKeys = fallbackSettings?.prioritizedImageKeysFor(AiProvider.OPENAI).orEmpty()
            if (openAiKeys.isEmpty()) return null
            onProgressStatus(statusLabel)
            val oaEndpoint = fallbackSettings?.endpointFor(AiProvider.OPENAI) ?: AiProvider.OPENAI.baseUrl
            for (oaKey in openAiKeys) {
                val bmp = runCatching {
                    attemptOpenAiImage(
                        client = imageAttemptClient,
                        baseUrl = oaEndpoint,
                        apiKey = oaKey,
                        prompt = finalInstruction,
                        sourceImages = nonVideoSourcesHint,
                        aspectRatio = fallbackRatioOption
                    )
                }.onFailure { recordProviderFailure("OpenAI", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(oaKey)
                    return GeneratedImageOutcome(bmp, "OpenAI Image")
                }
            }
            return null
        }

        suspend fun trySeedreamImagePool(statusLabel: String): GeneratedImageOutcome? {
            if (!attemptedImageProviders.add(AiProvider.SEEDREAM_ARK)) return null
            val seedreamKeys = fallbackSettings?.prioritizedImageKeysFor(AiProvider.SEEDREAM_ARK).orEmpty()
            if (seedreamKeys.isEmpty()) return null
            onProgressStatus(statusLabel)
            val arkEndpoint = fallbackSettings?.endpointFor(AiProvider.SEEDREAM_ARK) ?: AiProvider.SEEDREAM_ARK.baseUrl
            val arkModel = fallbackSettings?.activeModelFor(AiProvider.SEEDREAM_ARK)
                ?.takeUnless { "seedance" in it.lowercase() }
                ?: AiProvider.SEEDREAM_ARK.defaultModel
            for (sdKey in seedreamKeys) {
                val bmp = runCatching {
                    attemptSeedreamArkImage(
                        client = imageAttemptClient,
                        baseUrl = arkEndpoint,
                        apiKey = sdKey,
                        modelId = arkModel,
                        prompt = finalInstruction,
                        sourceImages = nonVideoSourcesHint,
                        aspectRatio = fallbackRatioOption
                    )
                }.onFailure { recordProviderFailure("Seedream 4.5", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(sdKey)
                    return GeneratedImageOutcome(bmp, arkModel)
                }
            }
            return null
        }

        val preferredImgProvider = fallbackSettings?.sharedAdminConfig?.preferredImageProvider
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { AiProvider.fromRaw(it) }

        if (preferredImgProvider != null && preferredImgProvider !in setOf(AiProvider.GEMINI, AiProvider.GEMINI_NANO_BANANA)) {
            when (preferredImgProvider) {
                AiProvider.KIE_AI -> tryKieAiImagePool("Generating with Primary Image (Kie AI · kling-4-0/image)...")?.let { return@withContext it }
                AiProvider.OPENROUTER -> tryOpenRouterStandaloneOrFallback("Generating with Primary Image (OpenRouter)...")?.let { return@withContext it }
                AiProvider.FAL_AI -> tryFalImagePool("Generating with Primary Image (fal.ai Flux)...")?.let { return@withContext it }
                AiProvider.OPENAI -> tryOpenAiImagePool("Generating with Primary Image (ChatGPT)...")?.let { return@withContext it }
                AiProvider.SEEDREAM_ARK -> trySeedreamImagePool("Generating with Primary Image (Seedream 4.5)...")?.let { return@withContext it }
                else -> Unit
            }
        }

        if (fallbackSettings?.activeProvider == AiProvider.OPENROUTER && AiProvider.OPENROUTER !in attemptedImageProviders) {
            tryOpenRouterStandaloneOrFallback(
                if (clippedSources.isNotEmpty()) "Editing image with OpenRouter..." else "Generating image with OpenRouter..."
            )?.let { return@withContext it }
        }

        // Priority Phase 1: Gemini Nano Banana Native Engine (primary generator & editor)
        if (keys.isNotEmpty()) {
            onProgressStatus("Generating with Gemini Nano Banana...")
            val geminiEndpointBase = fallbackSettings?.endpointFor(AiProvider.GEMINI_NANO_BANANA)
                ?.takeIf { it != AiProvider.GEMINI_NANO_BANANA.baseUrl }
                ?: fallbackSettings?.endpointFor(AiProvider.GEMINI)
                ?: GEMINI_BASE
            val preferredNanoModel = fallbackSettings?.activeModelFor(AiProvider.GEMINI_NANO_BANANA)
                ?.takeIf { "gemini" in it.lowercase() || "nano-banana" in it.lowercase() }
                ?: fallbackSettings?.activeModelFor(AiProvider.NANO_BANANA)
                    ?.takeIf { "gemini" in it.lowercase() || "nano-banana" in it.lowercase() }
            val enableGrounding = shouldUseGoogleSearchGrounding(
                prompt = prompt,
                hasSources = clippedSources.isNotEmpty() || clippedVideoFrames.isNotEmpty()
            )

            fun buildNanoBananaPayload(
                modelId: String,
                includeImageConfig: Boolean,
                includeThinkingConfig: Boolean,
                includeSearchTool: Boolean
            ): String {
                val contentsArr = JSONArray()
                // Multi-turn image context history (text-only continuity to keep payload compact & reliable)
                historyMessages
                    .filter { it.attachmentType != "ERROR" && it.text.isNotBlank() }
                    .takeLast(4)
                    .forEach { msg ->
                        val turnRole = if (msg.role == "USER") "user" else "model"
                        contentsArr.put(
                            JSONObject()
                                .put("role", turnRole)
                                .put("parts", JSONArray().put(JSONObject().put("text", msg.text.take(360))))
                        )
                    }

                val currentParts = JSONArray()
                clippedSources.forEach { img -> currentParts.put(encodeBitmapPart(img)) }
                clippedVideoFrames.forEach { frame -> currentParts.put(encodeBitmapPart(frame)) }
                currentParts.put(JSONObject().put("text", finalInstruction))
                contentsArr.put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", currentParts)
                )

                // CRITICAL: NEVER send maxOutputTokens on Nano Banana image requests
                val genConfig = JSONObject()
                    .put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))

                if (includeImageConfig) {
                    val imgCfg = JSONObject().put("aspectRatio", resolvedRatio)
                    val supportsExtendedSize = "3.1" in modelId || "3-pro" in modelId || "2.1" in modelId
                    if (supportsExtendedSize) {
                        val safeSize = if (resolvedSize == "512px" && "3.1-flash" !in modelId) "1K" else resolvedSize
                        imgCfg.put("imageSize", safeSize)
                    }
                    genConfig.put("imageConfig", imgCfg)
                }
                if (includeThinkingConfig && requestedThinkingLevel != null &&
                    ("3.1" in modelId || "3-pro" in modelId || "2.1" in modelId)
                ) {
                    genConfig.put("thinkingConfig", JSONObject().put("thinkingLevel", requestedThinkingLevel))
                }

                val root = JSONObject()
                    .put("contents", contentsArr)
                    .put("generationConfig", genConfig)
                if (includeSearchTool) {
                    root.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                return root.toString()
            }

            suspend fun attemptNanoBananaModel(
                keyIndex: Int,
                cleanKey: String,
                modelId: String
            ): GeneratedImageOutcome? {
                val variants = listOf(
                    Triple(true, true, enableGrounding),
                    Triple(true, false, false),
                    Triple(false, false, false)
                )
                for ((useImgCfg, useThinking, useSearch) in variants) {
                    currentCoroutineContext().ensureActive()
                    val bodyStr = buildNanoBananaPayload(modelId, useImgCfg, useThinking, useSearch)
                    val req = Request.Builder()
                        .url("$geminiEndpointBase/models/$modelId:generateContent")
                        .addHeader("x-goog-api-key", cleanKey)
                        .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    var retryNextVariant = false
                    try {
                        imageAttemptClient.newCall(req).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                if (res.code == 400 && (useImgCfg || useThinking || useSearch) && !isApiKeyRejected(res.code, raw)) {
                                    retryNextVariant = true
                                    return@use
                                }
                                if (isApiKeyRejected(res.code, raw)) {
                                    rejectedKeys.add(cleanKey)
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "HTTP ${res.code}")
                                    recordProviderFailure(
                                        "Nano Banana",
                                        MissingOrInvalidApiKeyException("Gemini Key #${keyIndex + 1} rejected (HTTP ${res.code}).")
                                    )
                                    return null
                                }
                                if (res.code == 429 || isInsufficientBalanceOrQuota(res.code, raw)) {
                                    saw429Quota = true
                                    val detail = SecretRedactor.sanitize(extractApiMessage(raw)).ifBlank { "HTTP ${res.code} quota limit reached" }
                                    last429Detail = "$modelId: $detail"
                                    exhaustedKeyModels.add("$cleanKey::$modelId")
                                    recordProviderFailure(
                                        "Nano Banana",
                                        Quota429ImageException("$modelId HTTP ${res.code}: $detail")
                                    )
                                    return null
                                }
                                if (res.code == 503 || res.code == 504 || res.code == 502) {
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 25_000L, "HTTP ${res.code}")
                                }
                                exhaustedKeyModels.add("$cleanKey::$modelId")
                                recordProviderFailure(
                                    "Nano Banana",
                                    IllegalStateException("$modelId HTTP ${res.code}: ${extractApiMessage(raw)}")
                                )
                                return null
                            }
                            val root = JSONObject(raw)
                            val bmp = extractImageFromResponse(root)
                            if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                                ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                                val respText = extractTextFromCandidate(root)
                                val (links, queries) = extractGroundingCitations(root)
                                return GeneratedImageOutcome(
                                    bitmap = bmp,
                                    modelUsed = modelId,
                                    responseText = respText,
                                    groundedLinks = links,
                                    searchQueries = queries
                                )
                            }
                            recordProviderFailure(
                                "Nano Banana",
                                IllegalStateException("$modelId returned text instead of verified image bytes.")
                            )
                            return null
                        }
                    } catch (ioe: IOException) {
                        if (isTimeoutOrNetworkError(ioe)) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 25_000L, "Timeout")
                            exhaustedKeyModels.add("$cleanKey::$modelId")
                            throw ioe
                        }
                        throw ioe
                    }
                    if (!retryNextVariant) break
                }
                return null
            }

            suspend fun attemptImagen4Predict(cleanKey: String, imagenModelId: String): GeneratedImageOutcome? {
                if (clippedSources.isNotEmpty() || clippedVideoFrames.isNotEmpty()) return null
                currentCoroutineContext().ensureActive()
                val imagenRatio = when (resolvedRatio) {
                    "16:9", "1:1", "9:16", "3:4" -> resolvedRatio
                    "5:4", "4:1", "8:1" -> "16:9"
                    else -> "3:4"
                }
                val predictBody = JSONObject()
                    .put("instances", JSONArray().put(JSONObject().put("prompt", effectivePrompt)))
                    .put(
                        "parameters",
                        JSONObject()
                            .put("sampleCount", 1)
                            .put("aspectRatio", imagenRatio)
                    )
                    .toString()
                val req = Request.Builder()
                    .url("$geminiEndpointBase/models/$imagenModelId:predict")
                    .addHeader("x-goog-api-key", cleanKey)
                    .post(predictBody.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                imageAttemptClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        if (isApiKeyRejected(res.code, raw)) {
                            rejectedKeys.add(cleanKey)
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "Imagen HTTP ${res.code}")
                            recordProviderFailure(
                                "Imagen 4",
                                MissingOrInvalidApiKeyException("Gemini Key rejected for $imagenModelId (HTTP ${res.code}).")
                            )
                        } else if (res.code == 429 || isInsufficientBalanceOrQuota(res.code, raw)) {
                            saw429Quota = true
                            val detail = SecretRedactor.sanitize(extractApiMessage(raw)).ifBlank { "HTTP ${res.code} quota limit reached" }
                            last429Detail = "$imagenModelId: $detail"
                            exhaustedKeyModels.add("$cleanKey::$imagenModelId")
                            recordProviderFailure(
                                "Imagen 4",
                                Quota429ImageException("$imagenModelId HTTP ${res.code}: $detail")
                            )
                        } else {
                            exhaustedKeyModels.add("$cleanKey::$imagenModelId")
                            recordProviderFailure(
                                "Imagen 4",
                                IllegalStateException("$imagenModelId HTTP ${res.code}: ${extractApiMessage(raw)}")
                            )
                        }
                        return null
                    }
                    val preds = JSONObject(raw).optJSONArray("predictions") ?: return null
                    val b64 = preds.optJSONObject(0)?.optString("bytesBase64Encoded").orEmpty()
                    if (b64.isNotBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                            ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                            return GeneratedImageOutcome(bitmap = bmp, modelUsed = imagenModelId)
                        }
                    }
                }
                return null
            }

            suspend fun attemptNanoBananaInteractions(
                keyIndex: Int,
                cleanKey: String,
                modelId: String
            ): GeneratedImageOutcome? {
                // Tuple: (includeExtendedResponseFormat, includePreviousInteractionId, includeSearchTool)
                val interactionVariants = listOf(
                    Triple(true, previousInteractionId.isNotBlank(), enableGrounding),
                    Triple(true, false, false),
                    Triple(false, false, false)
                ).distinct()
                for ((useFullResponseFmt, usePrevId, useSearchTool) in interactionVariants) {
                    currentCoroutineContext().ensureActive()
                    val root = JSONObject().put("model", modelId)
                    if (usePrevId && previousInteractionId.isNotBlank()) {
                        root.put("previous_interaction_id", previousInteractionId)
                    }
                    if (clippedSources.isEmpty() && clippedVideoFrames.isEmpty()) {
                        root.put("input", finalInstruction)
                    } else {
                        val inputParts = JSONArray()
                        val usePngPayload = wantsTransparent && clippedSources.all { it.hasAlpha() }
                        val inputMime = if (usePngPayload) "image/png" else "image/jpeg"
                        val payloadMaxDim = if (wantsTransparent) 1024 else 1152
                        clippedSources.forEach { img ->
                            inputParts.put(
                                JSONObject()
                                    .put("type", "image")
                                    .put("data", encodeBitmapBase64(img, usePng = usePngPayload, maxDim = payloadMaxDim))
                                    .put("mime_type", inputMime)
                            )
                        }
                        clippedVideoFrames.forEach { frame ->
                            inputParts.put(
                                JSONObject()
                                    .put("type", "image")
                                    .put("data", encodeBitmapBase64(frame, usePng = false, maxDim = 1024))
                                    .put("mime_type", "image/jpeg")
                            )
                        }
                        inputParts.put(
                            JSONObject()
                                .put("type", "text")
                                .put("text", finalInstruction)
                        )
                        root.put("input", inputParts)
                    }
                    // NEVER send max_output_tokens on Nano Banana image requests
                    val respFmt = JSONObject().put("type", "image")
                    if (useFullResponseFmt) {
                        respFmt.put("aspect_ratio", resolvedRatio)
                        val safeSize = if (resolvedSize == "8K" && "nano-banana-3" !in modelId.lowercase()) "4K" else resolvedSize
                        respFmt.put("image_size", safeSize)
                        if (wantsTransparent) {
                            // Never pair transparent background with JPEG; strictly PNG
                            respFmt.put("background", "transparent")
                            respFmt.put("mime_type", "image/png")
                        }
                    } else if (wantsTransparent) {
                        respFmt.put("background", "transparent")
                        respFmt.put("mime_type", "image/png")
                    }
                    root.put("response_format", respFmt)
                    if (useSearchTool) {
                        root.put("tools", JSONArray().put(JSONObject().put("type", "google_search")))
                    }

                    val req = Request.Builder()
                        .url("$geminiEndpointBase/interactions")
                        .addHeader("x-goog-api-key", cleanKey)
                        .addHeader("Api-Revision", ByokVaultRepository.GEMINI_INTERACTIONS_API_REVISION)
                        .post(root.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    var retrySimpleVariant = false
                    try {
                        imageAttemptClient.newCall(req).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                if (res.code == 400 && (useFullResponseFmt || usePrevId || useSearchTool) && !isApiKeyRejected(res.code, raw)) {
                                    retrySimpleVariant = true
                                    return@use
                                }
                                if (isApiKeyRejected(res.code, raw)) {
                                    rejectedKeys.add(cleanKey)
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "HTTP ${res.code}")
                                    recordProviderFailure(
                                        "Nano Banana",
                                        MissingOrInvalidApiKeyException("Gemini Key #${keyIndex + 1} rejected (HTTP ${res.code}).")
                                    )
                                    return null
                                }
                                if (res.code == 429 || isInsufficientBalanceOrQuota(res.code, raw)) {
                                    saw429Quota = true
                                    val detail = SecretRedactor.sanitize(extractApiMessage(raw)).ifBlank { "HTTP ${res.code} quota limit reached" }
                                    last429Detail = "$modelId: $detail"
                                    exhaustedKeyModels.add("$cleanKey::$modelId::interactions")
                                    recordProviderFailure(
                                        "Nano Banana",
                                        Quota429ImageException("$modelId HTTP ${res.code}: $detail")
                                    )
                                    return null
                                }
                                if (res.code in listOf(500, 502, 503, 504)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 25_000L, "Interactions HTTP ${res.code}")
                                }
                                exhaustedKeyModels.add("$cleanKey::$modelId::interactions")
                                recordProviderFailure(
                                    "Nano Banana",
                                    IllegalStateException("$modelId Interactions HTTP ${res.code}: ${extractApiMessage(raw)}")
                                )
                                return null
                            }
                            val rootJson = runCatching { JSONObject(raw) }.getOrNull() ?: return null
                            val bmp = extractImageFromResponse(rootJson)
                            if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                                ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                                val returnedId = rootJson.optString("id").trim()
                                return GeneratedImageOutcome(
                                    bitmap = bmp,
                                    modelUsed = "$modelId (Interactions)",
                                    responseText = extractTextFromCandidate(rootJson),
                                    interactionId = returnedId,
                                    isTransparentPng = wantsTransparent
                                )
                            }
                            return null
                        }
                    } catch (ioe: IOException) {
                        if (isTimeoutOrNetworkError(ioe)) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 25_000L, "Interactions Timeout")
                            exhaustedKeyModels.add("$cleanKey::$modelId::interactions")
                            throw ioe
                        }
                        throw ioe
                    }
                    if (!retrySimpleVariant) break
                }
                return null
            }

            // Canonical Nano Banana models routed strictly via Interactions API (never call unsupported v1beta/:generateContent or fake -preview IDs)
            val interactionsNanoChain = buildList {
                preferredNanoModel
                    ?.takeIf { !it.endsWith("-preview", ignoreCase = true) }
                    ?.let { add(it) }
                addAll(
                    listOf(
                        "gemini-nano-banana-3",
                        "gemini-nano-banana-2.1",
                        "gemini-3.1-flash-image",
                        "gemini-3.1-flash-lite-image",
                        "gemini-3-pro-image",
                        "gemini-2.5-flash-image"
                    )
                )
            }.distinct()

            for ((keyIndex, key) in keys.withIndex()) {
                val cleanKey = key.trim()
                if (cleanKey in rejectedKeys) continue

                // Always query ListModels first to discover actual supported models on this key
                val (listCode, discoveredNanoGenerate, discoveredImagen4) = discoverValidatedNanoBananaModels(
                    geminiEndpointBase = geminiEndpointBase,
                    apiKey = cleanKey,
                    preferredAdminModel = preferredNanoModel
                )
                if (listCode in listOf(401, 403)) {
                    rejectedKeys.add(cleanKey)
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "ListModels HTTP $listCode")
                    recordProviderFailure(
                        "Nano Banana",
                        MissingOrInvalidApiKeyException("Gemini Key #${keyIndex + 1} unauthorized (ListModels HTTP $listCode).")
                    )
                    continue
                }
                if (listCode == 429) {
                    saw429Quota = true
                    recordProviderFailure("Nano Banana", Quota429ImageException("Gemini ListModels quota busy (HTTP 429)"))
                }

                // 1) Primary Nano Banana path via Gemini Interactions API (/v1beta/interactions)
                for (modelId in interactionsNanoChain) {
                    if (cleanKey in rejectedKeys) break
                    if ("$cleanKey::$modelId::interactions" in exhaustedKeyModels) continue
                    onProgressStatus("Generating with Gemini Interactions ($modelId)...")
                    try {
                        attemptNanoBananaInteractions(keyIndex, cleanKey, modelId)?.let { return@withContext it }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        recordProviderFailure("Nano Banana ($modelId)", e)
                    }
                }

                // 2) Only call :generateContent on models explicitly verified by ListModels (zero 404 guessing)
                for (modelId in discoveredNanoGenerate.take(6)) {
                    if (cleanKey in rejectedKeys) break
                    if ("$cleanKey::$modelId" in exhaustedKeyModels) continue
                    onProgressStatus("Generating with $modelId...")
                    try {
                        attemptNanoBananaModel(keyIndex, cleanKey, modelId)?.let { return@withContext it }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        recordProviderFailure("Nano Banana ($modelId)", e)
                    }
                }

                // 3) Verified Imagen 4 :predict fallback
                if (cleanKey !in rejectedKeys &&
                    clippedSources.isEmpty() && clippedVideoFrames.isEmpty() &&
                    discoveredImagen4.isNotEmpty()
                ) {
                    for (imagenId in discoveredImagen4.take(3)) {
                        if (cleanKey in rejectedKeys) break
                        if ("$cleanKey::$imagenId" in exhaustedKeyModels) continue
                        onProgressStatus("Failing over to $imagenId...")
                        try {
                            attemptImagen4Predict(cleanKey, imagenId)?.let { return@withContext it }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            recordProviderFailure("Imagen 4 ($imagenId)", e)
                        }
                    }
                }
            }
        }

        val nonVideoSources = nonVideoSourcesHint

        // Priority Phase 2: fal.ai Flux
        tryFalImagePool("Failing over to fal.ai Flux...")?.let { return@withContext it }

        // Priority Phase 3: OpenAI / ChatGPT Image
        tryOpenAiImagePool("Failing over to ChatGPT (OpenAI)...")?.let { return@withContext it }

        // Priority Phase 4: Seedream 4.5 (Volcengine Ark)
        trySeedreamImagePool("Failing over to Seedream 4.5 (Ark)...")?.let { return@withContext it }

        // Priority Phase 4b: Kie AI Image (kling-4-0/image)
        tryKieAiImagePool("Failing over to Kie AI (kling-4-0/image)...")?.let { return@withContext it }

        // Priority Phase 5: Dedicated Nano Banana external API key
        val nanoBananaKeys = ApiKeyPoolScheduler.prioritizeKeys(
            fallbackSettings?.activeKeysFor(AiProvider.NANO_BANANA)
                .orEmpty()
                .filter { !it.startsWith("AIza") && !it.startsWith("AQ.") }
        )
        if (nanoBananaKeys.isNotEmpty()) {
            onProgressStatus("Failing over to Nano Banana API...")
            for (nbKey in nanoBananaKeys) {
                val bmp = runCatching {
                    attemptNanoBananaDedicated(
                        apiKey = nbKey,
                        prompt = effectivePrompt,
                        sourceImages = nonVideoSources,
                        aspectRatio = fallbackRatioOption,
                        customEndpoint = fallbackSettings?.endpointFor(AiProvider.NANO_BANANA).orEmpty()
                    )
                }.onFailure { recordProviderFailure("Nano Banana API", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(nbKey)
                    return@withContext GeneratedImageOutcome(bmp, "nano-banana")
                }
            }
        }

        // Priority Phase 6: MiniMax PiAPI Flux Image
        val piApiImageKeys = ApiKeyPoolScheduler.prioritizeKeys(
            fallbackSettings?.activeKeysFor(AiProvider.PIAPI_MINIMAX).orEmpty()
        )
        if (piApiImageKeys.isNotEmpty() && nonVideoSources.isEmpty()) {
            onProgressStatus("Failing over to MiniMax PiAPI...")
            val piEndpoint = fallbackSettings?.endpointFor(AiProvider.PIAPI_MINIMAX) ?: AiProvider.PIAPI_MINIMAX.baseUrl
            for (pKey in piApiImageKeys) {
                val bmp = runCatching {
                    attemptPiApiImage(
                        client = imageAttemptClient,
                        baseUrl = piEndpoint,
                        apiKey = pKey,
                        prompt = effectivePrompt,
                        aspectRatio = fallbackRatioOption
                    )
                }.onFailure { recordProviderFailure("MiniMax PiAPI", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(pKey)
                    return@withContext GeneratedImageOutcome(bmp, "PiAPI Flux")
                }
            }
        }

        // Priority Phase 7: OpenRouter image-capable models (standalone & failover)
        tryOpenRouterStandaloneOrFallback(
            if (nonVideoSources.isNotEmpty()) "Editing image with OpenRouter..." else "Generating with OpenRouter Image..."
        )?.let { return@withContext it }

        // Priority Phase 8: Kilo AI
        val kiloKeys = ApiKeyPoolScheduler.prioritizeKeys(
            fallbackSettings?.activeKeysFor(AiProvider.KILO).orEmpty()
        )
        if (kiloKeys.isNotEmpty()) {
            onProgressStatus("Failing over to Kilo AI Image...")
            val kiloEndpoint = fallbackSettings?.endpointFor(AiProvider.KILO) ?: AiProvider.KILO.baseUrl
            for (kiloKey in kiloKeys) {
                for (kiloModel in listOf("google/gemini-nano-banana-3", "google/gemini-2.5-flash-image")) {
                    val bmp = runCatching {
                        attemptOpenRouterCompatibleImage(
                            client = imageAttemptClient,
                            baseUrl = kiloEndpoint,
                            apiKey = kiloKey,
                            modelId = kiloModel,
                            instruction = finalInstruction,
                            sourceImages = nonVideoSources,
                            isOpenRouter = false
                        )
                    }.onFailure { recordProviderFailure("Kilo AI ($kiloModel)", it) }.getOrNull()
                    if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                        ApiKeyPoolScheduler.recordKeySuccess(kiloKey)
                        return@withContext GeneratedImageOutcome(bmp, kiloModel)
                    }
                }
            }
        }

        // Priority Phase 9: Grok
        val grokKeys = ApiKeyPoolScheduler.prioritizeKeys(
            fallbackSettings?.activeKeysFor(AiProvider.GROK).orEmpty()
        )
        if (grokKeys.isNotEmpty() && nonVideoSources.isEmpty()) {
            onProgressStatus("Failing over to Grok Image...")
            val grokEndpoint = fallbackSettings?.endpointFor(AiProvider.GROK) ?: AiProvider.GROK.baseUrl
            for (gKey in grokKeys) {
                val bmp = runCatching {
                    attemptGrokImage(
                        client = imageAttemptClient,
                        baseUrl = grokEndpoint,
                        apiKey = gKey,
                        prompt = effectivePrompt
                    )
                }.onFailure { recordProviderFailure("Grok", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(gKey)
                    return@withContext GeneratedImageOutcome(bmp, "grok-2-image")
                }
            }
        }

        // Priority Phase 10: AtlasCloud (402 balance depletion gracefully skips to next without swallowing prior errors)
        val atlasKeys = ApiKeyPoolScheduler.prioritizeKeys(
            fallbackSettings?.activeKeysFor(AiProvider.ATLASCLOUD).orEmpty()
        )
        if (atlasKeys.isNotEmpty()) {
            onProgressStatus("Trying AtlasCloud Image...")
            val atlasEndpoint = fallbackSettings?.endpointFor(AiProvider.ATLASCLOUD) ?: AiProvider.ATLASCLOUD.baseUrl
            for (aKey in atlasKeys) {
                val bmp = runCatching {
                    attemptAtlasCloudImage(
                        client = imageAttemptClient,
                        baseUrl = atlasEndpoint,
                        apiKey = aKey,
                        prompt = effectivePrompt,
                        sourceImages = nonVideoSources,
                        aspectRatio = fallbackRatioOption
                    )
                }.onFailure { recordProviderFailure("AtlasCloud", it) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    ApiKeyPoolScheduler.recordKeySuccess(aKey)
                    return@withContext GeneratedImageOutcome(bmp, "AtlasCloud Flux")
                }
            }
        }

        if (keys.isNotEmpty() && rejectedKeys.size >= keys.size && !hasCrossProviderImage) {
            throw (lastError as? MissingOrInvalidApiKeyException)
                ?: MissingOrInvalidApiKeyException("No valid image API keys responded cleanly. Please try again.")
        }
        val summary = providerErrors.distinct().takeLast(4).joinToString(" | ")
        if (saw429Quota && !hasCrossProviderImage) {
            throw Quota429ImageException(
                last429Detail.ifBlank { "Image generation hit quota limit (HTTP 429)." } +
                    " Switch Nano Banana model in Admin Control or add OpenRouter / Kie AI."
            )
        }
        throw IllegalStateException(
            if (summary.isNotBlank()) "Image generation failed across active providers: $summary"
            else (lastError?.message ?: "All configured image providers are busy or unavailable. Tap Retry.")
        )
    }

    private suspend fun attemptNanoBananaDedicated(
        apiKey: String,
        prompt: String,
        sourceImages: List<Bitmap>,
        aspectRatio: AspectRatioOption,
        customEndpoint: String = ""
    ): Bitmap? {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return null
        val nbBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.NANO_BANANA.baseUrl.trimEnd('/')
        val payload = JSONObject()
            .put("prompt", prompt)
            .put("type", if (sourceImages.isNotEmpty()) "IMAGETOIAMGE" else "TEXTTOIMAGE")
            .put("numImages", 1)
            .put("aspectRatio", aspectRatio.label)
        if (sourceImages.isNotEmpty()) {
            val urls = JSONArray()
            sourceImages.take(2).forEach { bmp ->
                urls.put("data:image/jpeg;base64,${encodeBitmapBase64(bmp)}")
            }
            payload.put("imageUrls", urls)
        }
        val req = Request.Builder()
            .url("$nbBase/nanobanana/generate")
            .addHeader("Authorization", "Bearer $cleanKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        clientForAttempt(38L, 32L).newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                if (res.code in listOf(401, 402, 403, 408, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 45_000L, "Nano Banana HTTP ${res.code}")
                }
                throw IllegalStateException("Nano Banana HTTP ${res.code}: ${extractApiMessage(raw)}")
            }
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            val dataObj = root.optJSONObject("data") ?: root
            val directUrl = dataObj.optString("resultImageUrl")
                .ifBlank { dataObj.optString("url") }
                .ifBlank { dataObj.optString("imageUrl") }
            if (directUrl.startsWith("http", ignoreCase = true)) {
                return downloadBitmapFromUrl(directUrl)
            }
            val taskId = dataObj.optString("taskId").ifBlank { root.optString("taskId") }
            if (taskId.isNotBlank()) {
                val pollClient = clientForAttempt(20L, 18L)
                repeat(10) {
                    currentCoroutineContext().ensureActive()
                    delay(2000L)
                    val pollReq = Request.Builder()
                        .url("$nbBase/nanobanana/record-info?taskId=${URLEncoder.encode(taskId, "UTF-8")}")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    pollClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 45_000L, "Nano Banana Poll ${pollRes.code}")
                                throw IllegalStateException("Nano Banana poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val pollJson = runCatching { JSONObject(rawPoll) }.getOrNull()
                        val pData = pollJson?.optJSONObject("data")
                        val imgUrl = pData?.optJSONObject("response")?.optString("resultImageUrl").orEmpty()
                            .ifBlank { pData?.optString("resultImageUrl").orEmpty() }
                        if (imgUrl.startsWith("http", ignoreCase = true)) {
                            return downloadBitmapFromUrl(imgUrl)
                        }
                        val successFlag = pData?.optInt("successFlag", 0) ?: 0
                        if (successFlag == 2 || successFlag == 3) {
                            throw IllegalStateException("Nano Banana render failed.")
                        }
                    }
                }
            }
        }
        return null
    }

    private fun decodeImageDataUriOrUrl(rawUrl: String): Bitmap? {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return null
        if (clean.startsWith("data:image", ignoreCase = true) && "," in clean) {
            val b64 = clean.substringAfter(",")
            val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return null
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
        if (clean.startsWith("http", ignoreCase = true)) {
            return downloadBitmapFromUrl(clean)
        }
        if (clean.length > 256 && !clean.contains(" ")) {
            val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull()
            if (bytes != null && bytes.size > 64) {
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
        return null
    }

    private fun attemptOpenRouterCompatibleImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        instruction: String,
        sourceImages: List<Bitmap>,
        isOpenRouter: Boolean,
        aspectRatio: AspectRatioOption = AspectRatioOption.SQUARE_1_1
    ): Bitmap? {
        val isFluxModel = "flux" in modelId.lowercase()
        val isGeminiImageModel = "gemini" in modelId.lowercase()
        val contentArr = JSONArray()
        sourceImages.take(4).forEach { bmp ->
            contentArr.put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,${encodeBitmapBase64(bmp)}"))
            )
        }
        contentArr.put(JSONObject().put("type", "text").put("text", instruction))

        val modalityVariants = if (isFluxModel) {
            listOf(Triple(JSONArray().put("image"), false, false))
        } else {
            buildList {
                if (isOpenRouter && isGeminiImageModel) {
                    add(Triple(JSONArray().put("image").put("text"), true, true))
                    add(Triple(JSONArray().put("image").put("text"), false, true))
                    add(Triple(JSONArray().put("image").put("text"), true, false))
                }
                add(Triple(JSONArray().put("image").put("text"), false, false))
                add(Triple(JSONArray().put("image"), false, false))
            }
        }

        fun scanImagesArrayForBitmap(imagesArr: JSONArray?): Bitmap? {
            if (imagesArr == null) return null
            for (idx in 0 until imagesArr.length()) {
                val imgObj = imagesArr.optJSONObject(idx)
                val url = imgObj?.optJSONObject("image_url")?.optString("url")
                    ?: imgObj?.optString("url")
                    ?: imgObj?.optString("b64_json")
                    ?: imgObj?.optString("data")
                    ?: imagesArr.optString(idx)
                decodeImageDataUriOrUrl(url.orEmpty())?.let { return it }
            }
            return null
        }

        fun scanContentPartsForBitmap(contentParts: JSONArray?): Bitmap? {
            if (contentParts == null) return null
            for (i in 0 until contentParts.length()) {
                val p = contentParts.optJSONObject(i) ?: continue
                val u = p.optJSONObject("image_url")?.optString("url")
                    ?: p.optJSONObject("image")?.optString("url")
                    ?: p.optString("url")
                    ?: p.optString("b64_json")
                    ?: p.optJSONObject("inline_data")?.optString("data")
                    ?: p.optJSONObject("inlineData")?.optString("data")
                    ?: ""
                decodeImageDataUriOrUrl(u)?.let { return it }
            }
            return null
        }

        fun scanTextForImage(rawTextContent: String): Bitmap? {
            if (rawTextContent.isBlank()) return null
            val dataUriMatch = Regex("""data:image/[a-zA-Z0-9+.\-]+;base64,[A-Za-z0-9+/=]+""").find(rawTextContent)
            if (dataUriMatch != null) {
                decodeImageDataUriOrUrl(dataUriMatch.value)?.let { return it }
            }
            val mdUrlMatch = Regex("""!\[[^\]]*]\((https?://[^)\s]+)\)""").find(rawTextContent)
            if (mdUrlMatch != null) {
                decodeImageDataUriOrUrl(mdUrlMatch.groupValues[1])?.let { return it }
            }
            val httpMatch = Regex("""https?://[^\s)\]"']+""").find(rawTextContent)
            if (httpMatch != null) {
                decodeImageDataUriOrUrl(httpMatch.value)?.let { return it }
            }
            return null
        }

        var lastNonRetryError: Exception? = null
        for ((modalitiesArr, includeImageConfig, useStream) in modalityVariants) {
            val payloadObj = JSONObject()
                .put("model", modelId)
                .put("modalities", modalitiesArr)
                .put("stream", useStream)
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", if (sourceImages.isEmpty()) instruction else contentArr)
                    )
                )
            if (includeImageConfig) {
                payloadObj.put(
                    "image_config",
                    JSONObject().put("aspect_ratio", aspectRatio.label)
                )
            }

            val reqBuilder = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/chat/completions")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(payloadObj.toString().toRequestBody(JSON_MEDIA_TYPE))
            if (isOpenRouter) {
                reqBuilder.addHeader("HTTP-Referer", "https://firechat.ai")
                reqBuilder.addHeader("X-Title", "Firechat ai")
            }

            var retryVariant = false
            client.newCall(reqBuilder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    if (res.code == 400 && (includeImageConfig || useStream || modalitiesArr.length() == 2)) {
                        retryVariant = true
                        return@use
                    }
                    val lowerRaw = raw.lowercase()
                    val isModelPolicyOrRouteUnavailable = res.code == 404 ||
                        "no provider" in lowerRaw ||
                        "0 endpoints" in lowerRaw ||
                        "no endpoints" in lowerRaw ||
                        "guardrail" in lowerRaw ||
                        "zdr" in lowerRaw ||
                        "data policy" in lowerRaw
                    if (!isModelPolicyOrRouteUnavailable &&
                        (res.code in listOf(401, 402, 403, 429) || isInsufficientBalanceOrQuota(res.code, raw))
                    ) {
                        ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "HTTP ${res.code}")
                    }
                    lastNonRetryError = IllegalStateException("Image failover HTTP ${res.code}: ${extractApiMessage(raw)}")
                    throw lastNonRetryError!!
                }
                if (useStream || raw.lineSequence().any { it.trimStart().startsWith("data:") }) {
                    val streamTextBuf = StringBuilder()
                    for (line in raw.lineSequence()) {
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val dataJson = trimmed.removePrefix("data:").trim()
                        if (dataJson.isEmpty() || dataJson == "[DONE]") continue
                        val chunkObj = runCatching { JSONObject(dataJson) }.getOrNull() ?: continue
                        val choice = chunkObj.optJSONArray("choices")?.optJSONObject(0) ?: continue
                        val delta = choice.optJSONObject("delta")
                        val msgObj = choice.optJSONObject("message")
                        scanImagesArrayForBitmap(delta?.optJSONArray("images"))?.let { return it }
                        scanImagesArrayForBitmap(msgObj?.optJSONArray("images"))?.let { return it }
                        scanContentPartsForBitmap(delta?.optJSONArray("content"))?.let { return it }
                        scanContentPartsForBitmap(msgObj?.optJSONArray("content"))?.let { return it }
                        delta?.optString("content")?.takeIf { it.isNotEmpty() }?.let { streamTextBuf.append(it) }
                    }
                    scanTextForImage(streamTextBuf.toString())?.let { return it }
                }
                val root = runCatching { JSONObject(raw) }.getOrNull()
                val msg = root?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                if (msg != null) {
                    scanImagesArrayForBitmap(msg.optJSONArray("images"))?.let { return it }
                    scanContentPartsForBitmap(msg.optJSONArray("content"))?.let { return it }
                    scanTextForImage(msg.optString("content"))?.let { return it }
                }
                if (useStream) {
                    retryVariant = true
                }
            }
            if (!retryVariant) break
        }
        return null
    }

    private fun attemptOpenAiImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String,
        sourceImages: List<Bitmap>,
        aspectRatio: AspectRatioOption
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val sizeStr = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> "1536x1024"
            AspectRatioOption.SQUARE_1_1 -> "1024x1024"
            else -> "1024x1536"
        }
        if (sourceImages.isNotEmpty()) {
            val primaryPng = ByteArrayOutputStream().apply {
                sourceImages.first().compress(Bitmap.CompressFormat.PNG, 95, this)
            }.toByteArray()
            val multi = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", "gpt-image-1")
                .addFormDataPart("prompt", prompt.take(3900))
                .addFormDataPart("size", sizeStr)
                .addFormDataPart(
                    "image",
                    "source.png",
                    primaryPng.toRequestBody("image/png".toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("$cleanBase/images/edits")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(multi)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    if (res.code in listOf(401, 402, 403, 429)) {
                        ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "OpenAI HTTP ${res.code}")
                    }
                    throw IllegalStateException("OpenAI image edit HTTP ${res.code}: ${extractApiMessage(raw)}")
                }
                val item = JSONObject(raw).optJSONArray("data")?.optJSONObject(0) ?: return null
                val b64 = item.optString("b64_json")
                if (b64.isNotBlank()) {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                val url = item.optString("url")
                if (url.isNotBlank()) return downloadBitmapFromUrl(url)
            }
            return null
        }

        var lastOpenAiError: Exception? = null
        for (modelId in listOf("gpt-image-1", "dall-e-3")) {
            val dalleSize = when (aspectRatio) {
                AspectRatioOption.LANDSCAPE_16_9 -> "1792x1024"
                AspectRatioOption.SQUARE_1_1 -> "1024x1024"
                else -> "1024x1792"
            }
            val payload = JSONObject()
                .put("model", modelId)
                .put("prompt", prompt.take(3900))
                .put("n", 1)
                .put("size", if (modelId == "gpt-image-1") sizeStr else dalleSize)
            if (modelId == "dall-e-3") {
                payload.put("response_format", "b64_json")
            }
            val req = Request.Builder()
                .url("$cleanBase/images/generations")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    if (res.code in listOf(401, 402, 403, 429)) {
                        ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "OpenAI HTTP ${res.code}")
                    }
                    lastOpenAiError = IllegalStateException("OpenAI $modelId HTTP ${res.code}: ${extractApiMessage(raw)}")
                    return@use
                }
                val item = JSONObject(raw).optJSONArray("data")?.optJSONObject(0) ?: return@use
                val b64 = item.optString("b64_json")
                if (b64.isNotBlank()) {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return it }
                }
                val url = item.optString("url")
                if (url.isNotBlank()) downloadBitmapFromUrl(url)?.let { return it }
            }
        }
        if (lastOpenAiError != null) throw lastOpenAiError
        return null
    }

    private fun attemptGrokImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String
    ): Bitmap? {
        val payload = JSONObject()
            .put("model", "grok-2-image")
            .put("prompt", prompt.take(1024))
            .put("n", 1)
            .put("response_format", "b64_json")
            .toString()
        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/images/generations")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                if (res.code in listOf(401, 402, 403, 408, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                    ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "Grok HTTP ${res.code}")
                }
                throw IllegalStateException("Grok image HTTP ${res.code}: ${extractApiMessage(raw)}")
            }
            val item = JSONObject(raw).optJSONArray("data")?.optJSONObject(0) ?: return null
            val b64 = item.optString("b64_json")
            if (b64.isNotBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            val url = item.optString("url")
            if (url.isNotBlank()) return downloadBitmapFromUrl(url)
        }
        return null
    }

    private suspend fun attemptAtlasCloudImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String,
        sourceImages: List<Bitmap>,
        aspectRatio: AspectRatioOption
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val payload = JSONObject()
            .put("model", if (sourceImages.isNotEmpty()) "black-forest-labs/flux-kontext-pro" else "black-forest-labs/flux-dev")
            .put("prompt", prompt)
            .put("aspect_ratio", aspectRatio.label)
        if (sourceImages.isNotEmpty()) {
            payload.put("image", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImages.first())}")
        }
        val req = Request.Builder()
            .url("$cleanBase/model/generateImage")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        var predictionId = ""
        var directUrl = ""
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                if (res.code in listOf(401, 402, 403, 408, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                    ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "AtlasCloud Image HTTP ${res.code}")
                }
                throw IllegalStateException("AtlasCloud image HTTP ${res.code}: ${extractApiMessage(raw)}")
            }
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            val data = root.optJSONObject("data") ?: root
            predictionId = data.optString("id").ifBlank { root.optString("id") }
            val outputs = data.optJSONArray("outputs") ?: root.optJSONArray("outputs")
            directUrl = outputs?.optString(0).orEmpty().ifBlank { data.optString("output") }
        }
        if (directUrl.startsWith("http", ignoreCase = true)) {
            return downloadBitmapFromUrl(directUrl)
        }
        if (predictionId.isNotBlank()) {
            repeat(15) {
                currentCoroutineContext().ensureActive()
                delay(1800L)
                val pollReq = Request.Builder()
                    .url("$cleanBase/model/prediction/$predictionId")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .get()
                    .build()
                client.newCall(pollReq).execute().use { pollRes ->
                    val rawPoll = pollRes.body?.string().orEmpty()
                    if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                        if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "AtlasCloud Image Poll ${pollRes.code}")
                            throw IllegalStateException("AtlasCloud image poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                        }
                        return@use
                    }
                    val pData = JSONObject(rawPoll).let { it.optJSONObject("data") ?: it }
                    val outputs = pData.optJSONArray("outputs")
                    val url = outputs?.optString(0).orEmpty().ifBlank { pData.optString("output") }
                    if (url.startsWith("http", ignoreCase = true)) {
                        return downloadBitmapFromUrl(url)
                    }
                    val status = pData.optString("status").lowercase()
                    if (status == "failed" || status == "error") {
                        throw IllegalStateException("AtlasCloud image render failed.")
                    }
                }
            }
        }
        return null
    }

    private fun attemptSeedreamArkImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        prompt: String,
        sourceImages: List<Bitmap>,
        aspectRatio: AspectRatioOption
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val sizeParam = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> "2560x1440"
            AspectRatioOption.PORTRAIT_9_16 -> "1440x2560"
            AspectRatioOption.PORTRAIT_3_4 -> "1728x2304"
            AspectRatioOption.LANDSCAPE_4_3 -> "2304x1728"
            AspectRatioOption.PORTRAIT_4_5 -> "1664x2080"
            AspectRatioOption.LANDSCAPE_5_4 -> "2080x1664"
            AspectRatioOption.SQUARE_1_1 -> "2048x2048"
            AspectRatioOption.PORTRAIT_1_4, AspectRatioOption.PORTRAIT_1_8 -> "1440x2560"
            AspectRatioOption.LANDSCAPE_4_1, AspectRatioOption.LANDSCAPE_8_1 -> "2560x1440"
        }
        val payload = JSONObject()
            .put("model", modelId.ifBlank { AiProvider.SEEDREAM_ARK.defaultModel })
            .put("prompt", prompt.take(3600))
            .put("size", sizeParam)
            .put("response_format", "b64_json")
            .put("watermark", false)
        if (sourceImages.size == 1) {
            payload.put("image", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImages.first())}")
        } else if (sourceImages.size > 1) {
            val imgArray = JSONArray()
            sourceImages.take(4).forEach { bmp ->
                imgArray.put("data:image/jpeg;base64,${encodeBitmapBase64(bmp)}")
            }
            payload.put("image", imgArray)
        }
        val req = Request.Builder()
            .url("$cleanBase/images/generations")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                if (res.code in listOf(401, 402, 403, 429)) {
                    ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "Seedream HTTP ${res.code}")
                }
                throw IllegalStateException("Seedream HTTP ${res.code}: ${extractApiMessage(raw)}")
            }
            val item = JSONObject(raw).optJSONArray("data")?.optJSONObject(0) ?: return null
            val b64 = item.optString("b64_json")
            if (b64.isNotBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            val url = item.optString("url")
            if (url.isNotBlank()) return downloadBitmapFromUrl(url)
        }
        return null
    }

    private fun downloadBitmapFromUrl(url: String): Bitmap? {
        val req = Request.Builder().url(url).get().build()
        return httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val bytes = res.body?.bytes() ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }

    suspend fun generateVideoViaPiApiMiniMax(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.PIAPI_MINIMAX)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val rawBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.PIAPI_MINIMAX.baseUrl.trimEnd('/')
        val taskBase = if (rawBase.endsWith("/task", ignoreCase = true)) rawBase else "$rawBase/task"
        val piClient = clientForAttempt(45L, 40L)

        val rawTargetModel = modelId.trim().ifBlank { AiProvider.PIAPI_MINIMAX.defaultModel }
        val targetModel = if (rawTargetModel.equals("img2video", ignoreCase = true)) {
            AiProvider.PIAPI_MINIMAX.defaultModel
        } else {
            rawTargetModel
        }
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )

        val primaryTaskType = if (sourceImage != null || rawTargetModel.equals("img2video", ignoreCase = true)) {
            "img2video"
        } else {
            "txt2video"
        }

        for ((index, key) in keys.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting task to MiniMax PiAPI ($targetModel)…")
            try {
                var taskId = ""
                var switchKey = false
                val taskTypesToTry = listOf(primaryTaskType, "video_generation").distinct()
                for (tType in taskTypesToTry) {
                    val inputObj = JSONObject().put("prompt", translatedPrompt)
                    if (sourceImage != null) {
                        inputObj.put("image_url", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}")
                    }
                    val bodyJson = JSONObject()
                        .put("model", targetModel)
                        .put("task_type", tType)
                        .put("input", inputObj)
                        .toString()

                    val createReq = Request.Builder()
                        .url(taskBase)
                        .addHeader("X-API-KEY", key.trim())
                        .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    var tryNextType = false
                    piClient.newCall(createReq).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                            if (res.code == 400 && tType != "video_generation" && "task_type" in raw.lowercase() && !isInsufficientBalanceOrQuota(res.code, raw)) {
                                tryNextType = true
                                return@use
                            }
                            if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "PiAPI HTTP ${res.code}")
                                lastError = IllegalStateException("MiniMax PiAPI HTTP ${res.code}: ${extractApiMessage(raw)}")
                                switchKey = true
                                return@use
                            }
                            throw IllegalStateException("MiniMax PiAPI error (${res.code}): ${extractApiMessage(raw)}")
                        }
                        val root = JSONObject(raw)
                        val data = root.optJSONObject("data") ?: root
                        val statusCode = root.optInt("code", 200)
                        if (statusCode == 402 || isInsufficientBalanceOrQuota(statusCode, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "PiAPI 402 Balance")
                            lastError = IllegalStateException("MiniMax PiAPI 402 insufficient balance: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        taskId = data.optString("task_id").ifBlank { root.optString("task_id") }
                    }
                    if (switchKey || taskId.isNotBlank() || !tryNextType) break
                }

                if (switchKey) continue
                if (taskId.isBlank()) {
                    throw IllegalStateException("MiniMax PiAPI did not return a task_id.")
                }

                var videoUrl = ""
                onProgressStatus("Rendering AI video on MiniMax PiAPI…")
                for (pollIdx in 0 until 55) {
                    currentCoroutineContext().ensureActive()
                    delay(2500L)
                    val pollReq = Request.Builder()
                        .url("$taskBase/$taskId")
                        .addHeader("X-API-KEY", key.trim())
                        .get()
                        .build()
                    piClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "PiAPI Poll HTTP ${pollRes.code}")
                                throw IllegalStateException("MiniMax PiAPI poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val rootPoll = JSONObject(rawPoll)
                        val pStatusCode = rootPoll.optInt("code", 200)
                        if (pStatusCode == 402 || isInsufficientBalanceOrQuota(pStatusCode, rawPoll)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "PiAPI Poll 402 Balance")
                            throw IllegalStateException("MiniMax PiAPI 402 insufficient balance: ${extractApiMessage(rawPoll)}")
                        }
                        val pData = rootPoll.optJSONObject("data") ?: rootPoll
                        val status = pData.optString("status").lowercase()
                        val outputObj = pData.optJSONObject("output")
                        val candidateUrl = outputObj?.optString("video_url").orEmpty()
                            .ifBlank { outputObj?.optString("url").orEmpty() }
                            .ifBlank {
                                outputObj?.optJSONArray("works")?.optJSONObject(0)
                                    ?.optJSONObject("video")?.optString("resource").orEmpty()
                            }
                        if (candidateUrl.startsWith("http", ignoreCase = true) &&
                            (status == "completed" || status == "succeeded" || status.isEmpty())
                        ) {
                            videoUrl = candidateUrl
                        } else if (status == "failed" || status == "error") {
                            val errObj = pData.optJSONObject("error")
                            val msg = errObj?.optString("message")?.ifBlank { null }
                                ?: pData.optString("error").ifBlank { "MiniMax PiAPI task failed." }
                            throw IllegalStateException(msg)
                        }
                    }
                    if (videoUrl.startsWith("http", ignoreCase = true)) break
                }

                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("MiniMax PiAPI timed out before returning an MP4 video URL.")
                }

                onProgressStatus("Downloading MiniMax AI video…")
                val outFile = File(outDir, "minimax_${System.currentTimeMillis()}_$index.mp4")
                httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (!dlRes.isSuccessful || bytes.size < 1024) {
                        throw IllegalStateException("Failed to download MiniMax MP4 (HTTP ${dlRes.code}).")
                    }
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "MiniMax PiAPI",
                    modelId = targetModel,
                    videoId = taskId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "PiAPI Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via MiniMax PiAPI.")
    }

    suspend fun generateVideoViaSeedreamArk(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.SEEDREAM_ARK)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val arkBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.SEEDREAM_ARK.baseUrl.trimEnd('/')
        val arkClient = clientForAttempt(45L, 40L)
        val effectiveVideoModel = modelId.trim()
            .takeIf { "seedance" in it.lowercase() || "video" in it.lowercase() }
            ?: "doubao-seedance-1-0-pro-250528"

        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )

        for ((index, key) in keys.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting video task to Seedream/Seedance Ark ($effectiveVideoModel)…")
            try {
                val contentArr = JSONArray().put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", translatedPrompt)
                )
                if (sourceImage != null) {
                    contentArr.put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}"))
                    )
                }
                val bodyJson = JSONObject()
                    .put("model", effectiveVideoModel)
                    .put("content", contentArr)
                    .toString()

                val createReq = Request.Builder()
                    .url("$arkBase/contents/generations/tasks")
                    .addHeader("Authorization", "Bearer ${key.trim()}")
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var taskId = ""
                var switchKey = false
                arkClient.newCall(createReq).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "Seedream Video HTTP ${res.code}")
                            lastError = IllegalStateException("Seedream Ark HTTP ${res.code}: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Seedream Video error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    taskId = JSONObject(raw).optString("id")
                }
                if (switchKey) continue
                if (taskId.isBlank()) throw IllegalStateException("Seedream Ark returned no task ID.")

                var videoUrl = ""
                onProgressStatus("Rendering Seedance/Seedream AI video…")
                for (pollIdx in 0 until 55) {
                    currentCoroutineContext().ensureActive()
                    delay(2500L)
                    val pollReq = Request.Builder()
                        .url("$arkBase/contents/generations/tasks/$taskId")
                        .addHeader("Authorization", "Bearer ${key.trim()}")
                        .get()
                        .build()
                    arkClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "Seedream Video Poll ${pollRes.code}")
                                throw IllegalStateException("Seedream Ark poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val rootPoll = JSONObject(rawPoll)
                        val status = rootPoll.optString("status").lowercase()
                        val candidateUrl = rootPoll.optJSONObject("content")?.optString("video_url").orEmpty()
                        if (status == "succeeded" && candidateUrl.startsWith("http", ignoreCase = true)) {
                            videoUrl = candidateUrl
                        } else if (status == "failed" || status == "error") {
                            throw IllegalStateException(
                                rootPoll.optJSONObject("error")?.optString("message")
                                    ?: "Seedream Ark video task failed."
                            )
                        }
                    }
                    if (videoUrl.startsWith("http", ignoreCase = true)) break
                }

                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("Seedream Ark timed out before returning a video URL.")
                }

                onProgressStatus("Downloading Seedream AI video…")
                val outFile = File(outDir, "seedream_${System.currentTimeMillis()}_$index.mp4")
                httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (!dlRes.isSuccessful || bytes.size < 1024) {
                        throw IllegalStateException("Failed to download Seedream MP4.")
                    }
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "Seedance (Ark)",
                    modelId = effectiveVideoModel,
                    videoId = taskId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "Seedream Video Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via Seedream 4.5 Ark.")
    }

    suspend fun generateVideoViaAtlasCloud(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.ATLASCLOUD)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val atlasBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.ATLASCLOUD.baseUrl.trimEnd('/')
        val atlasClient = clientForAttempt(45L, 40L)

        val effectiveModel = if (sourceImage != null && modelId.contains("t2v", ignoreCase = true)) {
            modelId.replace("t2v", "i2v", ignoreCase = true)
        } else {
            modelId.trim().ifBlank { AiProvider.ATLASCLOUD.defaultModel }
        }

        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )

        for ((index, key) in keys.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgressStatus("Sending video task to AtlasCloud (${effectiveModel.substringAfterLast('/')})…")
            try {
                val bodyJson = JSONObject()
                    .put("model", effectiveModel)
                    .put("prompt", translatedPrompt)
                    .put("aspect_ratio", aspectRatio.label)
                    .put("duration", 5)
                if (sourceImage != null) {
                    bodyJson.put("image", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}")
                }
                val createReq = Request.Builder()
                    .url("$atlasBase/model/generateVideo")
                    .addHeader("Authorization", "Bearer ${key.trim()}")
                    .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var predictionId = ""
                var immediateUrl = ""
                var switchKey = false

                atlasClient.newCall(createReq).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "AtlasCloud HTTP ${res.code}")
                            lastError = IllegalStateException("AtlasCloud HTTP ${res.code}: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("AtlasCloud error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    val root = JSONObject(raw)
                    val data = root.optJSONObject("data") ?: root
                    predictionId = data.optString("id").ifBlank { root.optString("id") }
                    val outputs = data.optJSONArray("outputs") ?: root.optJSONArray("outputs")
                    immediateUrl = outputs?.optString(0).orEmpty()
                        .ifBlank { data.optString("output") }
                }

                if (switchKey) continue

                var videoUrl = immediateUrl
                if (videoUrl.isBlank() && predictionId.isNotBlank()) {
                    onProgressStatus("Rendering AI video on AtlasCloud…")
                    for (pollIdx in 0 until 45) {
                        currentCoroutineContext().ensureActive()
                        delay(2500L)
                        val pollReq = Request.Builder()
                            .url("$atlasBase/model/prediction/$predictionId")
                            .addHeader("Authorization", "Bearer ${key.trim()}")
                            .get()
                            .build()
                        atlasClient.newCall(pollReq).execute().use { pollRes ->
                            val rawPoll = pollRes.body?.string().orEmpty()
                            if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "AtlasCloud Poll ${pollRes.code}")
                                    throw IllegalStateException("AtlasCloud poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                                }
                                return@use
                            }
                            val rootPoll = JSONObject(rawPoll)
                            val pData = rootPoll.optJSONObject("data") ?: rootPoll
                            val status = pData.optString("status").lowercase()
                            val outputs = pData.optJSONArray("outputs")
                            val candidateUrl = outputs?.optString(0).orEmpty()
                                .ifBlank { pData.optString("output") }
                            if (candidateUrl.startsWith("http", ignoreCase = true) ||
                                status == "succeeded" || status == "completed"
                            ) {
                                videoUrl = candidateUrl
                            } else if (status == "failed" || status == "error") {
                                throw IllegalStateException(
                                    pData.optString("error").ifBlank { "AtlasCloud prediction failed." }
                                )
                            }
                        }
                        if (videoUrl.startsWith("http", ignoreCase = true)) break
                    }
                }

                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("AtlasCloud timed out before returning a playable MP4 URL.")
                }

                onProgressStatus("Downloading rendered MP4 clip…")
                val outFile = File(outDir, "atlas_${System.currentTimeMillis()}_${index}.mp4")
                val dlReq = Request.Builder().url(videoUrl).get().build()
                httpClient.newCall(dlReq).execute().use { dlRes ->
                    if (!dlRes.isSuccessful) {
                        throw IllegalStateException("Failed to download AtlasCloud MP4 (HTTP ${dlRes.code}).")
                    }
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (bytes.size < 1024) {
                        throw IllegalStateException("Downloaded AtlasCloud clip was empty.")
                    }
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "AtlasCloud",
                    modelId = effectiveModel,
                    videoId = predictionId.ifBlank { outFile.nameWithoutExtension }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "AtlasCloud Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to render video via AtlasCloud.")
    }

    suspend fun generateVideoViaKling(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.KLING)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val klingBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.KLING.baseUrl.trimEnd('/')
        val klingClient = clientForAttempt(45L, 40L)
        val targetModel = modelId.trim().ifBlank { AiProvider.KLING.defaultModel }
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )
        val isI2v = sourceImage != null
        val createPath = if (isI2v) "videos/image2video" else "videos/text2video"

        for ((index, rawKey) in keys.withIndex()) {
            val token = if ("|" in rawKey) rawKey.substringAfter("|").trim() else rawKey.trim()
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting task to Kling AI ($targetModel)…")
            try {
                val payload = JSONObject()
                    .put("model_name", targetModel)
                    .put("prompt", translatedPrompt)
                    .put("aspect_ratio", aspectRatio.label)
                    .put("duration", "5")
                if (sourceImage != null) {
                    payload.put("image", encodeBitmapBase64(sourceImage))
                }
                val req = Request.Builder()
                    .url("$klingBase/$createPath")
                    .addHeader("Authorization", "Bearer $token")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var taskId = ""
                var switchKey = false
                klingClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(rawKey, 60_000L, "Kling HTTP ${res.code}")
                            lastError = IllegalStateException("Kling HTTP ${res.code}: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Kling error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    val root = JSONObject(raw)
                    val data = root.optJSONObject("data") ?: root
                    taskId = data.optString("task_id").ifBlank { data.optString("id") }
                }
                if (switchKey) continue
                if (taskId.isBlank()) throw IllegalStateException("Kling returned no task_id.")

                var videoUrl = ""
                onProgressStatus("Rendering AI video on Kling AI…")
                for (poll in 0 until 55) {
                    currentCoroutineContext().ensureActive()
                    delay(2500L)
                    val pollReq = Request.Builder()
                        .url("$klingBase/$createPath/$taskId")
                        .addHeader("Authorization", "Bearer $token")
                        .get()
                        .build()
                    klingClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(rawKey, 60_000L, "Kling Poll ${pollRes.code}")
                                throw IllegalStateException("Kling poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val data = JSONObject(rawPoll).let { it.optJSONObject("data") ?: it }
                        val status = data.optString("task_status").lowercase()
                        val url = data.optJSONObject("task_result")
                            ?.optJSONArray("videos")?.optJSONObject(0)?.optString("url").orEmpty()
                        if (url.startsWith("http", ignoreCase = true) && status in listOf("succeed", "succeeded", "completed")) {
                            videoUrl = url
                        } else if (status == "failed") {
                            throw IllegalStateException(data.optString("task_status_msg").ifBlank { "Kling task failed." })
                        }
                    }
                    if (videoUrl.startsWith("http", ignoreCase = true)) break
                }
                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("Kling timed out before returning MP4 URL.")
                }
                onProgressStatus("Downloading Kling MP4 video…")
                val outFile = File(outDir, "kling_${System.currentTimeMillis()}_$index.mp4")
                httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (!dlRes.isSuccessful || bytes.size < 1024) throw IllegalStateException("Failed to download Kling MP4.")
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(rawKey)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "Kling AI",
                    modelId = targetModel,
                    videoId = taskId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) ApiKeyPoolScheduler.markKeyCooldown(rawKey, 30_000L, "Kling Timeout")
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via Kling AI.")
    }

    suspend fun generateVideoViaRunway(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.RUNWAY)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val runwayBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.RUNWAY.baseUrl.trimEnd('/')
        val runwayClient = clientForAttempt(45L, 40L)
        val targetModel = modelId.trim().ifBlank { AiProvider.RUNWAY.defaultModel }
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )
        val ratioStr = if (aspectRatio == AspectRatioOption.LANDSCAPE_16_9) "1280:720" else "720:1280"

        for ((index, key) in keys.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting task to Runway ($targetModel)…")
            try {
                val payload = JSONObject()
                    .put("model", targetModel)
                    .put("promptText", translatedPrompt.take(1000))
                    .put("ratio", ratioStr)
                    .put("duration", 5)
                val endpointPath = if (sourceImage != null) {
                    payload.put("promptImage", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}")
                    "image_to_video"
                } else {
                    "text_to_video"
                }
                val req = Request.Builder()
                    .url("$runwayBase/$endpointPath")
                    .addHeader("Authorization", "Bearer ${key.trim()}")
                    .addHeader("X-Runway-Version", "2024-11-06")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var taskId = ""
                var switchKey = false
                runwayClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "Runway HTTP ${res.code}")
                            lastError = IllegalStateException("Runway HTTP ${res.code}: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Runway error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    taskId = JSONObject(raw).optString("id")
                }
                if (switchKey) continue
                if (taskId.isBlank()) throw IllegalStateException("Runway returned no task id.")

                var videoUrl = ""
                onProgressStatus("Rendering AI video on Runway…")
                for (poll in 0 until 55) {
                    currentCoroutineContext().ensureActive()
                    delay(2500L)
                    val pollReq = Request.Builder()
                        .url("$runwayBase/tasks/$taskId")
                        .addHeader("Authorization", "Bearer ${key.trim()}")
                        .addHeader("X-Runway-Version", "2024-11-06")
                        .get()
                        .build()
                    runwayClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "Runway Poll ${pollRes.code}")
                                throw IllegalStateException("Runway poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val obj = JSONObject(rawPoll)
                        val status = obj.optString("status").uppercase()
                        val url = obj.optJSONArray("output")?.optString(0).orEmpty()
                        if (status == "SUCCEEDED" && url.startsWith("http", ignoreCase = true)) {
                            videoUrl = url
                        } else if (status == "FAILED") {
                            throw IllegalStateException(obj.optString("failure").ifBlank { "Runway task failed." })
                        }
                    }
                    if (videoUrl.startsWith("http", ignoreCase = true)) break
                }
                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("Runway timed out before returning MP4 URL.")
                }
                onProgressStatus("Downloading Runway MP4 video…")
                val outFile = File(outDir, "runway_${System.currentTimeMillis()}_$index.mp4")
                httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (!dlRes.isSuccessful || bytes.size < 1024) throw IllegalStateException("Failed to download Runway MP4.")
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "Runway",
                    modelId = targetModel,
                    videoId = taskId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "Runway Timeout")
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via Runway.")
    }

    suspend fun generateVideoViaFalAi(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.FAL_AI)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val rawFalBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.FAL_AI.baseUrl.trimEnd('/')
        val falBase = rawFalBase.replace("://fal.run", "://queue.fal.run")
        val falClient = clientForAttempt(45L, 40L)
        val candidateFalModels = if (sourceImage != null) {
            listOfNotNull(
                modelId.trim().takeUnless { it.isBlank() || "flux" in it.lowercase() || "text-to-video" in it.lowercase() },
                "fal-ai/kling-video/v1.6/standard/image-to-video",
                "fal-ai/minimax/video-01/image-to-video",
                "fal-ai/luma-dream-machine/image-to-video"
            ).distinct()
        } else {
            listOf(
                "fal-ai/kling-video/v1.6/standard/text-to-video",
                "fal-ai/minimax/video-01",
                "fal-ai/luma-dream-machine"
            )
        }
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )

        for ((index, key) in keys.withIndex()) {
            var moveNextKey = false
            for (targetModel in candidateFalModels) {
                currentCoroutineContext().ensureActive()
                onProgressStatus("Submitting video to fal.ai (${targetModel.substringAfterLast('/')})…")
                try {
                    val payload = JSONObject()
                        .put("prompt", translatedPrompt)
                        .put("aspect_ratio", aspectRatio.label)
                    if (sourceImage != null) {
                        payload.put("image_url", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}")
                    }
                    val req = Request.Builder()
                        .url("$falBase/$targetModel")
                        .addHeader("Authorization", "Key ${key.trim()}")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    var statusUrl = ""
                    var responseUrl = ""
                    var directVideoUrl = ""
                    var requestId = ""
                    var tryNextModel = false
                    falClient.newCall(req).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                            if (res.code == 404 || (res.code == 422 && "model" in raw.lowercase())) {
                                lastError = IllegalStateException("fal.ai $targetModel unavailable (${res.code})")
                                tryNextModel = true
                                return@use
                            }
                            if (res.code in listOf(401, 402, 403, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "fal.ai HTTP ${res.code}")
                                lastError = IllegalStateException("fal.ai HTTP ${res.code}: ${extractApiMessage(raw)}")
                                moveNextKey = true
                                return@use
                            }
                            lastError = IllegalStateException("fal.ai error (${res.code}): ${extractApiMessage(raw)}")
                            tryNextModel = true
                            return@use
                        }
                        val root = JSONObject(raw)
                        statusUrl = root.optString("status_url")
                        responseUrl = root.optString("response_url")
                        requestId = root.optString("request_id").ifBlank {
                            statusUrl.substringBeforeLast("/status").substringAfterLast("/")
                        }
                        directVideoUrl = root.optJSONObject("video")?.optString("url").orEmpty()
                    }
                    if (moveNextKey) break
                    if (tryNextModel) continue

                    var videoUrl = directVideoUrl
                    if (videoUrl.isBlank() && statusUrl.startsWith("http", ignoreCase = true)) {
                        onProgressStatus("Rendering AI video on fal.ai…")
                        for (poll in 0 until 50) {
                            currentCoroutineContext().ensureActive()
                            delay(2500L)
                            val pollReq = Request.Builder()
                                .url(statusUrl)
                                .addHeader("Authorization", "Key ${key.trim()}")
                                .get()
                                .build()
                            falClient.newCall(pollReq).execute().use { pollRes ->
                                val rawPoll = pollRes.body?.string().orEmpty()
                                if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                    if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                        ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "fal.ai Poll ${pollRes.code}")
                                        throw IllegalStateException("fal.ai poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                                    }
                                    return@use
                                }
                                val st = JSONObject(rawPoll)
                                val state = st.optString("status").uppercase()
                                if (state == "COMPLETED") {
                                    val targetResUrl = responseUrl.ifBlank { statusUrl.removeSuffix("/status") }
                                    falClient.newCall(
                                        Request.Builder().url(targetResUrl).addHeader("Authorization", "Key ${key.trim()}").get().build()
                                    ).execute().use { resObj ->
                                        if (resObj.isSuccessful) {
                                            val rJson = JSONObject(resObj.body?.string().orEmpty())
                                            videoUrl = rJson.optJSONObject("video")?.optString("url").orEmpty()
                                                .ifBlank { rJson.optJSONObject("output")?.optString("url").orEmpty() }
                                        }
                                    }
                                } else if (state == "FAILED") {
                                    throw IllegalStateException("fal.ai render failed.")
                                }
                            }
                            if (videoUrl.startsWith("http", ignoreCase = true)) break
                        }
                    }
                    if (!videoUrl.startsWith("http", ignoreCase = true)) {
                        throw IllegalStateException("fal.ai timed out before returning MP4 URL.")
                    }
                    onProgressStatus("Downloading fal.ai MP4 video…")
                    val outFile = File(outDir, "fal_${System.currentTimeMillis()}_$index.mp4")
                    httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                        val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                        if (!dlRes.isSuccessful || bytes.size < 1024) throw IllegalStateException("Failed to download fal.ai MP4.")
                        outFile.writeBytes(bytes)
                    }
                    ApiKeyPoolScheduler.recordKeySuccess(key)
                    return@withContext GeneratedVideoResult(
                        filePath = outFile.absolutePath,
                        providerName = "fal.ai",
                        modelId = targetModel,
                        videoId = requestId.ifBlank { outFile.nameWithoutExtension }
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isTimeoutOrNetworkError(e)) {
                        ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "fal.ai Timeout")
                        moveNextKey = true
                    }
                    lastError = e
                    if (moveNextKey) break
                }
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via fal.ai.")
    }

    suspend fun generateVideoViaFreeModel(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.FREEMODEL_VIDEO)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val fmBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.FREEMODEL_VIDEO.baseUrl.trimEnd('/')
        val fmClient = clientForAttempt(75L, 65L)
        val targetModel = modelId.trim().ifBlank { AiProvider.FREEMODEL_VIDEO.defaultModel }
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )
        val sizeParam = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9, AspectRatioOption.LANDSCAPE_5_4,
            AspectRatioOption.LANDSCAPE_4_1, AspectRatioOption.LANDSCAPE_8_1 -> "1280x720"
            AspectRatioOption.SQUARE_1_1 -> "1024x1024"
            else -> "720x1280"
        }
        val imageBytes = sourceImage?.let { bmp ->
            ByteArrayOutputStream().use { baos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                baos.toByteArray()
            }
        }

        for ((index, key) in keys.withIndex()) {
            val cleanKey = key.trim()
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting video to FreeModel ($targetModel)…")
            try {
                val formBuilder = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("model", targetModel)
                    .addFormDataPart("prompt", translatedPrompt)
                    .addFormDataPart("size", sizeParam)
                    .addFormDataPart("seconds", "8")
                if (imageBytes != null && imageBytes.isNotEmpty()) {
                    formBuilder.addFormDataPart(
                        "input_reference",
                        "reference.jpg",
                        imageBytes.toRequestBody("image/jpeg".toMediaType())
                    )
                }
                val createReq = Request.Builder()
                    .url("$fmBase/videos")
                    .addHeader("Authorization", "Bearer $cleanKey")
                    .post(formBuilder.build())
                    .build()

                var videoId = ""
                var directVideoUrl = ""
                var moveToNextKey = false

                fmClient.newCall(createReq).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) ||
                            isInsufficientBalanceOrQuota(res.code, raw)
                        ) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "FreeModel Video HTTP ${res.code}")
                            lastError = IllegalStateException("FreeModel Video HTTP ${res.code}: ${extractApiMessage(raw)}")
                            moveToNextKey = true
                            return@use
                        }
                        throw IllegalStateException("FreeModel Video error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    val root = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
                    val data = root.optJSONObject("data") ?: root
                    videoId = data.optString("id").ifBlank { root.optString("id") }
                    directVideoUrl = data.optString("video_url").ifBlank {
                        data.optString("url").ifBlank { root.optString("video_url") }
                    }
                }
                if (moveToNextKey) continue
                if (videoId.isBlank() && !directVideoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("FreeModel returned no video id.")
                }

                var resolvedStatusUrl = directVideoUrl
                var isCompleted = directVideoUrl.startsWith("http", ignoreCase = true)
                if (!isCompleted && videoId.isNotBlank()) {
                    onProgressStatus("Rendering AI video on FreeModel ($targetModel)…")
                    for (pollIdx in 0 until 75) {
                        currentCoroutineContext().ensureActive()
                        delay(3000L)
                        val pollReq = Request.Builder()
                            .url("$fmBase/videos/$videoId")
                            .addHeader("Authorization", "Bearer $cleanKey")
                            .get()
                            .build()
                        fmClient.newCall(pollReq).execute().use { pollRes ->
                            val rawPoll = pollRes.body?.string().orEmpty()
                            if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                if (pollRes.code in listOf(401, 402, 403, 404, 429) ||
                                    isInsufficientBalanceOrQuota(pollRes.code, rawPoll)
                                ) {
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "FreeModel Poll ${pollRes.code}")
                                    throw IllegalStateException("FreeModel Video poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                                }
                                return@use
                            }
                            val pData = JSONObject(rawPoll).let { it.optJSONObject("data") ?: it }
                            val status = pData.optString("status").lowercase()
                            val urlField = pData.optString("video_url").ifBlank {
                                pData.optString("url").ifBlank { pData.optString("output") }
                            }
                            if (status in listOf("completed", "succeeded", "done", "ready")) {
                                resolvedStatusUrl = urlField
                                isCompleted = true
                            } else if (status in listOf("failed", "error", "cancelled")) {
                                val errMsg = pData.optJSONObject("error")?.optString("message")
                                    ?: pData.optString("error").ifBlank { "FreeModel video generation failed." }
                                throw IllegalStateException(errMsg)
                            }
                        }
                        if (isCompleted) break
                    }
                }
                if (!isCompleted) {
                    throw IllegalStateException("FreeModel video render timed out waiting for completion.")
                }

                onProgressStatus("Downloading FreeModel MP4 clip…")
                val outFile = File(outDir, "fm_${System.currentTimeMillis()}_$index.mp4")
                var downloaded = false
                if (videoId.isNotBlank()) {
                    val contentReq = Request.Builder()
                        .url("$fmBase/videos/$videoId/content")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    httpClient.newCall(contentReq).execute().use { dlRes ->
                        val cType = dlRes.header("Content-Type").orEmpty().lowercase()
                        val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                        if (dlRes.isSuccessful && bytes.size > 2048 && !cType.contains("application/json")) {
                            outFile.writeBytes(bytes)
                            downloaded = true
                        }
                    }
                }
                if (!downloaded && resolvedStatusUrl.startsWith("http", ignoreCase = true)) {
                    val urlReq = Request.Builder()
                        .url(resolvedStatusUrl)
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    httpClient.newCall(urlReq).execute().use { dlRes ->
                        val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                        if (dlRes.isSuccessful && bytes.size > 2048) {
                            outFile.writeBytes(bytes)
                            downloaded = true
                        }
                    }
                }
                if (!downloaded || outFile.length() < 2048L) {
                    throw IllegalStateException("Failed to download FreeModel MP4 clip.")
                }

                ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "FreeModel Video",
                    modelId = targetModel,
                    videoId = videoId.ifBlank { outFile.nameWithoutExtension }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 30_000L, "FreeModel Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via FreeModel Video.")
    }

    suspend fun generateVideoViaGeminiVeo(
        context: Context,
        apiKeys: List<String>,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = ApiKeyPoolScheduler.prioritizeKeys(apiKeys)
        if (keys.isEmpty()) throw MissingOrInvalidApiKeyException("No active Gemini key for Veo.")
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        val veoClient = clientForAttempt(38L, 32L)
        val geminiBase = fallbackSettings?.endpointFor(AiProvider.GEMINI) ?: GEMINI_BASE
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = keys,
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )
        val ratioParam = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> "16:9"
            else -> "9:16"
        }
        val instanceObj = JSONObject().put("prompt", translatedPrompt)
        if (sourceImage != null) {
            instanceObj.put(
                "image",
                JSONObject()
                    .put("bytesBase64Encoded", encodeBitmapBase64(sourceImage))
                    .put("mimeType", "image/jpeg")
            )
        }
        val bodyStr = JSONObject()
            .put("instances", JSONArray().put(instanceObj))
            .put("parameters", JSONObject().put("aspectRatio", ratioParam))
            .toString()

        var lastError: Exception? = null
        val fallbackVeoModels = listOf(
            "veo-3.0-generate-preview",
            "veo-3.0-fast-generate-preview",
            "veo-3.0-generate-001",
            "veo-3.0-fast-generate-001",
            "veo-2.0-generate-001"
        )
        val unavailableVeoModels = mutableSetOf<String>()

        fun discoverLiveVeoModelsForKey(cleanKey: String): List<String> = runCatching {
            val req = Request.Builder()
                .url("$geminiBase/models")
                .addHeader("x-goog-api-key", cleanKey)
                .get()
                .build()
            clientForAttempt(10L, 10L).newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching emptyList()
                val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("models") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name").removePrefix("models/")
                        if ("veo" !in name.lowercase()) continue
                        val methods = obj.optJSONArray("supportedGenerationMethods")
                        val supportsLongRunning = methods == null || (0 until methods.length()).any { idx ->
                            val m = methods.optString(idx)
                            m.equals("predictLongRunning", ignoreCase = true) || m.equals("generateVideo", ignoreCase = true)
                        }
                        if (supportsLongRunning) add(name)
                    }
                }
            }
        }.getOrDefault(emptyList())

        for ((idx, key) in keys.withIndex()) {
            val cleanKey = key.trim()
            val candidateVeoModels = (discoverLiveVeoModelsForKey(cleanKey) + fallbackVeoModels)
                .distinct()
                .filter { it !in unavailableVeoModels }
            var moveToNextKey = false
            for (veoModel in candidateVeoModels) {
                currentCoroutineContext().ensureActive()
                onProgressStatus("Generating video via Google Veo ($veoModel)...")
                val req = Request.Builder()
                    .url("$geminiBase/models/$veoModel:predictLongRunning")
                    .addHeader("x-goog-api-key", cleanKey)
                    .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                var opName: String? = null
                try {
                    veoClient.newCall(req).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                            val lowerRaw = raw.lowercase()
                            lastError = IllegalStateException("Veo $veoModel HTTP ${res.code}: ${extractApiMessage(raw)}")
                            if (res.code == 404 || "not found" in lowerRaw || "not supported for predictlongrunning" in lowerRaw) {
                                unavailableVeoModels.add(veoModel)
                            }
                            if (res.code in listOf(401, 402, 403, 408, 429, 504) ||
                                isInsufficientBalanceOrQuota(res.code, raw) ||
                                "paid tier" in lowerRaw ||
                                "billing" in lowerRaw
                            ) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "Veo HTTP ${res.code}")
                                moveToNextKey = true
                            }
                            return@use
                        }
                        opName = JSONObject(raw).optString("name").takeIf { it.isNotBlank() }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isTimeoutOrNetworkError(e)) {
                        ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "Veo Timeout")
                        moveToNextKey = true
                    }
                    lastError = e
                }
                if (moveToNextKey) break
                val activeOp = opName ?: continue

                onProgressStatus("Rendering video with Google Veo ($veoModel)...")
                var pollFatalStop = false
                for (pollIdx in 0 until 24) {
                    currentCoroutineContext().ensureActive()
                    delay(3000L)
                    val pollReq = Request.Builder()
                        .url("$geminiBase/$activeOp")
                        .addHeader("x-goog-api-key", cleanKey)
                        .get()
                        .build()
                    var videoUri: String? = null
                    try {
                        veoClient.newCall(pollReq).execute().use { pollRes ->
                            val rawPoll = pollRes.body?.string().orEmpty()
                            if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "Veo Poll ${pollRes.code}")
                                    lastError = IllegalStateException("Veo poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                                    pollFatalStop = true
                                }
                                return@use
                            }
                            val root = JSONObject(rawPoll)
                            if (!root.optBoolean("done", false)) return@use
                            val opErr = root.optJSONObject("error")
                            if (opErr != null) {
                                val opMsg = SecretRedactor.sanitize(opErr.optString("message").ifBlank { "Google Veo operation failed." })
                                lastError = IllegalStateException(opMsg)
                                pollFatalStop = true
                                return@use
                            }
                            val samples = root.optJSONObject("response")
                                ?.optJSONObject("generateVideoResponse")
                                ?.optJSONArray("generatedSamples")
                            videoUri = samples?.optJSONObject(0)?.optJSONObject("video")?.optString("uri")
                            if (videoUri.isNullOrBlank()) {
                                pollFatalStop = true
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isTimeoutOrNetworkError(e)) {
                            lastError = e
                        }
                    }
                    if (pollFatalStop) break
                    val readyUri = videoUri
                    if (!readyUri.isNullOrBlank()) {
                        val dlReq = Request.Builder()
                            .url(readyUri)
                            .addHeader("x-goog-api-key", cleanKey)
                            .get()
                            .build()
                        val outFile = File(outDir, "veo_${System.currentTimeMillis()}_$idx.mp4")
                        httpClient.newCall(dlReq).execute().use { dlRes ->
                            val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                            if (dlRes.isSuccessful && bytes.size > 2048) {
                                outFile.writeBytes(bytes)
                                ApiKeyPoolScheduler.recordKeySuccess(key)
                                return@withContext GeneratedVideoResult(
                                    filePath = outFile.absolutePath,
                                    providerName = "Google Veo",
                                    modelId = veoModel,
                                    videoId = activeOp
                                )
                            }
                        }
                    }
                }
            }
        }
        throw lastError ?: IllegalStateException("Google Veo could not generate video with current Gemini key tier.")
    }

    suspend fun generateVideoViaKieAi(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        sourceImage: Bitmap? = null,
        aspectRatio: AspectRatioOption = AspectRatioOption.LANDSCAPE_16_9,
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.KIE_AI)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val kieBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.KIE_AI.baseUrl.trimEnd('/')
        val kieClient = clientForAttempt(45L, 40L)
        val effectiveModel = modelId.trim()
            .takeIf { it == "ltx/2-5-fast-text-to-video" || it == "veo-3-1" }
            ?: "ltx/2-5-fast-text-to-video"
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = fallbackSettings?.allGeminiKeys().orEmpty(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = if (sourceImage != null) 1 else 0,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )
        val ratioParam = when (aspectRatio) {
            AspectRatioOption.PORTRAIT_9_16, AspectRatioOption.PORTRAIT_3_4, AspectRatioOption.PORTRAIT_4_5 -> "9:16"
            AspectRatioOption.SQUARE_1_1 -> "1:1"
            else -> "16:9"
        }

        for ((index, key) in keys.withIndex()) {
            val cleanKey = key.trim()
            currentCoroutineContext().ensureActive()
            onProgressStatus("Submitting video to Kie AI ($effectiveModel)…")
            try {
                val inputObj = if (effectiveModel == "veo-3-1") {
                    JSONObject()
                        .put("prompt", translatedPrompt)
                        .put("aspect_ratio", ratioParam)
                } else {
                    JSONObject()
                        .put("prompt", translatedPrompt)
                        .put("resolution", "1080p")
                        .put("fps", 24)
                        .put("duration", 10)
                        .put("aspect_ratio", ratioParam)
                }
                if (sourceImage != null) {
                    inputObj.put("image_url", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImage)}")
                }
                val payload = JSONObject()
                    .put("model", effectiveModel)
                    .put("input", inputObj)
                    .toString()
                val req = Request.Builder()
                    .url("$kieBase/api/v1/jobs/createTask")
                    .addHeader("Authorization", "Bearer $cleanKey")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var taskId = ""
                var switchKey = false
                kieClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    val root = runCatching { JSONObject(raw) }.getOrNull()
                    val logicalCode = root?.optInt("code", res.code) ?: res.code
                    val logicalMsg = root?.optString("msg").orEmpty().ifBlank { extractApiMessage(raw) }
                    if (!res.isSuccessful || (logicalCode !in 200..299 && logicalCode != 0) || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) ||
                            logicalCode in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) ||
                            isInsufficientBalanceOrQuota(res.code, raw)
                        ) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "Kie AI HTTP ${res.code}/$logicalCode")
                            lastError = IllegalStateException("Kie AI $effectiveModel HTTP ${res.code} ($logicalCode): $logicalMsg")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Kie AI $effectiveModel error ($logicalCode): $logicalMsg")
                    }
                    taskId = root?.optJSONObject("data")?.optString("taskId").orEmpty()
                        .ifBlank { root?.optString("taskId").orEmpty() }
                }
                if (switchKey) continue
                if (taskId.isBlank()) throw IllegalStateException("Kie AI returned no taskId for $effectiveModel.")

                var videoUrl = ""
                onProgressStatus("Rendering AI video on Kie AI ($effectiveModel)…")
                for (pollIdx in 0 until 65) {
                    currentCoroutineContext().ensureActive()
                    delay(2500L)
                    val pollReq = Request.Builder()
                        .url("$kieBase/api/v1/jobs/recordInfo?taskId=${URLEncoder.encode(taskId, "UTF-8")}")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    kieClient.newCall(pollReq).execute().use { pollRes ->
                        val rawPoll = pollRes.body?.string().orEmpty()
                        if (!pollRes.isSuccessful || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                            if (pollRes.code in listOf(401, 402, 403, 404, 429) || isInsufficientBalanceOrQuota(pollRes.code, rawPoll)) {
                                ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "Kie AI Poll ${pollRes.code}")
                                throw IllegalStateException("Kie AI poll HTTP ${pollRes.code}: ${extractApiMessage(rawPoll)}")
                            }
                            return@use
                        }
                        val pData = JSONObject(rawPoll).let { it.optJSONObject("data") ?: it }
                        val state = pData.optString("state").lowercase()
                        when (state) {
                            "fail" -> {
                                val failCode = pData.optString("failCode").orEmpty()
                                val failMsg = pData.optString("failMsg").orEmpty().ifBlank { "Kie AI task failed." }
                                throw IllegalStateException("Kie AI $effectiveModel failed${if (failCode.isNotBlank()) " ($failCode)" else ""}: $failMsg")
                            }
                            "success" -> {
                                videoUrl = extractKieTaskResultUrls(pData).firstOrNull().orEmpty()
                                if (videoUrl.isBlank()) {
                                    throw IllegalStateException("Kie AI reported success without resultUrls.")
                                }
                            }
                        }
                    }
                    if (videoUrl.startsWith("http", ignoreCase = true)) break
                }
                if (!videoUrl.startsWith("http", ignoreCase = true)) {
                    throw IllegalStateException("Kie AI timed out waiting for MP4 output ($taskId).")
                }

                onProgressStatus("Downloading Kie AI MP4 clip…")
                val outFile = File(outDir, "kie_${System.currentTimeMillis()}_$index.mp4")
                httpClient.newCall(Request.Builder().url(videoUrl).get().build()).execute().use { dlRes ->
                    val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                    if (!dlRes.isSuccessful || bytes.size < 1024) {
                        throw IllegalStateException("Failed to download Kie AI MP4 (HTTP ${dlRes.code}).")
                    }
                    outFile.writeBytes(bytes)
                }
                ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                return@withContext GeneratedVideoResult(
                    filePath = outFile.absolutePath,
                    providerName = "Kie AI",
                    modelId = effectiveModel,
                    videoId = taskId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 30_000L, "Kie AI Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via Kie AI.")
    }

    private fun extractKieTaskResultUrls(dataObj: JSONObject?): List<String> {
        if (dataObj == null) return emptyList()
        val urls = mutableListOf<String>()
        val directArr = dataObj.optJSONArray("resultUrls")
        if (directArr != null) {
            for (i in 0 until directArr.length()) {
                val u = directArr.optString(i).trim()
                if (u.startsWith("http", ignoreCase = true)) urls.add(u)
            }
        }
        val resultJsonRaw = dataObj.optString("resultJson").trim()
        if (resultJsonRaw.startsWith("{")) {
            val rj = runCatching { JSONObject(resultJsonRaw) }.getOrNull()
            val arr = rj?.optJSONArray("resultUrls")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val u = arr.optString(i).trim()
                    if (u.startsWith("http", ignoreCase = true)) urls.add(u)
                }
            }
            rj?.optString("videoUrl")?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { urls.add(it) }
            rj?.optString("imageUrl")?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { urls.add(it) }
        }
        return urls.distinct()
    }

    private suspend fun attemptKieAiImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String,
        sourceImages: List<Bitmap>,
        aspectRatio: AspectRatioOption,
        resolution: String = "2K"
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        val resNorm = when {
            resolution.equals("4K", ignoreCase = true) || resolution.equals("8K", ignoreCase = true) -> "2k"
            resolution.equals("1K", ignoreCase = true) -> "1k"
            else -> "2k"
        }
        val ratioNorm = when (aspectRatio) {
            AspectRatioOption.PORTRAIT_9_16 -> "9:16"
            AspectRatioOption.LANDSCAPE_16_9 -> "16:9"
            AspectRatioOption.LANDSCAPE_4_3 -> "4:3"
            AspectRatioOption.PORTRAIT_3_4, AspectRatioOption.PORTRAIT_4_5 -> "3:4"
            else -> "1:1"
        }
        val inputObj = JSONObject()
            .put("prompt", prompt.take(2500))
            .put("resolution", resNorm)
            .put("aspect_ratio", ratioNorm)
        if (sourceImages.isNotEmpty()) {
            val urls = JSONArray()
            sourceImages.take(4).forEach { bmp ->
                urls.put("data:image/jpeg;base64,${encodeBitmapBase64(bmp)}")
            }
            inputObj.put("image_input", urls)
        }
        val bodyStr = JSONObject()
            .put("model", "kling-4-0/image")
            .put("input", inputObj)
            .toString()
        val req = Request.Builder()
            .url("$cleanBase/api/v1/jobs/createTask")
            .addHeader("Authorization", "Bearer $cleanKey")
            .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        var taskId = ""
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val root = runCatching { JSONObject(raw) }.getOrNull()
            val logicalCode = root?.optInt("code", res.code) ?: res.code
            if (!res.isSuccessful || (logicalCode !in 200..299 && logicalCode != 0) || isInsufficientBalanceOrQuota(res.code, raw)) {
                if (res.code in listOf(401, 402, 403, 429) || logicalCode in listOf(401, 402, 403, 429) || isInsufficientBalanceOrQuota(res.code, raw)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 45_000L, "Kie Image HTTP ${res.code}/$logicalCode")
                }
                throw IllegalStateException("Kie AI Image HTTP ${res.code} ($logicalCode): ${root?.optString("msg").orEmpty().ifBlank { extractApiMessage(raw) }}")
            }
            taskId = root?.optJSONObject("data")?.optString("taskId").orEmpty()
                .ifBlank { root?.optString("taskId").orEmpty() }
        }
        if (taskId.isBlank()) return null
        repeat(28) {
            currentCoroutineContext().ensureActive()
            delay(1800L)
            val pollReq = Request.Builder()
                .url("$cleanBase/api/v1/jobs/recordInfo?taskId=${URLEncoder.encode(taskId, "UTF-8")}")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            client.newCall(pollReq).execute().use { pRes ->
                val rawP = pRes.body?.string().orEmpty()
                if (!pRes.isSuccessful) {
                    if (pRes.code in listOf(401, 402, 403, 404, 429)) {
                        throw IllegalStateException("Kie AI image poll HTTP ${pRes.code}")
                    }
                    return@use
                }
                val d = JSONObject(rawP).let { it.optJSONObject("data") ?: it }
                val state = d.optString("state").lowercase()
                if (state == "fail") {
                    throw IllegalStateException("Kie AI image failed: ${d.optString("failMsg").ifBlank { d.optString("failCode") }}")
                }
                if (state == "success") {
                    val url = extractKieTaskResultUrls(d).firstOrNull().orEmpty()
                    if (url.startsWith("http", ignoreCase = true)) {
                        return downloadBitmapFromUrl(url)
                    }
                }
            }
        }
        return null
    }

    suspend fun generateVideoViaGeminiOmniFlash(
        context: Context,
        apiKeys: List<String>,
        prompt: String,
        sourceImages: List<Bitmap> = emptyList(),
        videoBytes: ByteArray? = null,
        videoMimeType: String = "video/mp4",
        aspectRatio: AspectRatioOption = AspectRatioOption.LANDSCAPE_16_9,
        resolution: String = "720p",
        durationSec: Int = 5,
        previousInteractionId: String = "",
        customEndpoint: String = "",
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.GEMINI_OMNI_FLASH)
        val outDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        var lastError: Exception? = null
        val omniBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.GEMINI_OMNI_FLASH.baseUrl.trimEnd('/')
        val omniClient = clientForAttempt(150L, 120L)
        val clampedDuration = durationSec.coerceIn(3, 10)
        val safeResolution = if (resolution.equals("1080p", ignoreCase = true) || "1080p" in prompt.lowercase()) {
            "1080p"
        } else "720p"
        val ratioParam = when (aspectRatio) {
            AspectRatioOption.PORTRAIT_9_16, AspectRatioOption.PORTRAIT_3_4, AspectRatioOption.PORTRAIT_4_5 -> "9:16"
            AspectRatioOption.SQUARE_1_1 -> "1:1"
            else -> "16:9"
        }
        val clippedFrames = sourceImages.take(6)
        val translatedPrompt = translateBurmeseVisualPromptToEnglish(
            keys = (fallbackSettings?.allGeminiKeys().orEmpty() + keys).distinct(),
            fallbackSettings = fallbackSettings,
            rawPrompt = prompt,
            sourceCount = clippedFrames.size,
            designEditMode = false,
            onProgressStatus = onProgressStatus
        )

        for ((index, key) in keys.withIndex()) {
            val cleanKey = key.trim()
            currentCoroutineContext().ensureActive()
            onProgressStatus("Generating video via Gemini Omni Flash (${clampedDuration}s · $safeResolution)…")
            try {
                // Strictly omit unsupported fields (system_instruction, temperature, top_p, stop_sequences, negative_prompt)
                val body = JSONObject().put("model", "gemini-omni-1.2-flash")
                if (previousInteractionId.isNotBlank()) {
                    body.put("previous_interaction_id", previousInteractionId)
                }

                val hasMediaInputs = clippedFrames.isNotEmpty() || (videoBytes != null && videoBytes.isNotEmpty())
                if (!hasMediaInputs) {
                    body.put("input", translatedPrompt)
                } else {
                    val parts = JSONArray()
                    clippedFrames.forEach { frame ->
                        parts.put(
                            JSONObject()
                                .put("type", "image")
                                .put("data", encodeBitmapBase64(frame))
                                .put("mime_type", "image/jpeg")
                        )
                    }
                    if (videoBytes != null && videoBytes.isNotEmpty()) {
                        parts.put(
                            JSONObject()
                                .put("type", "video")
                                .put("data", Base64.encodeToString(videoBytes, Base64.NO_WRAP))
                                .put("mime_type", videoMimeType)
                        )
                    }
                    val textPrompt = if (clippedFrames.size == 2 && previousInteractionId.isBlank() && videoBytes == null) {
                        "Interpolate smoothly from the first keyframe as start frame to the second keyframe as end frame: $translatedPrompt"
                    } else {
                        translatedPrompt
                    }
                    parts.put(JSONObject().put("type", "text").put("text", textPrompt))
                    body.put("input", parts)
                }

                val useUriDelivery = safeResolution == "1080p" || clampedDuration >= 7
                val respFmt = JSONObject()
                    .put("type", "video")
                    .put("aspect_ratio", ratioParam)
                    .put("resolution", safeResolution)
                    .put("duration", clampedDuration)
                if (useUriDelivery) {
                    respFmt.put("delivery", "uri")
                    body.put("store", true)
                }
                body.put("response_format", respFmt)

                val req = Request.Builder()
                    .url("$omniBase/interactions")
                    .addHeader("x-goog-api-key", cleanKey)
                    .addHeader("Api-Revision", ByokVaultRepository.GEMINI_INTERACTIONS_API_REVISION)
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var rawResp = ""
                var switchKey = false
                omniClient.newCall(req).execute().use { res ->
                    rawResp = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, rawResp)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, rawResp)) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 45_000L, "Omni Flash HTTP ${res.code}")
                            lastError = IllegalStateException("Gemini Omni Flash HTTP ${res.code}: ${extractApiMessage(rawResp)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Gemini Omni Flash error (${res.code}): ${extractApiMessage(rawResp)}")
                    }
                }
                if (switchKey) continue

                val root = JSONObject(rawResp)
                val interactionId = root.optString("id").trim()
                val outFile = File(outDir, "omni_${System.currentTimeMillis()}_$index.mp4")

                val inlineVideoB64 = extractOmniInlineVideoBase64(root)
                if (inlineVideoB64.isNotBlank()) {
                    val decoded = Base64.decode(inlineVideoB64.substringAfter("base64,", inlineVideoB64), Base64.DEFAULT)
                    if (decoded.size > 1024) {
                        outFile.writeBytes(decoded)
                        ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                        return@withContext GeneratedVideoResult(
                            filePath = outFile.absolutePath,
                            providerName = "Gemini Omni Flash",
                            modelId = "gemini-omni-1.2-flash",
                            videoId = interactionId.ifBlank { outFile.nameWithoutExtension },
                            interactionId = interactionId
                        )
                    }
                }

                val fileOrUri = extractOmniVideoFileOrUri(root)
                if (fileOrUri.isNotBlank()) {
                    onProgressStatus("Waiting for Gemini Omni Flash file processing…")
                    val readyBytes = awaitAndDownloadGeminiFileVideo(
                        client = omniClient,
                        geminiBase = omniBase,
                        apiKey = cleanKey,
                        fileIdOrUri = fileOrUri
                    )
                    if (readyBytes.size > 1024) {
                        outFile.writeBytes(readyBytes)
                        ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                        return@withContext GeneratedVideoResult(
                            filePath = outFile.absolutePath,
                            providerName = "Gemini Omni Flash",
                            modelId = "gemini-omni-1.2-flash",
                            videoId = interactionId.ifBlank { outFile.nameWithoutExtension },
                            interactionId = interactionId
                        )
                    }
                }
                throw IllegalStateException("Gemini Omni Flash returned no MP4 bytes or file URI.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 30_000L, "Omni Flash Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to generate video via Gemini Omni Flash.")
    }

    private fun extractOmniInlineVideoBase64(root: JSONObject): String {
        val steps = root.optJSONArray("steps")
        if (steps != null) {
            for (s in 0 until steps.length()) {
                val step = steps.optJSONObject(s) ?: continue
                if (!step.optString("type").equals("model_output", ignoreCase = true)) continue
                val content = step.optJSONArray("content") ?: continue
                for (c in 0 until content.length()) {
                    val part = content.optJSONObject(c) ?: continue
                    val mime = part.optString("mime_type").ifBlank { part.optString("mimeType") }
                    if (part.optString("type").equals("video", ignoreCase = true) || mime.startsWith("video/", ignoreCase = true)) {
                        val b64 = part.optString("data")
                            .ifBlank { part.optJSONObject("inline_data")?.optString("data").orEmpty() }
                            .ifBlank { part.optJSONObject("video")?.optString("data").orEmpty() }
                        if (b64.isNotBlank()) return b64
                    }
                }
            }
        }
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val mime = item.optString("mime_type").ifBlank { item.optString("mimeType") }
                if (item.optString("type").equals("video", ignoreCase = true) || mime.startsWith("video/", ignoreCase = true)) {
                    val b64 = item.optString("data")
                        .ifBlank { item.optJSONObject("inline_data")?.optString("data").orEmpty() }
                        .ifBlank { item.optJSONObject("video")?.optString("data").orEmpty() }
                    if (b64.isNotBlank()) return b64
                }
            }
        }
        return ""
    }

    private fun extractOmniVideoFileOrUri(root: JSONObject): String {
        val steps = root.optJSONArray("steps")
        if (steps != null) {
            for (s in 0 until steps.length()) {
                val step = steps.optJSONObject(s) ?: continue
                if (!step.optString("type").equals("model_output", ignoreCase = true)) continue
                val content = step.optJSONArray("content") ?: continue
                for (c in 0 until content.length()) {
                    val part = content.optJSONObject(c) ?: continue
                    val u = part.optString("uri")
                        .ifBlank { part.optString("file_id") }
                        .ifBlank { part.optString("fileId") }
                        .ifBlank { part.optJSONObject("file")?.optString("name").orEmpty() }
                        .ifBlank { part.optJSONObject("file")?.optString("uri").orEmpty() }
                        .ifBlank { part.optString("url") }
                    if (u.isNotBlank()) return u
                }
            }
        }
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val u = item.optString("uri")
                    .ifBlank { item.optString("file_id") }
                    .ifBlank { item.optString("fileId") }
                    .ifBlank { item.optJSONObject("file")?.optString("name").orEmpty() }
                    .ifBlank { item.optJSONObject("file")?.optString("uri").orEmpty() }
                    .ifBlank { item.optString("url") }
                if (u.isNotBlank()) return u
            }
        }
        return ""
    }

    private suspend fun awaitAndDownloadGeminiFileVideo(
        client: OkHttpClient,
        geminiBase: String,
        apiKey: String,
        fileIdOrUri: String
    ): ByteArray {
        val base = geminiBase.trimEnd('/')
        val cleanId = when {
            fileIdOrUri.contains("/files/") -> fileIdOrUri.substringAfter("/files/").substringBefore(":").substringBefore("?")
            fileIdOrUri.startsWith("files/") -> fileIdOrUri.removePrefix("files/").substringBefore(":")
            !fileIdOrUri.startsWith("http", ignoreCase = true) -> fileIdOrUri.trim()
            else -> ""
        }
        if (cleanId.isNotBlank()) {
            repeat(30) {
                currentCoroutineContext().ensureActive()
                val statusReq = Request.Builder()
                    .url("$base/files/$cleanId")
                    .addHeader("x-goog-api-key", apiKey)
                    .get()
                    .build()
                var isActive = false
                client.newCall(statusReq).execute().use { res ->
                    if (res.isSuccessful) {
                        val fObj = JSONObject(res.body?.string().orEmpty())
                        val st = fObj.optString("state").uppercase()
                        if (st == "FAILED") {
                            throw IllegalStateException("Gemini Omni Flash file processing failed ($cleanId).")
                        }
                        if (st == "ACTIVE" || st.isBlank()) {
                            isActive = true
                        }
                    }
                }
                if (isActive) {
                    val dlReq = Request.Builder()
                        .url("$base/files/$cleanId:download?alt=media")
                        .addHeader("x-goog-api-key", apiKey)
                        .get()
                        .build()
                    client.newCall(dlReq).execute().use { dlRes ->
                        val bytes = dlRes.body?.bytes() ?: ByteArray(0)
                        if (dlRes.isSuccessful && bytes.size > 1024) return bytes
                    }
                }
                delay(2000L)
            }
        }
        if (fileIdOrUri.startsWith("http", ignoreCase = true)) {
            val directReq = Request.Builder()
                .url(fileIdOrUri)
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()
            client.newCall(directReq).execute().use { res ->
                val bytes = res.body?.bytes() ?: ByteArray(0)
                if (res.isSuccessful && bytes.size > 1024) return bytes
            }
        }
        throw IllegalStateException("Unable to download video from Gemini Files ($fileIdOrUri).")
    }

    suspend fun runGeminiAgentWorkflow(
        apiKeys: List<String>,
        agentId: String,
        prompt: String,
        workspaceOutDir: File? = null,
        attachedImages: List<Bitmap> = emptyList(),
        previousInteractionId: String = "",
        previousEnvironmentId: String = "",
        agentsMd: String = "",
        repoUrl: String = "",
        customEndpoint: String = "",
        onProgressStatus: suspend (String) -> Unit = {}
    ): GeminiAgentRunOutcome = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.GEMINI_AGENT)
        val agentBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.GEMINI_AGENT.baseUrl.trimEnd('/')
        val activeAgentId = agentId.trim().ifBlank { AiProvider.GEMINI_AGENT.defaultModel }
        val agentClient = clientForAttempt(150L, 120L)
        var lastError: Exception? = null

        for (key in keys) {
            val cleanKey = key.trim()
            currentCoroutineContext().ensureActive()
            onProgressStatus("Running Gemini Agent ($activeAgentId)…")
            try {
                val payload = JSONObject().put("agent", activeAgentId)
                if (previousInteractionId.isNotBlank()) {
                    payload.put("previous_interaction_id", previousInteractionId)
                }
                val envObj = JSONObject().put("type", "remote")
                if (previousEnvironmentId.isNotBlank()) {
                    envObj.put("id", previousEnvironmentId)
                } else {
                    if (agentsMd.isNotBlank()) envObj.put("agents_md", agentsMd.trim())
                    if (repoUrl.isNotBlank()) envObj.put("repository", repoUrl.trim())
                }
                payload.put("environment", envObj)

                if (attachedImages.isEmpty()) {
                    payload.put("input", prompt)
                } else {
                    val parts = JSONArray()
                    attachedImages.take(4).forEach { bmp ->
                        parts.put(
                            JSONObject()
                                .put("type", "image")
                                .put("data", encodeBitmapBase64(bmp))
                                .put("mime_type", "image/jpeg")
                        )
                    }
                    parts.put(JSONObject().put("type", "text").put("text", prompt))
                    payload.put("input", parts)
                }

                val req = Request.Builder()
                    .url("$agentBase/interactions")
                    .addHeader("x-goog-api-key", cleanKey)
                    .addHeader("Api-Revision", ByokVaultRepository.GEMINI_INTERACTIONS_API_REVISION)
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                var raw = ""
                var switchKey = false
                agentClient.newCall(req).execute().use { res ->
                    raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                        if (res.code in listOf(401, 402, 403, 404, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 45_000L, "Agent HTTP ${res.code}")
                            lastError = IllegalStateException("Gemini Agent ($activeAgentId) HTTP ${res.code}: ${extractApiMessage(raw)}")
                            switchKey = true
                            return@use
                        }
                        throw IllegalStateException("Gemini Agent ($activeAgentId) HTTP ${res.code}: ${extractApiMessage(raw)}")
                    }
                }
                if (switchKey) continue

                val root = JSONObject(raw)
                val returnedId = root.optString("id").trim()
                val returnedEnvId = root.optJSONObject("environment")?.optString("id").orEmpty()
                    .ifBlank { root.optString("environment_id") }
                    .ifBlank { previousEnvironmentId }
                val markdownText = extractAgentMarkdown(root).ifBlank {
                    "Completed task in remote agent workspace${if (returnedEnvId.isNotBlank()) " (`$returnedEnvId`)" else ""}."
                }

                val downloadedFiles = mutableListOf<GeminiAgentWorkspaceFile>()
                if (returnedEnvId.isNotBlank() && workspaceOutDir != null) {
                    workspaceOutDir.mkdirs()
                    onProgressStatus("Fetching Agent workspace artifacts…")
                    val listed = listGeminiAgentWorkspaceFiles(agentClient, agentBase, cleanKey, returnedEnvId)
                    for (relPath in listed.take(6)) {
                        val lower = relPath.lowercase()
                        val mime = when {
                            lower.endsWith(".png") -> "image/png"
                            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                            lower.endsWith(".webp") -> "image/webp"
                            lower.endsWith(".pdf") -> "application/pdf"
                            lower.endsWith(".csv") -> "text/csv"
                            lower.endsWith(".md") -> "text/markdown"
                            else -> continue
                        }
                        val cleanName = relPath.substringAfterLast('/')
                        val destFile = File(workspaceOutDir, "agent_${System.currentTimeMillis()}_$cleanName")
                        val ok = downloadGeminiAgentWorkspaceFile(
                            client = agentClient,
                            agentBase = agentBase,
                            apiKey = cleanKey,
                            environmentId = returnedEnvId,
                            relativePath = relPath,
                            destFile = destFile
                        )
                        if (ok && destFile.length() > 0L) {
                            downloadedFiles.add(
                                GeminiAgentWorkspaceFile(
                                    name = cleanName,
                                    relativePath = relPath,
                                    localFilePath = destFile.absolutePath,
                                    mimeType = mime
                                )
                            )
                        }
                    }
                }

                ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                return@withContext GeminiAgentRunOutcome(
                    interactionId = returnedId,
                    environmentId = returnedEnvId,
                    markdownText = markdownText,
                    files = downloadedFiles,
                    agentId = activeAgentId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTimeoutOrNetworkError(e)) {
                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 30_000L, "Agent Timeout")
                }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to complete task via Gemini Agent.")
    }

    private fun extractAgentMarkdown(root: JSONObject): String {
        val sb = StringBuilder()
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val t = item.optString("text").ifBlank { item.optString("content") }
                if (t.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(t.trim())
                }
            }
        }
        if (sb.isBlank()) {
            val steps = root.optJSONArray("steps")
            if (steps != null) {
                for (s in 0 until steps.length()) {
                    val step = steps.optJSONObject(s) ?: continue
                    if (!step.optString("type").equals("model_output", ignoreCase = true)) continue
                    val content = step.optJSONArray("content") ?: continue
                    for (c in 0 until content.length()) {
                        val part = content.optJSONObject(c) ?: continue
                        val t = part.optString("text")
                        if (t.isNotBlank()) {
                            if (sb.isNotEmpty()) sb.append("\n\n")
                            sb.append(t.trim())
                        }
                    }
                }
            }
        }
        return sb.toString().trim().ifBlank { extractTextFromCandidate(root) }
    }

    private fun listGeminiAgentWorkspaceFiles(
        client: OkHttpClient,
        agentBase: String,
        apiKey: String,
        environmentId: String
    ): List<String> {
        return runCatching {
            val req = Request.Builder()
                .url("${agentBase.trimEnd('/')}/environments/${URLEncoder.encode(environmentId, "UTF-8")}/files/workspace")
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Api-Revision", ByokVaultRepository.GEMINI_INTERACTIONS_API_REVISION)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching emptyList()
                val obj = JSONObject(res.body?.string().orEmpty())
                val arr = obj.optJSONArray("files") ?: obj.optJSONArray("entries") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.opt(i)
                        val p = when (item) {
                            is JSONObject -> item.optString("path").ifBlank { item.optString("name") }
                            is String -> item
                            else -> ""
                        }.trim().trimStart('/')
                        if (p.isNotBlank() && !p.startsWith(".")) add(p)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun downloadGeminiAgentWorkspaceFile(
        client: OkHttpClient,
        agentBase: String,
        apiKey: String,
        environmentId: String,
        relativePath: String,
        destFile: File
    ): Boolean {
        return runCatching {
            val encodedPath = relativePath.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val req = Request.Builder()
                .url("${agentBase.trimEnd('/')}/environments/${URLEncoder.encode(environmentId, "UTF-8")}/files/workspace/$encodedPath?alt=media")
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Api-Revision", ByokVaultRepository.GEMINI_INTERACTIONS_API_REVISION)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching false
                val bytes = res.body?.bytes() ?: return@runCatching false
                if (bytes.isEmpty()) return@runCatching false
                destFile.writeBytes(bytes)
                true
            }
        }.getOrDefault(false)
    }

    private suspend fun attemptFalImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String,
        sourceImages: List<Bitmap>
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val endpoints = if (sourceImages.isNotEmpty()) {
            listOf("fal-ai/flux/dev/image-to-image")
        } else {
            listOf("fal-ai/flux/schnell", "fal-ai/flux/dev")
        }
        for (endpointModel in endpoints) {
            val payload = JSONObject().put("prompt", prompt)
            if (sourceImages.isNotEmpty()) {
                payload.put("image_url", "data:image/jpeg;base64,${encodeBitmapBase64(sourceImages.first())}")
            }
            val req = Request.Builder()
                .url("$cleanBase/$endpointModel")
                .addHeader("Authorization", "Key ${apiKey.trim()}")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            var statusUrl = ""
            var responseUrl = ""
            var directUrl = ""
            var nextModel = false
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                    if (res.code == 404) {
                        nextModel = true
                        return@use
                    }
                    if (res.code in listOf(401, 402, 403, 408, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                        ApiKeyPoolScheduler.markKeyCooldown(apiKey, 45_000L, "fal.ai Image HTTP ${res.code}")
                    }
                    throw IllegalStateException("fal.ai image HTTP ${res.code}: ${extractApiMessage(raw)}")
                }
                val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@use
                directUrl = root.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                statusUrl = root.optString("status_url")
                responseUrl = root.optString("response_url")
            }
            if (nextModel) continue
            if (directUrl.isNotBlank()) {
                decodeImageDataUriOrUrl(directUrl)?.let { return it }
            }
            if (statusUrl.startsWith("http", ignoreCase = true)) {
                repeat(16) {
                    currentCoroutineContext().ensureActive()
                    delay(1400L)
                    val pollReq = Request.Builder()
                        .url(statusUrl)
                        .addHeader("Authorization", "Key ${apiKey.trim()}")
                        .get()
                        .build()
                    client.newCall(pollReq).execute().use { pRes ->
                        val pRaw = pRes.body?.string().orEmpty()
                        if (!pRes.isSuccessful) {
                            if (pRes.code in listOf(401, 402, 403, 404, 429)) {
                                throw IllegalStateException("fal.ai image poll HTTP ${pRes.code}")
                            }
                            return@use
                        }
                        val st = runCatching { JSONObject(pRaw) }.getOrNull() ?: return@use
                        val status = st.optString("status").uppercase()
                        if (status == "COMPLETED") {
                            val resUrl = responseUrl.ifBlank { statusUrl.removeSuffix("/status") }
                            client.newCall(
                                Request.Builder().url(resUrl).addHeader("Authorization", "Key ${apiKey.trim()}").get().build()
                            ).execute().use { finalRes ->
                                if (finalRes.isSuccessful) {
                                    val finalObj = runCatching { JSONObject(finalRes.body?.string().orEmpty()) }.getOrNull()
                                    val url = finalObj?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                                        .ifBlank { finalObj?.optJSONObject("image")?.optString("url").orEmpty() }
                                    decodeImageDataUriOrUrl(url)?.let { return it }
                                }
                            }
                        } else if (status == "FAILED") {
                            throw IllegalStateException("fal.ai image render failed.")
                        }
                    }
                }
            }
        }
        return null
    }

    private suspend fun attemptPiApiImage(
        client: OkHttpClient,
        baseUrl: String,
        apiKey: String,
        prompt: String,
        aspectRatio: AspectRatioOption
    ): Bitmap? {
        val cleanBase = baseUrl.trimEnd('/')
        val taskUrl = if (cleanBase.endsWith("/task", ignoreCase = true)) cleanBase else "$cleanBase/task"
        val (w, h) = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> 1344 to 768
            AspectRatioOption.SQUARE_1_1 -> 1024 to 1024
            else -> 768 to 1344
        }
        val payload = JSONObject()
            .put("model", "Qubico/flux1-dev")
            .put("task_type", "txt2img")
            .put(
                "input",
                JSONObject()
                    .put("prompt", prompt.take(2000))
                    .put("width", w)
                    .put("height", h)
            )
            .toString()
        val req = Request.Builder()
            .url(taskUrl)
            .addHeader("X-API-KEY", apiKey.trim())
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        var taskId = ""
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful || isInsufficientBalanceOrQuota(res.code, raw)) {
                if (res.code in listOf(401, 402, 403, 408, 429, 500, 502, 503, 504) || isInsufficientBalanceOrQuota(res.code, raw)) {
                    ApiKeyPoolScheduler.markKeyCooldown(apiKey, 60_000L, "PiAPI Image HTTP ${res.code}")
                }
                throw IllegalStateException("PiAPI image HTTP ${res.code}: ${extractApiMessage(raw)}")
            }
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            val data = root.optJSONObject("data") ?: root
            taskId = data.optString("task_id").ifBlank { root.optString("task_id") }
        }
        if (taskId.isBlank()) return null
        repeat(16) {
            currentCoroutineContext().ensureActive()
            delay(1500L)
            val pollReq = Request.Builder()
                .url("$taskUrl/$taskId")
                .addHeader("X-API-KEY", apiKey.trim())
                .get()
                .build()
            client.newCall(pollReq).execute().use { pollRes ->
                val rawPoll = pollRes.body?.string().orEmpty()
                if (!pollRes.isSuccessful) {
                    if (pollRes.code in listOf(401, 402, 403, 404, 429)) {
                        throw IllegalStateException("PiAPI image poll HTTP ${pollRes.code}")
                    }
                    return@use
                }
                val pData = JSONObject(rawPoll).let { it.optJSONObject("data") ?: it }
                val status = pData.optString("status").lowercase()
                val out = pData.optJSONObject("output")
                val url = out?.optString("image_url").orEmpty()
                    .ifBlank { out?.optJSONArray("image_urls")?.optString(0).orEmpty() }
                if (url.startsWith("http", ignoreCase = true) && (status == "completed" || status == "succeeded" || status.isEmpty())) {
                    return downloadBitmapFromUrl(url)
                }
                if (status == "failed" || status == "error") {
                    throw IllegalStateException("PiAPI image task failed.")
                }
            }
        }
        return null
    }

    suspend fun synthesizeSpeechViaElevenLabs(
        context: Context,
        apiKeys: List<String>,
        text: String,
        customEndpoint: String = "",
        voiceId: String = "21m00Tcm4TlvDq8ikWAM",
        stability: Float = 0.55f,
        similarityBoost: Float = 0.78f,
        speed: Float = 1.0f
    ): String? = synthesizeSpeechViaElevenLabsDetailed(
        context = context,
        apiKeys = apiKeys,
        text = text,
        customEndpoint = customEndpoint,
        voiceId = voiceId,
        stability = stability,
        similarityBoost = similarityBoost,
        speed = speed
    ).getOrNull()

    suspend fun synthesizeSpeechViaElevenLabsDetailed(
        context: Context,
        apiKeys: List<String>,
        text: String,
        customEndpoint: String = "",
        voiceId: String = "21m00Tcm4TlvDq8ikWAM",
        stability: Float = 0.55f,
        similarityBoost: Float = 0.78f,
        speed: Float = 1.0f
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(2500)
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Empty text for speech synthesis."))
        }
        val filteredKeys = ApiKeyPoolScheduler.prioritizeKeys(
            apiKeys.filter { !ByokSettings.isGeminiCompatibleKey(it) }
        )
        if (filteredKeys.isEmpty()) {
            return@withContext Result.failure(MissingOrInvalidApiKeyException("No valid ElevenLabs API key active."))
        }
        val outDir = File(context.filesDir, "studio_audio").apply { mkdirs() }
        val base = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.ELEVENLABS.baseUrl.trimEnd('/')
        val resolvedVoiceId = voiceId.trim().ifBlank { "21m00Tcm4TlvDq8ikWAM" }
        var lastError = "ElevenLabs synthesis failed"

        for ((idx, key) in filteredKeys.withIndex()) {
            val payload = JSONObject()
                .put("text", cleanText)
                .put("model_id", "eleven_multilingual_v2")
                .put(
                    "voice_settings",
                    JSONObject()
                        .put("stability", stability.coerceIn(0.1f, 0.95f).toDouble())
                        .put("similarity_boost", similarityBoost.coerceIn(0.1f, 0.95f).toDouble())
                        .put("speed", speed.coerceIn(0.7f, 1.2f).toDouble())
                )
                .toString()
            val req = Request.Builder()
                .url("$base/text-to-speech/$resolvedVoiceId")
                .addHeader("xi-api-key", key.trim())
                .addHeader("Accept", "audio/mpeg")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val savedPath = runCatching {
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        val errRaw = res.body?.string().orEmpty()
                        if (res.code in listOf(400, 401, 402, 403, 404, 405, 429, 500, 503)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "ElevenLabs HTTP ${res.code}")
                        }
                        lastError = "ElevenLabs HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(errRaw))}"
                        return@use null
                    }
                    val bytes = res.body?.bytes() ?: run {
                        lastError = "ElevenLabs returned empty audio bytes"
                        return@use null
                    }
                    if (bytes.size < 512) {
                        lastError = "ElevenLabs audio payload too small (${bytes.size}B)"
                        return@use null
                    }
                    val f = File(outDir, "voice_${System.currentTimeMillis()}_$idx.mp3")
                    f.writeBytes(bytes)
                    ApiKeyPoolScheduler.recordKeySuccess(key)
                    f.absolutePath
                }
            }.getOrElse { err ->
                if (isTimeoutOrNetworkError(err)) {
                    ApiKeyPoolScheduler.markKeyCooldown(key, 25_000L, "ElevenLabs Timeout")
                }
                lastError = "ElevenLabs: ${SecretRedactor.sanitize(err.localizedMessage ?: "Network error")}"
                null
            }
            if (!savedPath.isNullOrBlank()) return@withContext Result.success(savedPath)
        }
        Result.failure(IllegalStateException(lastError))
    }

    suspend fun cloneVoiceOnElevenLabs(
        apiKeys: List<String>,
        sampleAudioFile: File,
        voiceName: String = "Firechat Custom Voice",
        customEndpoint: String = ""
    ): String? = cloneVoiceOnElevenLabsResult(
        apiKeys = apiKeys,
        sampleAudioFile = sampleAudioFile,
        voiceName = voiceName,
        customEndpoint = customEndpoint
    ).getOrNull()

    suspend fun cloneVoiceOnElevenLabsResult(
        apiKeys: List<String>,
        sampleAudioFile: File,
        voiceName: String = "Firechat Custom Voice",
        customEndpoint: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!sampleAudioFile.exists() || sampleAudioFile.length() < 1024L) {
            return@withContext Result.failure(IllegalArgumentException("Reference audio sample is missing or too small."))
        }
        val filteredKeys = ApiKeyPoolScheduler.prioritizeKeys(
            apiKeys.filter { !ByokSettings.isGeminiCompatibleKey(it) }
        )
        if (filteredKeys.isEmpty()) {
            return@withContext Result.failure(MissingOrInvalidApiKeyException("No valid ElevenLabs API key configured."))
        }
        val base = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.ELEVENLABS.baseUrl.trimEnd('/')
        val isWav = sampleAudioFile.extension.equals("wav", ignoreCase = true)
        val mime = when (sampleAudioFile.extension.lowercase()) {
            "wav" -> "audio/wav"
            "m4a", "mp4" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> "audio/mpeg"
        }
        val uploadName = if (isWav) sampleAudioFile.name else "${sampleAudioFile.nameWithoutExtension}.${sampleAudioFile.extension.ifBlank { "wav" }}"
        var lastErrMsg: String? = null
        val audioBytes = runCatching { sampleAudioFile.readBytes() }.getOrElse {
            return@withContext Result.failure(it)
        }
        for (key in filteredKeys) {
            val multi = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("name", voiceName.take(64))
                .addFormDataPart("description", "Firechat ai Voice Studio reference sample")
                .addFormDataPart(
                    "files",
                    uploadName,
                    audioBytes.toRequestBody(mime.toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("$base/voices/add")
                .addHeader("xi-api-key", key.trim())
                .post(multi)
                .build()
            val createdVoiceId = runCatching {
                httpClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        if (res.code in listOf(400, 401, 402, 403, 404, 422, 429, 500, 503)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "ElevenLabs Clone HTTP ${res.code}")
                        }
                        lastErrMsg = "ElevenLabs clone HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(raw))}"
                        return@use null
                    }
                    JSONObject(raw).optString("voice_id").trim().takeIf { it.isNotEmpty() }.also { id ->
                        if (id == null) lastErrMsg = "ElevenLabs returned no voice_id."
                    }
                }
            }.getOrElse { err ->
                lastErrMsg = SecretRedactor.sanitize(err.localizedMessage ?: "ElevenLabs clone network error")
                null
            }
            if (!createdVoiceId.isNullOrBlank()) {
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext Result.success(createdVoiceId)
            }
        }
        Result.failure(IllegalStateException(lastErrMsg ?: "ElevenLabs voice cloning failed across active keys."))
    }

    private suspend fun matchGeminiVoiceForReferenceSample(
        settings: ByokSettings,
        sampleFile: File
    ): String? = withContext(Dispatchers.IO) {
        if (!sampleFile.exists() || sampleFile.length() < 1024L || sampleFile.length() > MAX_INLINE_MEDIA_BYTES) {
            return@withContext null
        }
        val audioBytes = runCatching { sampleFile.readBytes() }.getOrNull() ?: return@withContext null
        val mime = when (sampleFile.extension.lowercase()) {
            "wav" -> "audio/wav"
            "m4a", "mp4" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> "audio/mpeg"
        }
        val prompt = """
            Listen to the attached voice sample and choose the ONE Gemini neural prebuilt voice that best matches the speaker's vocal pitch, timbre, warmth, and cadence:
            - Kore (warm clear female)
            - Aoede (bright expressive female)
            - Charon (deep calm authoritative male)
            - Fenrir (bold resonant storytelling male)
            - Puck (lively youthful energetic voice)
            Reply with ONLY the single voice name: Kore, Aoede, Charon, Fenrir, or Puck.
        """.trimIndent()
        val reply = runCatching {
            completeCombinedPoolText(
                settings = settings,
                prompt = prompt,
                attachedAudioBytes = audioBytes,
                attachedAudioMime = mime,
                chatTierMode = ChatTierMode.LOW_CHAT
            )
        }.getOrNull().orEmpty()
        listOf("Kore", "Aoede", "Charon", "Fenrir", "Puck").firstOrNull { candidate ->
            reply.contains(candidate, ignoreCase = true)
        }
    }

    suspend fun synthesizeVoiceStudioAudioWithPool(
        context: Context,
        settings: ByokSettings,
        text: String,
        voiceSettings: VoiceStudioSettings
    ): Pair<String, String>? = synthesizeVoiceStudioAudioWithPoolDetailed(
        context = context,
        settings = settings,
        text = text,
        voiceSettings = voiceSettings
    ).getOrNull()

    suspend fun synthesizeVoiceStudioAudioWithPoolDetailed(
        context: Context,
        settings: ByokSettings,
        text: String,
        voiceSettings: VoiceStudioSettings
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(2400)
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("No text provided for speech synthesis."))
        }
        val outDir = File(context.filesDir, "studio_audio").apply { mkdirs() }
        val providerErrors = mutableListOf<String>()

        // 1. ElevenLabs (Primary studio speech + normalized WAV custom cloned voice support)
        val elKeys = settings.activeKeysFor(AiProvider.ELEVENLABS)
            .filter { !ByokSettings.isGeminiCompatibleKey(it) }
        if (elKeys.isNotEmpty()) {
            var clonedIdForUse = voiceSettings.clonedElevenLabsVoiceId?.takeIf { it.isNotBlank() }
            if (voiceSettings.preset == VoiceStudioPreset.CUSTOM_CLONE && clonedIdForUse == null) {
                val sampleFile = voiceSettings.referenceSamplePath?.let { File(it) }?.takeIf { it.exists() }
                if (sampleFile != null) {
                    val wavForClone = runCatching {
                        com.example.media.AudioWavNormalizer.normalizeToWav(context, sampleFile)
                    }.getOrElse { sampleFile }
                    val cloneRes = cloneVoiceOnElevenLabsResult(
                        apiKeys = elKeys,
                        sampleAudioFile = wavForClone,
                        voiceName = "Firechat Custom Voice",
                        customEndpoint = settings.endpointFor(AiProvider.ELEVENLABS)
                    )
                    clonedIdForUse = cloneRes.getOrNull()
                    if (clonedIdForUse == null) {
                        cloneRes.exceptionOrNull()?.localizedMessage?.let { providerErrors.add(it) }
                    }
                }
            }
            val targetVoiceId = if (voiceSettings.preset == VoiceStudioPreset.CUSTOM_CLONE && !clonedIdForUse.isNullOrBlank()) {
                clonedIdForUse
            } else {
                voiceSettings.preset.elevenLabsVoiceId
            }
            val elRes = synthesizeSpeechViaElevenLabsDetailed(
                context = context,
                apiKeys = elKeys,
                text = cleanText,
                customEndpoint = settings.endpointFor(AiProvider.ELEVENLABS),
                voiceId = targetVoiceId,
                stability = (1.0f - voiceSettings.expressiveness * 0.55f).coerceIn(0.25f, 0.85f),
                speed = voiceSettings.pace.coerceIn(0.75f, 1.2f)
            )
            elRes.getOrNull()?.let { path ->
                return@withContext Result.success(path to "Firechat ai")
            }
            elRes.exceptionOrNull()?.localizedMessage?.let { providerErrors.add(it) }
        }

        // 2. Gemini Neural TTS failover -> writes real PCM WAV playable + downloadable everywhere
        val geminiKeys = settings.allGeminiKeys()
            .filter { ByokSettings.isGeminiCompatibleKey(it) }
        if (geminiKeys.isNotEmpty()) {
            val sampleFile = voiceSettings.referenceSamplePath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            val matchedFromSample = if (voiceSettings.preset == VoiceStudioPreset.CUSTOM_CLONE && sampleFile != null) {
                matchGeminiVoiceForReferenceSample(settings, sampleFile)
            } else null
            val resolvedGeminiVoice = matchedFromSample ?: voiceSettings.preset.geminiVoiceName
            val sampleRate = 22050
            val pcmRes = synthesizeGeminiTtsPcmWithPoolDetailed(
                apiKeys = geminiKeys,
                text = cleanText,
                voiceName = resolvedGeminiVoice,
                targetSampleRate = sampleRate,
                customEndpoint = settings.endpointFor(AiProvider.GEMINI)
            )
            val pcm = pcmRes.getOrNull()
            if (pcm != null && pcm.isNotEmpty()) {
                val wavFile = File(outDir, "voice_gemini_${System.currentTimeMillis()}.wav")
                writePcmAsWavFile(wavFile, pcm, sampleRate)
                return@withContext Result.success(wavFile.absolutePath to "Firechat ai")
            }
            pcmRes.exceptionOrNull()?.localizedMessage?.let { providerErrors.add(it) }
        }

        // 3. OpenAI Speech API failover across all keys & models
        val openAiKeys = ApiKeyPoolScheduler.prioritizeKeys(
            settings.activeKeysFor(AiProvider.OPENAI).filter { !ByokSettings.isGeminiCompatibleKey(it) }
        )
        if (openAiKeys.isNotEmpty()) {
            val oaBase = settings.endpointFor(AiProvider.OPENAI).trimEnd('/')
            var lastOpenAiErr = "OpenAI TTS failed"
            for (oaKey in openAiKeys) {
                for (modelId in listOf("gpt-4o-mini-tts", "tts-1")) {
                    val payload = JSONObject()
                        .put("model", modelId)
                        .put("input", cleanText)
                        .put("voice", voiceSettings.preset.openAiVoice)
                        .put("speed", voiceSettings.pace.coerceIn(0.7f, 1.4f).toDouble())
                        .put("response_format", "mp3")
                        .toString()
                    val req = Request.Builder()
                        .url("$oaBase/audio/speech")
                        .addHeader("Authorization", "Bearer ${oaKey.trim()}")
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    val savedPath = runCatching {
                        httpClient.newCall(req).execute().use { res ->
                            if (!res.isSuccessful) {
                                val errRaw = res.body?.string().orEmpty()
                                if (res.code in listOf(400, 401, 402, 403, 404, 405, 429, 500, 503)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(oaKey, 45_000L, "OpenAI TTS HTTP ${res.code}")
                                }
                                lastOpenAiErr = "OpenAI TTS ($modelId) HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(errRaw))}"
                                return@use null
                            }
                            val bytes = res.body?.bytes() ?: return@use null
                            if (bytes.size < 512) return@use null
                            val f = File(outDir, "voice_openai_${System.currentTimeMillis()}.mp3")
                            f.writeBytes(bytes)
                            ApiKeyPoolScheduler.recordKeySuccess(oaKey)
                            f.absolutePath
                        }
                    }.getOrElse { err ->
                        if (isTimeoutOrNetworkError(err)) {
                            ApiKeyPoolScheduler.markKeyCooldown(oaKey, 25_000L, "OpenAI TTS Timeout")
                        }
                        lastOpenAiErr = "OpenAI TTS: ${SecretRedactor.sanitize(err.localizedMessage ?: "Network error")}"
                        null
                    }
                    if (!savedPath.isNullOrBlank()) {
                        return@withContext Result.success(savedPath to "Firechat ai")
                    }
                }
            }
            providerErrors.add(lastOpenAiErr)
        }

        val diagnostic = if (providerErrors.isNotEmpty()) {
            providerErrors.distinct().joinToString(" | ")
        } else {
            "No active Voice TTS key configured (ElevenLabs, Gemini, or OpenAI)."
        }
        Result.failure(IllegalStateException(diagnostic))
    }

    private fun writePcmAsWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { pcmBuffer.putShort(it) }
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBuffer.array())
        }
    }

    suspend fun transcribeAudioViaGroqWhisper(
        apiKeys: List<String>,
        audioBytes: ByteArray,
        fileName: String = "audio.mp3"
    ): String? = withContext(Dispatchers.IO) {
        if (apiKeys.isEmpty() || audioBytes.isEmpty()) return@withContext null
        for (key in ApiKeyPoolScheduler.prioritizeKeys(apiKeys)) {
            val multi = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", "whisper-large-v3-turbo")
                .addFormDataPart(
                    "file",
                    fileName,
                    audioBytes.toRequestBody("audio/mpeg".toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("${AiProvider.GROQ.baseUrl}/audio/transcriptions")
                .addHeader("Authorization", "Bearer ${key.trim()}")
                .post(multi)
                .build()
            val transcript = runCatching {
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use null
                    val raw = res.body?.string().orEmpty()
                    JSONObject(raw).optString("text").trim().takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
            if (!transcript.isNullOrBlank()) {
                ApiKeyPoolScheduler.recordKeySuccess(key)
                return@withContext transcript
            }
        }
        null
    }

    private fun hasExhaustedBalanceMessage(rawBody: String): Boolean {
        val lower = rawBody.lowercase()
        return "insufficient balance" in lower ||
            "insufficient_quota" in lower ||
            "insufficient credit" in lower ||
            "insufficient_user_quota" in lower ||
            "balance not enough" in lower ||
            "out of credits" in lower ||
            "zero balance" in lower ||
            "no credit" in lower ||
            "exceeded your current quota" in lower ||
            "check your plan" in lower ||
            "billing" in lower ||
            "credit balance" in lower ||
            "depleted" in lower ||
            "payment required" in lower ||
            "requires more credits" in lower ||
            "limit: 0" in lower
    }

    private fun isInsufficientBalanceOrQuota(code: Int, rawBody: String): Boolean {
        if (code == 402) return true
        return hasExhaustedBalanceMessage(rawBody)
    }

    suspend fun generateMusicViaMiniMax(
        context: Context,
        apiKeys: List<String>,
        modelId: String,
        prompt: String,
        lyrics: String = "",
        onProgressStatus: suspend (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val keys = requireKeys(apiKeys, AiProvider.MINIMAX_MUSIC)
        val outDir = File(context.filesDir, "studio_audio").apply { mkdirs() }
        var lastError: Exception? = null
        val targetModel = modelId.trim().ifBlank { AiProvider.MINIMAX_MUSIC.defaultModel }
        val cleanLyrics = lyrics.trim().ifBlank {
            "[verse]\n$prompt\n[chorus]\n${prompt.take(120)}"
        }

        for ((idx, key) in keys.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgressStatus("Composing music with MiniMax Music ($targetModel)…")
            try {
                val payload = JSONObject()
                    .put("model", targetModel)
                    .put("prompt", prompt)
                    .put("lyrics", cleanLyrics)
                    .put("output_format", "url")
                    .put(
                        "audio_setting",
                        JSONObject()
                            .put("sample_rate", 44100)
                            .put("bitrate", 128000)
                            .put("format", "mp3")
                    )
                    .toString()

                val req = Request.Builder()
                    .url("${AiProvider.MINIMAX_MUSIC.baseUrl}/music_generation")
                    .addHeader("Authorization", "Bearer ${key.trim()}")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        if (res.code in listOf(401, 402, 403, 429, 500, 502, 503, 504)) {
                            ApiKeyPoolScheduler.markKeyCooldown(key, 45_000L, "MiniMax HTTP ${res.code}")
                            lastError = IllegalStateException("MiniMax HTTP ${res.code}: ${extractApiMessage(raw)}")
                            return@use
                        }
                        throw IllegalStateException("MiniMax Music error (${res.code}): ${extractApiMessage(raw)}")
                    }
                    val root = JSONObject(raw)
                    val baseResp = root.optJSONObject("base_resp")
                    if (baseResp != null && baseResp.optInt("status_code", 0) != 0) {
                        val msg = baseResp.optString("status_msg").ifBlank { "MiniMax API error" }
                        lastError = IllegalStateException(msg)
                        return@use
                    }
                    val data = root.optJSONObject("data") ?: root
                    val audioUrl = data.optString("audio_url")
                        .ifBlank { data.optString("audio_file") }
                        .ifBlank {
                            data.optString("audio").takeIf { it.startsWith("http", ignoreCase = true) }.orEmpty()
                        }
                    val hexOrAudio = data.optString("audio").takeIf {
                        it.isNotBlank() && !it.startsWith("http", ignoreCase = true)
                    }.orEmpty()

                    val outFile = File(outDir, "minimax_${System.currentTimeMillis()}_$idx.mp3")
                    if (audioUrl.startsWith("http", ignoreCase = true)) {
                        onProgressStatus("Downloading generated MP3 track…")
                        httpClient.newCall(Request.Builder().url(audioUrl).get().build()).execute().use { dl ->
                            val bytes = dl.body?.bytes() ?: ByteArray(0)
                            if (!dl.isSuccessful || bytes.size < 512) {
                                throw IllegalStateException("Failed to download MiniMax MP3 audio.")
                            }
                            outFile.writeBytes(bytes)
                        }
                        ApiKeyPoolScheduler.recordKeySuccess(key)
                        return@withContext outFile.absolutePath
                    } else if (hexOrAudio.length > 64) {
                        val bytes = hexOrAudio.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
                        if (bytes.size >= 512) {
                            outFile.writeBytes(bytes)
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            return@withContext outFile.absolutePath
                        }
                    }
                    lastError = IllegalStateException("MiniMax returned no playable audio data.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to compose music with MiniMax Music.")
    }

    suspend fun generateMusicWithPoolAndFailover(
        context: Context,
        settings: ByokSettings,
        prompt: String,
        lyrics: String = "",
        onProgressStatus: suspend (String) -> Unit = {}
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val outDir = File(context.filesDir, "studio_audio").apply { mkdirs() }
        val cleanLyrics = lyrics.trim().ifBlank {
            "[verse]\n$prompt\n[chorus]\n${prompt.take(140)}"
        }
        val errors = mutableListOf<String>()

        // 1. Google Lyria real-time / audio prediction failover (when Gemini key has Lyria enabled)
        val geminiKeys = ApiKeyPoolScheduler.prioritizeKeys(
            settings.allGeminiKeys().filter { ByokSettings.isGeminiCompatibleKey(it) }
        )
        if (geminiKeys.isNotEmpty()) {
            val geminiBase = settings.endpointFor(AiProvider.GEMINI).trimEnd('/')
            val lyriaModels = listOf("lyria-002", "lyria-realtime-exp")
            val musicClient = clientForAttempt(90L, 84L)
            for (gKey in geminiKeys) {
                for (lyriaModel in lyriaModels) {
                    currentCoroutineContext().ensureActive()
                    onProgressStatus("Composing music with Google Lyria ($lyriaModel)…")
                    val lyriaPayload = JSONObject()
                        .put(
                            "instances",
                            JSONArray().put(
                                JSONObject().put("prompt", "$prompt\n\nLyrics / vocal cues:\n${cleanLyrics.take(800)}")
                            )
                        )
                        .put("parameters", JSONObject().put("sampleCount", 1))
                        .toString()
                    val req = Request.Builder()
                        .url("$geminiBase/models/$lyriaModel:predict")
                        .addHeader("x-goog-api-key", gKey.trim())
                        .post(lyriaPayload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    val path = runCatching {
                        musicClient.newCall(req).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                errors.add("Google Lyria ($lyriaModel) HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(raw))}")
                                return@use null
                            }
                            val preds = JSONObject(raw).optJSONArray("predictions") ?: return@use null
                            val firstObj = preds.optJSONObject(0) ?: return@use null
                            val b64 = firstObj.optString("bytesBase64Encoded")
                                .ifBlank { firstObj.optString("audioContent") }
                                .ifBlank { firstObj.optString("audio") }
                            if (b64.isBlank()) return@use null
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            if (bytes.size < 512) return@use null
                            val outFile = File(outDir, "lyria_${System.currentTimeMillis()}.wav")
                            outFile.writeBytes(bytes)
                            ApiKeyPoolScheduler.recordKeySuccess(gKey)
                            outFile.absolutePath
                        }
                    }.onFailure { err ->
                        errors.add("Google Lyria: ${SecretRedactor.sanitize(err.localizedMessage ?: "Failed")}")
                    }.getOrNull()
                    if (!path.isNullOrBlank()) {
                        return@withContext Result.success(path to "Firechat ai")
                    }
                }
            }
        }

        // 2. MiniMax Music primary song+vocal synthesis failover
        val miniMaxKeys = ApiKeyPoolScheduler.prioritizeKeys(settings.activeKeysFor(AiProvider.MINIMAX_MUSIC))
        if (miniMaxKeys.isNotEmpty()) {
            val miniModel = settings.activeModelFor(AiProvider.MINIMAX_MUSIC)
            val mmRes = runCatching {
                generateMusicViaMiniMax(
                    context = context,
                    apiKeys = miniMaxKeys,
                    modelId = miniModel,
                    prompt = prompt,
                    lyrics = cleanLyrics,
                    onProgressStatus = onProgressStatus
                )
            }
            mmRes.getOrNull()?.let { path ->
                return@withContext Result.success(path to "Firechat ai")
            }
            mmRes.exceptionOrNull()?.let { err ->
                errors.add("MiniMax Music: ${SecretRedactor.sanitize(err.localizedMessage ?: "Failed")}")
            }
        }

        // 3. fal.ai Music synthesis failover (fal-ai/minimax-music / fal-ai/diffrhythm)
        val falKeys = ApiKeyPoolScheduler.prioritizeKeys(settings.activeKeysFor(AiProvider.FAL_AI))
        if (falKeys.isNotEmpty()) {
            val falBase = settings.endpointFor(AiProvider.FAL_AI).trimEnd('/')
                .replace("://fal.run", "://queue.fal.run")
            val falClient = clientForAttempt(60L, 54L)
            for (fKey in falKeys) {
                for (falMusicModel in listOf("fal-ai/minimax-music", "fal-ai/diffrhythm")) {
                    currentCoroutineContext().ensureActive()
                    onProgressStatus("Failing over to fal.ai Music (${falMusicModel.substringAfterLast('/')})…")
                    val path = runCatching {
                        val payload = JSONObject()
                            .put("prompt", prompt.take(300))
                            .put("lyrics", cleanLyrics.take(1200))
                            .toString()
                        val req = Request.Builder()
                            .url("$falBase/$falMusicModel")
                            .addHeader("Authorization", "Key ${fKey.trim()}")
                            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                            .build()
                        var statusUrl = ""
                        var responseUrl = ""
                        var directUrl = ""
                        falClient.newCall(req).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                errors.add("fal.ai ($falMusicModel) HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(raw))}")
                                return@use
                            }
                            val root = JSONObject(raw)
                            statusUrl = root.optString("status_url")
                            responseUrl = root.optString("response_url")
                            directUrl = root.optJSONObject("audio")?.optString("url").orEmpty()
                                .ifBlank { root.optJSONObject("audio_file")?.optString("url").orEmpty() }
                        }
                        if (directUrl.isBlank() && statusUrl.startsWith("http")) {
                            repeat(30) {
                                currentCoroutineContext().ensureActive()
                                Thread.sleep(2500L)
                                val stReq = Request.Builder()
                                    .url(statusUrl)
                                    .addHeader("Authorization", "Key ${fKey.trim()}")
                                    .get()
                                    .build()
                                val stRaw = falClient.newCall(stReq).execute().use { it.body?.string().orEmpty() }
                                val stJson = runCatching { JSONObject(stRaw) }.getOrNull()
                                val st = stJson?.optString("status").orEmpty().uppercase()
                                if (st == "COMPLETED") {
                                    val respTarget = responseUrl.ifBlank { statusUrl.removeSuffix("/status") }
                                    val respReq = Request.Builder()
                                        .url(respTarget)
                                        .addHeader("Authorization", "Key ${fKey.trim()}")
                                        .get()
                                        .build()
                                    val rRaw = falClient.newCall(respReq).execute().use { it.body?.string().orEmpty() }
                                    val rJson = runCatching { JSONObject(rRaw) }.getOrNull()
                                    directUrl = rJson?.optJSONObject("audio")?.optString("url").orEmpty()
                                        .ifBlank { rJson?.optJSONObject("audio_file")?.optString("url").orEmpty() }
                                    return@repeat
                                } else if (st == "FAILED" || st == "ERROR") {
                                    return@repeat
                                }
                            }
                        }
                        if (directUrl.startsWith("http", ignoreCase = true)) {
                            val outFile = File(outDir, "fal_music_${System.currentTimeMillis()}.mp3")
                            falClient.newCall(Request.Builder().url(directUrl).get().build()).execute().use { dl ->
                                val bytes = dl.body?.bytes() ?: ByteArray(0)
                                if (dl.isSuccessful && bytes.size >= 512) {
                                    outFile.writeBytes(bytes)
                                    ApiKeyPoolScheduler.recordKeySuccess(fKey)
                                    return@runCatching outFile.absolutePath
                                }
                            }
                        }
                        null
                    }.onFailure { err ->
                        errors.add("fal.ai Music: ${SecretRedactor.sanitize(err.localizedMessage ?: "Failed")}")
                    }.getOrNull()
                    if (!path.isNullOrBlank()) {
                        return@withContext Result.success(path to "Firechat ai")
                    }
                }
            }
        }

        val summary = if (errors.isNotEmpty()) {
            errors.distinct().takeLast(3).joinToString(" | ")
        } else {
            "No active Music provider keys configured (add MiniMax Music, Lyria-enabled Gemini, or fal.ai key in Admin Control)."
        }
        Result.failure(IllegalStateException(summary))
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, displayName: String): Uri =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val safeName = displayName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "FirechatAI_Image" }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$safeName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FirechatAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore gallery entry.")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("Failed to write PNG bytes to gallery.")
                }
            } ?: throw IllegalStateException("Could not open gallery output stream.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        }

    suspend fun completeCombinedPoolText(
        settings: ByokSettings,
        prompt: String,
        attachedImages: List<Bitmap> = emptyList(),
        attachedAudioBytes: ByteArray? = null,
        attachedAudioMime: String = "audio/mp4",
        personalPreferences: String = "",
        chatTierMode: ChatTierMode = settings.chatTierMode,
        onModelAutoMigrated: suspend (AiProvider, String) -> Unit = { _, _ -> }
    ): String {
        val sb = StringBuilder()
        streamChatWithAutoFailover(
            settings = settings,
            prompt = prompt,
            historyMessages = emptyList(),
            attachedImages = attachedImages,
            attachedAudioBytes = attachedAudioBytes,
            attachedAudioMime = attachedAudioMime,
            personalPreferences = personalPreferences,
            chatTierMode = chatTierMode,
            onModelAutoMigrated = onModelAutoMigrated
        ).collect { partial ->
            if (partial.isNotBlank() && (partial.length >= sb.length || sb.isEmpty())) {
                sb.clear()
                sb.append(partial)
            }
        }
        return sb.toString()
    }

    suspend fun generateStructuredPdfSections(
        settings: ByokSettings,
        topicOrContent: String,
        style: PdfVisualStyle,
        onModelAutoMigrated: suspend (AiProvider, String) -> Unit = { _, _ -> }
    ): StructuredPdfDocument = withContext(Dispatchers.IO) {
        val clipped = topicOrContent.take(14_000)
        val prompt = """
            You are an editorial document architect generating a multi-page A4 publication in style "${style.id}" (${style.summary}).
            Analyze the user request or source document below and return ONLY valid JSON (no markdown fences) with this exact structure:
            {
              "title": "Crisp publication title (max 10 words)",
              "subtitle": "Concise deck/subtitle (1 sentence)",
              "sections": [
                {
                  "heading": "Section heading",
                  "badge": "01 / TOPIC",
                  "body": "Well-structured 2-4 sentence editorial paragraph in the language of the request (Burmese Unicode or English).",
                  "bullets": ["Actionable point 1", "Actionable point 2", "Actionable point 3"],
                  "callout": "Optional highlighted insight or metric (or empty string)"
                }
              ]
            }
            Generate 4 to 7 rich sections so the PDF compiles cleanly across 3+ A4 pages.

            INPUT / SOURCE:
            $clipped
        """.trimIndent()

        val raw = runCatching {
            completeCombinedPoolText(
                settings = settings,
                prompt = prompt,
                onModelAutoMigrated = onModelAutoMigrated
            )
        }.getOrNull()

        val cleaned = raw?.let { extractJsonObjectText(it) }
        val parsed = cleaned?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (parsed != null) {
            val title = parsed.optString("title").ifBlank { "Firechat Studio Publication" }
            val subtitle = parsed.optString("subtitle").ifBlank { "Art-directed report (${style.displayName} Edition)" }
            val arr = parsed.optJSONArray("sections") ?: JSONArray()
            val sections = mutableListOf<PdfSection>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val bulletsArr = obj.optJSONArray("bullets") ?: JSONArray()
                val bullets = mutableListOf<String>()
                for (b in 0 until bulletsArr.length()) {
                    val t = bulletsArr.optString(b).trim()
                    if (t.isNotEmpty()) bullets.add(t)
                }
                val callout = obj.optString("callout").trim().takeIf { it.isNotEmpty() }
                sections.add(
                    PdfSection(
                        heading = obj.optString("heading").ifBlank { "Section ${i + 1}" },
                        badge = obj.optString("badge").ifBlank { String.format("%02d", i + 1) },
                        body = obj.optString("body"),
                        bullets = bullets,
                        callout = callout
                    )
                )
            }
            if (sections.isNotEmpty()) {
                return@withContext StructuredPdfDocument(
                    title = title,
                    subtitle = subtitle,
                    style = style,
                    sections = sections
                )
            }
        }

        // Fallback deterministic multi-section structure if JSON could not be parsed
        val lines = topicOrContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fallbackTitle = lines.firstOrNull()?.take(72) ?: "Firechat Studio Brief"
        val chunks = if (lines.size > 3) lines.chunked(4) else listOf(listOf(topicOrContent))
        val fallbackSections = chunks.take(6).mapIndexed { idx, chunk ->
            PdfSection(
                heading = "Section ${idx + 1}",
                badge = String.format("%02d / BRIEF", idx + 1),
                body = chunk.joinToString("\n"),
                bullets = emptyList(),
                callout = null
            )
        }
        StructuredPdfDocument(
            title = fallbackTitle,
            subtitle = "Compiled by Firechat Ai (${style.displayName} Style)",
            style = style,
            sections = fallbackSections
        )
    }

    suspend fun generateVideoEditSpecFromAi(
        settings: ByokSettings,
        commandOrPrompt: String,
        keyframes: List<Bitmap>,
        audioBytes: ByteArray? = null,
        durationMs: Long,
        defaultAspectRatio: AspectRatioOption,
        currentSpec: VideoEditSpec? = null,
        onModelAutoMigrated: suspend (AiProvider, String) -> Unit = { _, _ -> }
    ): VideoEditSpec = withContext(Dispatchers.IO) {
        val baseSpec = buildHeuristicVideoEditSpec(
            commandOrPrompt = commandOrPrompt,
            durationMs = durationMs.coerceAtLeast(4_000L),
            defaultAspectRatio = defaultAspectRatio,
            currentSpec = currentSpec
        )

        val safeDuration = durationMs.coerceAtLeast(4_000L)
        val prompt = """
            You are Firechat Ai's Automated Video Effects & Subtitle Director.
            Analyze the attached video keyframes/audio and user instruction below, and output ONLY valid JSON (no markdown fences) describing the exact VideoEditSpec to render.

            Base detected spec (preserve or refine):
            preset=${baseSpec.preset}, aspectRatio=${baseSpec.aspectRatio}, captionsEnabled=${baseSpec.captionsEnabled}, borderStyle=${baseSpec.borderStyle.name}, colorGrade=${baseSpec.colorGrade.name}, motionPreset=${baseSpec.motionPreset.name}, realEstateEnabled=${baseSpec.realEstate.enabled}

            User Instruction: "$commandOrPrompt"
            Video durationMs: $safeDuration

            Return ONLY JSON:
            {
              "preset": "${baseSpec.preset}",
              "aspectRatio": "9:16 | 16:9 | 1:1 | 3:4 | 4:5",
              "speedMultiplier": 1.0,
              "motionPreset": "ZOOM_IN | ZOOM_OUT | PAN_RIGHT | ORBIT_DRIFT | PULSE_ZOOM | STATIC",
              "zoomIntensity": 0.14,
              "colorGrade": "NONE | VIVID | TEAL_ORANGE | NOIR_BW | WARM_SUNSET | CRISP_STUDIO | CINEMA",
              "vignetteStrength": 0.25,
              "borderStyle": "NONE | SOLID | GRADIENT | DOUBLE | ROUNDED_AMBIENT",
              "borderColorHex": "#D97757",
              "borderWidthDp": 10.0,
              "blurEnabled": false,
              "blurY": 0.76,
              "blurHeight": 0.14,
              "captionsEnabled": ${baseSpec.captionsEnabled},
              "captionStyle": "PILL | OUTLINE | BAR",
              "captionPosition": "BOTTOM | CENTER | TOP",
              "hookHeadline": "Short bold top banner title (optional or empty string)",
              "lowerThirdTitle": "Clean lower-third name/brand tag (optional or empty string)",
              "progressBarEnabled": ${baseSpec.progressBarEnabled},
              "realEstate": {
                "enabled": ${baseSpec.realEstate.enabled},
                "price": "e.g. $1,250,000 or 4,500 သိန်း",
                "location": "e.g. Bahan, Yangon",
                "sizeSqft": "e.g. 2,850 sqft",
                "bedsBaths": "e.g. 4 Bed • 4 Bath",
                "propertyType": "e.g. Luxury Villa",
                "agentCta": "Call / DM for Private Viewing"
              },
              "cues": [
                {
                  "startMs": 0,
                  "endMs": 2800,
                  "englishText": "Spoken or scene English text",
                  "burmeseText": "Natural Burmese (Myanmar Unicode) subtitle line"
                }
              ]
            }
            If captions are requested or audio/speech is present, ALWAYS include 3 to 8 accurate timed Burmese (Myanmar Unicode) subtitle cues spanning 0 to $safeDuration ms.
        """.trimIndent()

        val rawAi = runCatching {
            completeCombinedPoolText(
                settings = settings,
                prompt = prompt,
                attachedImages = keyframes.take(2),
                attachedAudioBytes = audioBytes,
                onModelAutoMigrated = onModelAutoMigrated
            )
        }.getOrNull()

        val parsed = rawAi?.let { extractJsonObjectText(it) }?.let { txt ->
            runCatching { JSONObject(txt) }.getOrNull()
        } ?: return@withContext baseSpec

        val nextNum = ((currentSpec?.specId?.substringAfter("SPEC ")?.toIntOrNull()) ?: 0) + 1
        val nextSpecId = String.format("SPEC %02d", nextNum)

        val cuesArr = parsed.optJSONArray("cues") ?: JSONArray()
        val parsedCues = mutableListOf<SubtitleCue>()
        for (i in 0 until cuesArr.length()) {
            val c = cuesArr.optJSONObject(i) ?: continue
            val start = c.optLong("startMs", (i * safeDuration) / cuesArr.length().coerceAtLeast(1))
            val end = c.optLong("endMs", ((i + 1) * safeDuration) / cuesArr.length().coerceAtLeast(1))
                .coerceAtLeast(start + 700L)
                .coerceAtMost(safeDuration)
            val my = c.optString("burmeseText").trim()
            val en = c.optString("englishText").trim()
            if (my.isNotEmpty() || en.isNotEmpty()) {
                parsedCues.add(
                    SubtitleCue(
                        id = UUID.randomUUID().toString().take(8),
                        startMs = start.coerceIn(0L, safeDuration),
                        endMs = end,
                        englishText = en.ifBlank { my },
                        burmeseText = my.ifBlank { en }
                    )
                )
            }
        }

        val reJson = parsed.optJSONObject("realEstate")
        val parsedRealEstate = if (reJson != null) {
            val enabled = reJson.optBoolean("enabled", baseSpec.realEstate.enabled)
            RealEstateGraphicsSpec(
                enabled = enabled || baseSpec.realEstate.enabled,
                price = reJson.optString("price").ifBlank { baseSpec.realEstate.price.ifBlank { "4,800 သိန်း" } },
                location = reJson.optString("location").ifBlank { baseSpec.realEstate.location.ifBlank { "Yangon · Prime District" } },
                sizeSqft = reJson.optString("sizeSqft").ifBlank { baseSpec.realEstate.sizeSqft.ifBlank { "2,600 sqft" } },
                bedsBaths = reJson.optString("bedsBaths").ifBlank { baseSpec.realEstate.bedsBaths.ifBlank { "3 Bed • 3 Bath" } },
                propertyType = reJson.optString("propertyType").ifBlank { baseSpec.realEstate.propertyType },
                agentCta = reJson.optString("agentCta").ifBlank { baseSpec.realEstate.agentCta }
            )
        } else {
            baseSpec.realEstate
        }

        val borderColorParsed = runCatching {
            val hex = parsed.optString("borderColorHex").trim()
            if (hex.startsWith("#")) Color.parseColor(hex) else baseSpec.borderColorHex
        }.getOrDefault(baseSpec.borderColorHex)

        val blurEnabled = parsed.optBoolean("blurEnabled", baseSpec.blurBox.enabled)

        baseSpec.copy(
            specId = nextSpecId,
            preset = parsed.optString("preset").ifBlank { baseSpec.preset },
            aspectRatio = parsed.optString("aspectRatio").ifBlank { baseSpec.aspectRatio },
            speedMultiplier = parsed.optDouble("speedMultiplier", baseSpec.speedMultiplier.toDouble()).toFloat().coerceIn(0.6f, 2.0f),
            motionPreset = runCatching {
                VideoMotionPreset.valueOf(parsed.optString("motionPreset"))
            }.getOrDefault(baseSpec.motionPreset),
            zoomIntensity = parsed.optDouble("zoomIntensity", baseSpec.zoomIntensity.toDouble()).toFloat().coerceIn(0f, 0.35f),
            colorGrade = runCatching {
                VideoColorGrade.valueOf(parsed.optString("colorGrade"))
            }.getOrDefault(baseSpec.colorGrade),
            vignetteStrength = parsed.optDouble("vignetteStrength", baseSpec.vignetteStrength.toDouble()).toFloat().coerceIn(0f, 0.85f),
            borderStyle = runCatching {
                VideoBorderStyle.valueOf(parsed.optString("borderStyle"))
            }.getOrDefault(baseSpec.borderStyle),
            borderColorHex = borderColorParsed,
            borderWidthDp = parsed.optDouble("borderWidthDp", baseSpec.borderWidthDp.toDouble()).toFloat().coerceIn(4f, 28f),
            blurBox = baseSpec.blurBox.copy(
                enabled = blurEnabled,
                y = parsed.optDouble("blurY", baseSpec.blurBox.y.toDouble()).toFloat().coerceIn(0.05f, 0.85f),
                height = parsed.optDouble("blurHeight", baseSpec.blurBox.height.toDouble()).toFloat().coerceIn(0.08f, 0.30f)
            ),
            captionsEnabled = parsed.optBoolean("captionsEnabled", baseSpec.captionsEnabled) || parsedCues.isNotEmpty(),
            captionStyle = runCatching {
                CaptionStyleOption.valueOf(parsed.optString("captionStyle"))
            }.getOrDefault(baseSpec.captionStyle),
            captionPosition = runCatching {
                CaptionPosition.valueOf(parsed.optString("captionPosition"))
            }.getOrDefault(baseSpec.captionPosition),
            hookHeadline = parsed.optString("hookHeadline").trim().takeIf { it.isNotEmpty() } ?: baseSpec.hookHeadline,
            lowerThirdTitle = parsed.optString("lowerThirdTitle").trim().takeIf { it.isNotEmpty() } ?: baseSpec.lowerThirdTitle,
            progressBarEnabled = parsed.optBoolean("progressBarEnabled", baseSpec.progressBarEnabled),
            realEstate = parsedRealEstate,
            cues = if (parsedCues.isNotEmpty()) parsedCues else baseSpec.cues,
            originalVolume = baseSpec.originalVolume,
            dubVolume = baseSpec.dubVolume
        )
    }

    private fun buildHeuristicVideoEditSpec(
        commandOrPrompt: String,
        durationMs: Long,
        defaultAspectRatio: AspectRatioOption,
        currentSpec: VideoEditSpec?
    ): VideoEditSpec {
        val lower = commandOrPrompt.lowercase()
        val start = currentSpec ?: VideoEditSpec(
            specId = "SPEC 01",
            commandLabel = commandOrPrompt.take(42).ifBlank { "/effects profile" },
            aspectRatio = defaultAspectRatio.label
        )

        val borderRequested = "border" in lower || "frame" in lower || "နယ်စပ်" in lower || "ဘောင်" in lower
        val dubbingRequested = "dub" in lower || "burmese voice" in lower || "myanmar voice" in lower ||
            "replace english" in lower || "replace speech" in lower || "remove english" in lower ||
            "mute english" in lower || "mute original" in lower || "အသံသွင်း" in lower ||
            "မြန်မာအသံ" in lower || "အသံဖျက်" in lower
        val keepAmbience = "keep background" in lower || "keep ambience" in lower || "ambience on" in lower ||
            "နောက်ခံသံ" in lower
        val unmuteOriginal = "restore original" in lower || "keep original speech" in lower || "ambience off" in lower
        val captionsRequested = "/captions" in lower || "caption" in lower || "subtitle" in lower || "subtitles" in lower ||
            "စာတန်း" in lower || "မြန်မာစာ" in lower || "viralsub" in lower || dubbingRequested
        val realEstateRequested = "/effects realestate" in lower || "realestate" in lower || "real estate" in lower ||
            "property" in lower || "condo" in lower || "villa" in lower || "house" in lower || "အိမ်ခြံမြေ" in lower || "ကွန်ဒို" in lower
        val blurRequested = "/effects blur" in lower || "blur" in lower || "watermark" in lower || "ဝါး" in lower
        val noirRequested = "noir" in lower || "b&w" in lower || "black and white" in lower || "grayscale" in lower
        val ratio = when {
            "16:9" in lower || "youtube" in lower || "landscape" in lower -> "16:9"
            "1:1" in lower || "square" in lower -> "1:1"
            "9:16" in lower || "tiktok" in lower || "reels" in lower || "shorts" in lower -> "9:16"
            else -> start.aspectRatio
        }

        val preset = when {
            "/effects viral" in lower -> "viral"
            "/effects cinema" in lower -> "cinema"
            "/effects clean" in lower -> "clean"
            "/effects captions" in lower || "/captions" in lower -> "captions"
            "/effects zoom" in lower || "/motion" in lower -> "zoom"
            "/effects blur" in lower -> "blur"
            "/effects speed" in lower -> "speed"
            "/effects grade" in lower || "/grade" in lower -> "grade"
            realEstateRequested -> "realestate"
            else -> "profile"
        }

        val colorGrade = when {
            noirRequested -> VideoColorGrade.NOIR_BW
            preset == "cinema" -> VideoColorGrade.TEAL_ORANGE
            preset == "viral" || preset == "profile" -> VideoColorGrade.VIVID
            preset == "clean" -> VideoColorGrade.CRISP_STUDIO
            "warm" in lower || "sunset" in lower -> VideoColorGrade.WARM_SUNSET
            else -> start.colorGrade
        }

        val motion = when {
            preset == "viral" || "pulse" in lower || "beat" in lower -> VideoMotionPreset.PULSE_ZOOM
            preset == "cinema" -> VideoMotionPreset.ZOOM_OUT
            preset == "zoom" -> VideoMotionPreset.ZOOM_IN
            "pan" in lower -> VideoMotionPreset.PAN_RIGHT
            "orbit" in lower -> VideoMotionPreset.ORBIT_DRIFT
            else -> start.motionPreset
        }

        val borderStyle = when {
            "gradient" in lower -> VideoBorderStyle.GRADIENT
            "double" in lower -> VideoBorderStyle.DOUBLE
            "ambient" in lower || "rounded" in lower -> VideoBorderStyle.ROUNDED_AMBIENT
            borderRequested || preset == "viral" -> VideoBorderStyle.GRADIENT
            preset == "clean" -> VideoBorderStyle.NONE
            else -> start.borderStyle
        }

        val speed = when {
            "2x" in lower -> 1.8f
            "1.5x" in lower -> 1.5f
            "1.25x" in lower || "fast" in lower || preset == "speed" -> 1.25f
            "slow" in lower || "0.75x" in lower -> 0.8f
            else -> start.speedMultiplier
        }

        val nextNum = ((currentSpec?.specId?.substringAfter("SPEC ")?.toIntOrNull()) ?: 0) + 1

        val resolvedDubVolume = when {
            dubbingRequested -> 1.0f
            else -> start.dubVolume
        }
        val resolvedOriginalVolume = when {
            unmuteOriginal -> 1.0f
            keepAmbience -> 0.16f
            dubbingRequested -> 0.0f
            else -> start.originalVolume
        }

        return start.copy(
            specId = String.format("SPEC %02d", nextNum),
            commandLabel = commandOrPrompt.trim().take(46).ifBlank { "/effects $preset" },
            preset = if (dubbingRequested) "burmese-dub" else preset,
            aspectRatio = ratio,
            speedMultiplier = speed,
            motionPreset = motion,
            colorGrade = colorGrade,
            vignetteStrength = if (preset == "cinema" || preset == "viral") 0.36f else start.vignetteStrength,
            borderStyle = borderStyle,
            blurBox = start.blurBox.copy(enabled = blurRequested || start.blurBox.enabled),
            captionsEnabled = captionsRequested || preset == "viral" || start.captionsEnabled,
            progressBarEnabled = preset == "viral" || "progress" in lower || start.progressBarEnabled,
            cues = start.cues,
            originalVolume = resolvedOriginalVolume,
            dubVolume = resolvedDubVolume,
            realEstate = if (realEstateRequested) {
                start.realEstate.copy(enabled = true)
            } else {
                start.realEstate
            }
        )
    }

    private fun extractJsonObjectText(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
    }

    suspend fun generateRecapAnalysis(
        apiKeys: List<String>,
        selectedModelId: String,
        keyframes: List<Bitmap>,
        audioBytes: ByteArray? = null,
        audioMime: String = "audio/mp4",
        durationMs: Long,
        userInstruction: String,
        voiceProfileName: String,
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {},
        onModelAutoMigrated: suspend (String) -> Unit = {}
    ): RecapAnalysisResult = withContext(Dispatchers.IO) {
        val poolGeminiKeys = ApiKeyPoolScheduler.prioritizeKeys(
            (apiKeys + fallbackSettings?.activeKeysFor(AiProvider.GEMINI).orEmpty()).distinct()
        )
        val nonGeminiCandidates = fallbackSettings?.fallbackProviderCandidates()
            ?.filter { it.first != AiProvider.GEMINI && it.second.isNotEmpty() }
            .orEmpty()

        if (poolGeminiKeys.isEmpty() && nonGeminiCandidates.isEmpty()) {
            throw MissingOrInvalidApiKeyException(
                "Please add an active API Key in AI Hub & Model settings."
            )
        }

        val safeDuration = durationMs.coerceAtLeast(6_000L)
        val maxKeyframesForClip = if (safeDuration > 45_000L) 4 else 5

        val parts = JSONArray()
        if (audioBytes != null && audioBytes.size <= MAX_INLINE_MEDIA_BYTES) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", audioMime)
                        .put("data", Base64.encodeToString(audioBytes, Base64.NO_WRAP))
                )
            )
        }
        keyframes.take(maxKeyframesForClip).forEachIndexed { index, frame ->
            parts.put(encodeBitmapPart(frame))
            parts.put(JSONObject().put("text", "Video keyframe ${index + 1} sampled across ${safeDuration / 1000}s clip."))
        }

        val instruction = """
            Analyze this video clip (duration ${safeDuration}ms) for a Burmese One-Click Video Recap.
            Voice actor style: $voiceProfileName.
            User direction: $userInstruction.

            Return ONLY valid JSON with these exact keys:
            {
              "originalTranscript": "Full accurate English speech & action transcript across the clip.",
              "burmeseScript": "Natural, vivid Burmese (Myanmar Unicode) storytelling voiceover script matching ${safeDuration}ms.",
              "hookHeadline": "Bold high-CTR Burmese & English viral thumbnail hook title (max 8 words).",
              "suggestedBlurY": 0.76,
              "suggestedBlurHeight": 0.14,
              "cues": [
                {
                  "startMs": 0,
                  "endMs": 3000,
                  "englishText": "Concise original English phrase",
                  "burmeseText": "Concise well-timed Burmese subtitle phrase (max 12 words)"
                }
              ]
            }
            Ensure 4 to 8 sequential subtitle cues spanning 0ms to ${safeDuration}ms cleanly.
        """.trimIndent()
        parts.put(JSONObject().put("text", instruction))

        val payload = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("maxOutputTokens", SAFE_DEFAULT_MAX_TOKENS)
            )
            .toString()

        val initialModels = buildModelFallbackChain(selectedModelId)
        var rawJsonString = ""
        var lastError: Exception? = null
        var rejectedCount = 0
        var sawRateLimit = false
        var keysAttempted = 0

        val recapGeminiBase = fallbackSettings?.endpointFor(AiProvider.GEMINI)
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.trimEnd('/')
            ?: GEMINI_BASE

        for ((keyIndex, key) in poolGeminiKeys.withIndex()) {
            if (keyIndex > 0) {
                onProgressStatus("Rotating to Gemini key #${keyIndex + 1} of ${poolGeminiKeys.size} in combined pool…")
                delay(650L)
            }
            keysAttempted++
            val tried = mutableSetOf<String>()
            var keyExhausted = false
            var sawUnavailable = false

            suspend fun attemptRecap(modelId: String, allowBackoff503: Boolean): Boolean {
                tried.add(modelId)
                var attempt = 0
                while (attempt < 2) {
                    currentCoroutineContext().ensureActive()
                    val req = Request.Builder()
                        .url("$recapGeminiBase/models/$modelId:generateContent")
                        .addHeader("x-goog-api-key", key.trim())
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    var retryTransient = false
                    httpClient.newCall(req).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            if (isApiKeyRejected(res.code, raw)) {
                                rejectedCount++
                                keyExhausted = true
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "HTTP ${res.code}")
                                lastError = MissingOrInvalidApiKeyException(
                                    "Gemini key #${keyIndex + 1} rejected (HTTP ${res.code})."
                                )
                                return false
                            }
                            if (res.code == 429) {
                                sawRateLimit = true
                                ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "HTTP 429")
                                keyExhausted = true
                                lastError = IllegalStateException("Rate limited on Gemini key #${keyIndex + 1}")
                                return false
                            }
                            if (res.code in listOf(404, 500, 502, 503, 504)) {
                                sawUnavailable = true
                            }
                            if (res.code in listOf(503, 500, 502, 504) && allowBackoff503 && attempt == 0) {
                                lastError = IllegalStateException("Recap model $modelId busy (${res.code})")
                                retryTransient = true
                                return@use
                            }
                            if (res.code in listOf(503, 500, 502, 504)) {
                                ApiKeyPoolScheduler.markKeyCooldown(key, 30_000L, "HTTP ${res.code}")
                            }
                            if (isModelFallbackEligible(res.code, raw)) {
                                lastError = IllegalStateException("Recap model $modelId unavailable (${res.code})")
                                return false
                            }
                            lastError = IllegalStateException("Gemini Recap (${res.code}): ${extractApiMessage(raw)}")
                            return false
                        }
                        val text = extractTextFromCandidate(JSONObject(raw))
                        if (text.isNotBlank()) {
                            ApiKeyPoolScheduler.recordKeySuccess(key)
                            rawJsonString = text
                            return true
                        }
                    }
                    if (retryTransient) {
                        attempt++
                        delay(700L * attempt)
                        continue
                    }
                    return false
                }
                return false
            }

            for (modelId in initialModels) {
                try {
                    if (attemptRecap(modelId, allowBackoff503 = true)) {
                        if (modelId != selectedModelId.trim()) {
                            onModelAutoMigrated(modelId)
                        }
                        break
                    }
                    if (keyExhausted) break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }

            if (rawJsonString.isNotBlank()) break

            if (!keyExhausted && sawUnavailable) {
                val liveModels = discoverLiveFlashModels(
                    apiKey = key,
                    exclude = tried,
                    geminiEndpointBase = recapGeminiBase
                )
                for (liveModel in liveModels.take(4)) {
                    try {
                        delay(450L)
                        if (attemptRecap(liveModel, allowBackoff503 = false)) {
                            onModelAutoMigrated(liveModel)
                            break
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                    }
                }
            }

            if (rawJsonString.isNotBlank()) break
        }

        if (rawJsonString.isBlank() && nonGeminiCandidates.isNotEmpty() && fallbackSettings != null) {
            val poolPrompt = """
                Analyze these video keyframes (duration ${safeDuration}ms) for a Burmese One-Click Video Recap.
                Voice actor style: $voiceProfileName.
                User direction: $userInstruction.

                Return ONLY valid JSON with these exact keys:
                {
                  "originalTranscript": "Full accurate English speech & action transcript across the clip.",
                  "burmeseScript": "Natural, vivid Burmese (Myanmar Unicode) storytelling voiceover script matching ${safeDuration}ms.",
                  "hookHeadline": "Bold high-CTR Burmese & English viral thumbnail hook title (max 8 words).",
                  "suggestedBlurY": 0.76,
                  "suggestedBlurHeight": 0.14,
                  "cues": [
                    {
                      "startMs": 0,
                      "endMs": 3000,
                      "englishText": "Concise original English phrase",
                      "burmeseText": "Concise well-timed Burmese subtitle phrase (max 12 words)"
                    }
                  ]
                }
            """.trimIndent()

            for ((prov, rawProvKeys) in nonGeminiCandidates) {
                val orderedKeys = ApiKeyPoolScheduler.prioritizeKeys(rawProvKeys)
                for (singleKey in orderedKeys) {
                    keysAttempted++
                    onProgressStatus("Rotating to ${prov.displayName} key in combined pool…")
                    delay(650L)
                    try {
                        val sb = StringBuilder()
                        streamMultiProviderChatReply(
                            provider = prov,
                            apiKeys = listOf(singleKey),
                            selectedModelId = fallbackSettings.activeModelFor(prov),
                            prompt = poolPrompt,
                            historyMessages = emptyList(),
                            attachedImages = keyframes.take(2)
                        ).collect { partial ->
                            sb.clear()
                            sb.append(partial)
                        }
                        val attempt = sb.toString()
                        if ("{" in attempt) {
                            ApiKeyPoolScheduler.recordKeySuccess(singleKey)
                            rawJsonString = attempt
                            break
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = e.message.orEmpty()
                        if ("429" in msg || "quota" in msg.lowercase() || "rate limit" in msg.lowercase()) {
                            sawRateLimit = true
                        }
                        ApiKeyPoolScheduler.markKeyCooldown(singleKey, 60_000L, msg.take(40))
                        lastError = e
                    }
                }
                if (rawJsonString.isNotBlank()) break
            }
        }

        if (rawJsonString.isBlank()) {
            if (rejectedCount >= poolGeminiKeys.size && poolGeminiKeys.isNotEmpty() && nonGeminiCandidates.isEmpty()) {
                throw MissingOrInvalidApiKeyException(
                    "All API key(s) in your pool were rejected. Open AI Hub Settings to verify or add a valid key."
                )
            }
            if (sawRateLimit) {
                throw IllegalStateException(
                    "All $keysAttempted active key(s) & fallback models across your combined pool hit 429 rate limits. Wait ~60s or add another key in AI Hub."
                )
            }
            throw lastError ?: IllegalStateException(
                "Unable to analyze video across all $keysAttempted key(s) & fallback models. Tap Retry."
            )
        }

        val cleanJsonText = rawJsonString
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
            .let { str ->
                val start = str.indexOf('{')
                val end = str.lastIndexOf('}')
                if (start >= 0 && end > start) str.substring(start, end + 1) else str
            }

        val json = JSONObject(cleanJsonText)
        val originalTranscript = json.optString("originalTranscript").ifBlank { "Visual sequence analyzed." }
        val burmeseScript = json.optString("burmeseScript").ifBlank { "ဒီဗီဒီယိုထဲက အဖြစ်အပျက်ကို ကြည့်လိုက်ကြရအောင်။" }
        val hookHeadline = json.optString("hookHeadline").ifBlank { "မယုံနိုင်စရာ ဇာတ်ဝင်ခန်း!" }
        val blurY = json.optDouble("suggestedBlurY", 0.76).toFloat().coerceIn(0.05f, 0.85f)
        val blurH = json.optDouble("suggestedBlurHeight", 0.14).toFloat().coerceIn(0.08f, 0.30f)

        val cuesArray = json.optJSONArray("cues") ?: JSONArray()
        val parsedCues = mutableListOf<SubtitleCue>()
        for (i in 0 until cuesArray.length()) {
            val item = cuesArray.optJSONObject(i) ?: continue
            val start = item.optLong("startMs", (i * safeDuration) / cuesArray.length().coerceAtLeast(1))
            val end = item.optLong("endMs", ((i + 1) * safeDuration) / cuesArray.length().coerceAtLeast(1))
                .coerceAtLeast(start + 800L)
                .coerceAtMost(safeDuration)
            parsedCues.add(
                SubtitleCue(
                    id = UUID.randomUUID().toString().take(8),
                    startMs = start.coerceIn(0L, safeDuration),
                    endMs = end,
                    englishText = item.optString("englishText"),
                    burmeseText = item.optString("burmeseText")
                )
            )
        }

        if (parsedCues.isEmpty()) {
            parsedCues.add(
                SubtitleCue(
                    id = UUID.randomUUID().toString().take(8),
                    startMs = 0L,
                    endMs = safeDuration,
                    englishText = originalTranscript.take(120),
                    burmeseText = burmeseScript.take(120)
                )
            )
        }

        RecapAnalysisResult(
            originalTranscript = originalTranscript,
            burmeseScript = burmeseScript,
            hookHeadline = hookHeadline,
            cues = parsedCues,
            suggestedBlurBox = BlurBoxState(
                enabled = true,
                x = 0.08f,
                y = blurY,
                width = 0.84f,
                height = blurH,
                intensity = 0.78f
            ),
            segmentSummaries = listOf(
                "00:00 – ${formatDurationClock(safeDuration)} (${formatDurationMinutesSeconds(safeDuration)})"
            ),
            analyzedDurationMs = safeDuration
        )
    }

    suspend fun generateLongVideoSegmentedRecap(
        apiKeys: List<String>,
        selectedModelId: String,
        totalDurationMs: Long,
        userInstruction: String,
        voiceProfileName: String,
        extractSegmentKeyframes: suspend (startMs: Long, endMs: Long, count: Int) -> List<Bitmap>,
        extractSegmentAudio: suspend (startMs: Long, endMs: Long, maxBytes: Int) -> ByteArray?,
        fallbackSettings: ByokSettings? = null,
        onProgressStatus: suspend (String) -> Unit = {},
        onModelAutoMigrated: suspend (String) -> Unit = {}
    ): RecapAnalysisResult = withContext(Dispatchers.IO) {
        val safeTotal = totalDurationMs.coerceAtLeast(6_000L)
        if (safeTotal <= 120_000L) {
            val frames = extractSegmentKeyframes(0L, safeTotal, 5)
            val audio = extractSegmentAudio(0L, safeTotal, 9 * 1024 * 1024)
            return@withContext generateRecapAnalysis(
                apiKeys = apiKeys,
                selectedModelId = selectedModelId,
                keyframes = frames,
                audioBytes = audio,
                durationMs = safeTotal,
                userInstruction = userInstruction,
                voiceProfileName = voiceProfileName,
                fallbackSettings = fallbackSettings,
                onProgressStatus = onProgressStatus,
                onModelAutoMigrated = onModelAutoMigrated
            )
        }

        val targetSegmentLenMs = when {
            safeTotal >= 3_600_000L -> 300_000L // 5-min windows for >= 1h videos
            safeTotal >= 900_000L -> 180_000L   // 3-min windows for 15m-60m videos
            else -> 120_000L                    // 2-min windows for 2m-15m videos
        }
        val windows = mutableListOf<Pair<Long, Long>>()
        var cursor = 0L
        while (cursor < safeTotal) {
            val end = (cursor + targetSegmentLenMs).coerceAtMost(safeTotal)
            if (end - cursor < 15_000L && windows.isNotEmpty()) {
                val prev = windows.removeAt(windows.lastIndex)
                windows.add(prev.first to safeTotal)
            } else {
                windows.add(cursor to end)
            }
            cursor = end
        }

        val transcripts = mutableListOf<String>()
        val burmeseScripts = mutableListOf<String>()
        val mergedCues = mutableListOf<SubtitleCue>()
        val segmentSummaries = mutableListOf<String>()
        var chosenHook = ""
        var bestBlurBox: BlurBoxState? = null

        for ((idx, window) in windows.withIndex()) {
            currentCoroutineContext().ensureActive()
            val (segStart, segEnd) = window
            val segDuration = (segEnd - segStart).coerceAtLeast(5_000L)
            val startLabel = formatDurationClock(segStart)
            val endLabel = formatDurationClock(segEnd)
            onProgressStatus(
                "Analyzing Segment ${idx + 1}/${windows.size} ($startLabel – $endLabel · ${formatDurationMinutesSeconds(segEnd - segStart)})..."
            )
            val segFrames = extractSegmentKeyframes(segStart, segEnd, 4)
            val segAudio = extractSegmentAudio(segStart, segEnd, 8 * 1024 * 1024)
            val segPrompt = """
                $userInstruction
                [LONG VIDEO SEGMENT ${idx + 1}/${windows.size}]
                Absolute segment window: $startLabel to $endLabel (segment length ${formatDurationMinutesSeconds(segDuration)}).
                Return timestamps in `cues` relative to this segment starting from 0 to $segDuration ms, maintaining continuity with prior story beats.
            """.trimIndent()

            val segResult = generateRecapAnalysis(
                apiKeys = apiKeys,
                selectedModelId = selectedModelId,
                keyframes = segFrames,
                audioBytes = segAudio,
                durationMs = segDuration,
                userInstruction = segPrompt,
                voiceProfileName = voiceProfileName,
                fallbackSettings = fallbackSettings,
                onProgressStatus = { status ->
                    onProgressStatus("Segment ${idx + 1}/${windows.size} ($startLabel–$endLabel): $status")
                },
                onModelAutoMigrated = onModelAutoMigrated
            )
            segFrames.forEach { runCatching { if (!it.isRecycled) it.recycle() } }

            if (chosenHook.isBlank() && segResult.hookHeadline.isNotBlank()) {
                chosenHook = segResult.hookHeadline
            }
            if (bestBlurBox == null) bestBlurBox = segResult.suggestedBlurBox

            transcripts.add("[$startLabel – $endLabel] ${segResult.originalTranscript.trim()}")
            burmeseScripts.add("[$startLabel – $endLabel] ${segResult.burmeseScript.trim()}")
            segmentSummaries.add("✓ Segment ${idx + 1}/${windows.size} · $startLabel – $endLabel (${formatDurationMinutesSeconds(segDuration)})")

            val prevCueEnd = mergedCues.lastOrNull()?.endMs ?: 0L
            for (cue in segResult.cues) {
                val absStart = (segStart + cue.startMs).coerceIn(prevCueEnd, safeTotal - 400L)
                val absEnd = (segStart + cue.endMs).coerceIn(absStart + 500L, segEnd.coerceAtMost(safeTotal))
                mergedCues.add(
                    cue.copy(
                        id = UUID.randomUUID().toString().take(8),
                        startMs = absStart,
                        endMs = absEnd
                    )
                )
            }
            onProgressStatus("Completed Segment ${idx + 1}/${windows.size} ✓ ($startLabel – $endLabel)")
        }

        RecapAnalysisResult(
            originalTranscript = transcripts.joinToString("\n\n"),
            burmeseScript = burmeseScripts.joinToString("\n\n"),
            hookHeadline = chosenHook.ifBlank { "မယုံနိုင်စရာ ဇာတ်ဝင်ခန်း!" },
            cues = mergedCues,
            suggestedBlurBox = bestBlurBox ?: BlurBoxState(
                enabled = true,
                x = 0.08f,
                y = 0.76f,
                width = 0.84f,
                height = 0.14f,
                intensity = 0.78f
            ),
            segmentSummaries = segmentSummaries,
            analyzedDurationMs = safeTotal
        )
    }

    suspend fun generateViralThumbnail(
        apiKeys: List<String>,
        dramaticFrame: Bitmap,
        hookHeadline: String,
        aspectRatio: AspectRatioOption,
        fallbackSettings: ByokSettings? = null
    ): Bitmap {
        return runCatching {
            generateOrEditImagesWithPool(
                apiKeys = apiKeys,
                prompt = "Transform this dramatic video frame into a high-CTR viral YouTube/TikTok thumbnail. " +
                    "Enhance cinematic contrast, rim lighting, and emotional intensity. " +
                    "Add bold, high-contrast headline typography reading: \"$hookHeadline\" in a clean viral creator layout.",
                sourceImages = listOf(dramaticFrame),
                aspectRatio = aspectRatio,
                fallbackSettings = fallbackSettings
            )
        }.getOrElse {
            renderClientSideViralThumbnail(dramaticFrame, hookHeadline)
        }
    }

    suspend fun synthesizeGeminiTtsPcm(
        apiKey: String,
        text: String,
        voiceName: String,
        targetSampleRate: Int = 22050
    ): ShortArray? = synthesizeGeminiTtsPcmWithPool(
        apiKeys = listOf(apiKey),
        text = text,
        voiceName = voiceName,
        targetSampleRate = targetSampleRate
    )

    suspend fun synthesizeGeminiTtsPcmWithPool(
        apiKeys: List<String>,
        text: String,
        voiceName: String,
        targetSampleRate: Int = 22050
    ): ShortArray? = synthesizeGeminiTtsPcmWithPoolDetailed(
        apiKeys = apiKeys,
        text = text,
        voiceName = voiceName,
        targetSampleRate = targetSampleRate
    ).getOrNull()

    suspend fun synthesizeGeminiTtsPcmWithPoolDetailed(
        apiKeys: List<String>,
        text: String,
        voiceName: String,
        targetSampleRate: Int = 22050,
        customEndpoint: String = ""
    ): Result<ShortArray> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        val ttsBase = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: GEMINI_BASE
        val targetsGoogle = ttsBase.contains("googleapis.com", ignoreCase = true)
        val orderedKeys = ApiKeyPoolScheduler.prioritizeKeys(
            if (targetsGoogle) apiKeys.filter { ByokSettings.isGeminiCompatibleKey(it) } else apiKeys
        )
        if (orderedKeys.isEmpty() || cleanText.isEmpty()) {
            return@withContext Result.failure(MissingOrInvalidApiKeyException("No valid Gemini TTS key active."))
        }

        val ttsPrompt = if (containsMyanmarScript(cleanText)) {
            buildString {
                appendLine("Read the following Myanmar (Burmese, my-MM) narration script aloud in a clear, warm, natural Burmese voice.")
                appendLine("Stay strictly in standard spoken Burmese throughout every word and number. Do NOT switch to English pronunciation or add extra words.")
                appendLine()
                append(cleanText)
            }
        } else {
            buildString {
                appendLine("Read the following narration script aloud in a clear, warm, natural studio voice.")
                appendLine("Speak every sentence faithfully without adding extra commentary.")
                appendLine()
                append(cleanText)
            }
        }

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", ttsPrompt))
                    )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceName)
                            )
                        )
                    )
            )
            .toString()

        val ttsModels = listOf(
            "gemini-2.5-flash-preview-tts",
            "gemini-2.5-pro-preview-tts"
        )
        var lastTtsError = "Gemini Neural TTS failed across all active keys"

        for (modelId in ttsModels) {
            for (cleanKey in orderedKeys) {
                var attempt = 0
                while (attempt < 2) {
                    currentCoroutineContext().ensureActive()
                    val req = Request.Builder()
                        .url("$ttsBase/models/$modelId:generateContent")
                        .addHeader("x-goog-api-key", cleanKey)
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    var retryDelayMs = 0L
                    var rejectedOrSwitchKey = false
                    val decoded = runCatching {
                        httpClient.newCall(req).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                lastTtsError = "Gemini TTS ($modelId) HTTP ${res.code}: ${SecretRedactor.sanitize(extractApiMessage(raw))}"
                                if (isApiKeyRejected(res.code, raw)) {
                                    ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 60_000L, "TTS HTTP ${res.code}")
                                    rejectedOrSwitchKey = true
                                    return@use null
                                }
                                if (res.code in listOf(429, 500, 502, 503, 504)) {
                                    if (attempt == 0) {
                                        retryDelayMs = if (res.code == 429) 950L else 600L
                                    } else {
                                        ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 35_000L, "TTS HTTP ${res.code}")
                                        rejectedOrSwitchKey = true
                                    }
                                    return@use null
                                }
                                ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 35_000L, "TTS HTTP ${res.code}")
                                rejectedOrSwitchKey = true
                                return@use null
                            }

                            val parts = JSONObject(raw).optJSONArray("candidates")
                                ?.optJSONObject(0)
                                ?.optJSONObject("content")
                                ?.optJSONArray("parts") ?: return@use null

                            for (i in 0 until parts.length()) {
                                val part = parts.optJSONObject(i) ?: continue
                                val inlineObj = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
                                val mime = inlineObj.optString("mimeType").ifBlank { inlineObj.optString("mime_type") }
                                val b64 = inlineObj.optString("data")
                                if (b64.isNotBlank() && mime.startsWith("audio/")) {
                                    val pcmBytes = Base64.decode(b64, Base64.DEFAULT)
                                    val inputRate = Regex("rate=(\\d+)").find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
                                    val shortCount = pcmBytes.size / 2
                                    if (shortCount <= 0) continue
                                    val rawShorts = ShortArray(shortCount)
                                    ByteBuffer.wrap(pcmBytes, 0, shortCount * 2)
                                        .order(ByteOrder.LITTLE_ENDIAN)
                                        .asShortBuffer()
                                        .get(rawShorts)
                                    val resampled = resampleLinearPcm(rawShorts, inputRate, targetSampleRate)
                                    if (isValidSpeechPcm(resampled, targetSampleRate)) {
                                        ApiKeyPoolScheduler.recordKeySuccess(cleanKey)
                                        return@use cleanAndFadePcm(resampled, targetSampleRate)
                                    }
                                }
                            }
                            lastTtsError = "Gemini TTS ($modelId) returned no audio bytes"
                            null
                        }
                    }.getOrElse { err ->
                        if (isTimeoutOrNetworkError(err)) {
                            ApiKeyPoolScheduler.markKeyCooldown(cleanKey, 25_000L, "Gemini TTS Timeout")
                        }
                        lastTtsError = "Gemini TTS ($modelId): ${SecretRedactor.sanitize(err.localizedMessage ?: "Network error")}"
                        null
                    }

                    if (decoded != null) return@withContext Result.success(decoded)
                    if (retryDelayMs > 0L) {
                        attempt++
                        delay(retryDelayMs)
                        continue
                    }
                    if (rejectedOrSwitchKey) break
                    break
                }
            }
        }
        Result.failure(IllegalStateException(lastTtsError))
    }

    private fun isValidSpeechPcm(pcm: ShortArray, sampleRate: Int): Boolean {
        val minSamples = (sampleRate * 120) / 1000 // at least 120ms of audio
        if (pcm.size < minSamples) return false
        var sumSq = 0.0
        var peak = 0
        for (s in pcm) {
            val v = kotlin.math.abs(s.toInt())
            if (v > peak) peak = v
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = kotlin.math.sqrt(sumSq / pcm.size)
        return peak >= 180 && rms >= 35.0
    }

    private fun cleanAndFadePcm(pcm: ShortArray, sampleRate: Int): ShortArray {
        if (pcm.isEmpty()) return pcm
        val fadeSamples = ((sampleRate * 10) / 1000).coerceIn(1, pcm.size / 4)
        var sum = 0L
        var peak = 1
        for (s in pcm) {
            sum += s
        }
        val dc = (sum / pcm.size).toInt()
        val out = ShortArray(pcm.size)
        for (i in pcm.indices) {
            val centered = (pcm[i].toInt() - dc).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val absVal = kotlin.math.abs(centered)
            if (absVal > peak) peak = absVal
            out[i] = centered.toShort()
        }
        val scale = if (peak > 29500) 29500f / peak.toFloat() else 1f
        for (i in out.indices) {
            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples.toFloat()
                i >= out.size - fadeSamples -> (out.size - 1 - i).toFloat() / fadeSamples.toFloat()
                else -> 1f
            }
            out[i] = (out[i] * scale * env).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun resampleLinearPcm(input: ShortArray, inputRate: Int, targetRate: Int): ShortArray {
        if (input.isEmpty() || inputRate == targetRate) return input
        val outLen = ((input.size.toLong() * targetRate) / inputRate).toInt().coerceAtLeast(1)
        return ShortArray(outLen) { i ->
            val srcPos = (i.toDouble() * inputRate) / targetRate
            val idx0 = srcPos.toInt().coerceIn(0, input.size - 1)
            val idx1 = (idx0 + 1).coerceAtMost(input.size - 1)
            val frac = srcPos - idx0
            val sample = input[idx0] * (1.0 - frac) + input[idx1] * frac
            sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun renderClientSideViralThumbnail(frame: Bitmap, headline: String): Bitmap {
        val out = frame.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()

        val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.45f, 0f, h,
                intArrayOf(Color.TRANSPARENT, Color.argb(230, 12, 10, 18)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.45f, w, h, gradPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 217, 119, 87)
        }
        val badgeRect = RectF(w * 0.06f, h * 0.06f, (w * 0.42f).coerceAtLeast(180f), h * 0.13f)
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgePaint)

        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (h * 0.032f).coerceIn(20f, 44f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("FIRECHAT RECAP", badgeRect.left + 16f, badgeRect.centerY() + badgeTextPaint.textSize * 0.35f, badgeTextPaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (h * 0.056f).coerceIn(30f, 74f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 0f, 3f, Color.BLACK)
        }
        val cleanHeadline = headline.ifBlank { "Must-Watch Recap!" }
        val maxTextW = (w * 0.88f).toInt().coerceAtLeast(120)
        val layout = StaticLayout.Builder.obtain(cleanHeadline, 0, cleanHeadline.length, textPaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate((w - layout.width) / 2f, (h * 0.84f - layout.height / 2f).coerceIn(24f, h - layout.height - 24f))
        layout.draw(canvas)
        canvas.restore()

        return out
    }

    private fun encodeBitmapBase64(
        bitmap: Bitmap,
        usePng: Boolean = false,
        maxDim: Int = 1280
    ): String {
        val w = bitmap.width
        val h = bitmap.height
        val scaled = if (w > maxDim || h > maxDim) {
            val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
            Bitmap.createScaledBitmap(
                bitmap,
                (w * ratio).toInt().coerceAtLeast(1),
                (h * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val baos = ByteArrayOutputStream()
        if (usePng) {
            scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
        } else {
            var q = 86
            scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
            while (baos.size() > 1_650_000 && q > 62) {
                baos.reset()
                q -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    private fun encodeBitmapPart(bitmap: Bitmap, usePng: Boolean = false): JSONObject {
        return JSONObject().put(
            "inline_data",
            JSONObject()
                .put("mime_type", if (usePng) "image/png" else "image/jpeg")
                .put("data", encodeBitmapBase64(bitmap, usePng = usePng))
        )
    }

    private fun extractTextFromCandidate(root: JSONObject): String {
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val t = part.optString("text")
            if (t.isNotEmpty()) sb.append(t)
        }
        return sb.toString()
    }

    private fun extractImageFromResponse(root: JSONObject): Bitmap? {
        // 1. Parse Interactions API steps[] (model_output -> content[] where type == "image")
        val steps = root.optJSONArray("steps")
        if (steps != null) {
            for (s in 0 until steps.length()) {
                val step = steps.optJSONObject(s) ?: continue
                if (!step.optString("type").equals("model_output", ignoreCase = true)) continue
                val content = step.optJSONArray("content") ?: continue
                for (c in 0 until content.length()) {
                    val part = content.optJSONObject(c) ?: continue
                    val pType = part.optString("type")
                    if (pType.equals("image", ignoreCase = true) || pType.isBlank()) {
                        val b64 = part.optString("data")
                            .ifBlank { part.optJSONObject("inline_data")?.optString("data").orEmpty() }
                            .ifBlank { part.optJSONObject("inlineData")?.optString("data").orEmpty() }
                            .ifBlank { part.optJSONObject("image")?.optString("data").orEmpty() }
                        if (b64.isNotBlank()) {
                            val clean = b64.substringAfter("base64,", b64)
                            val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull()
                            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                            if (bmp != null && bmp.width > 0 && bmp.height > 0) return bmp
                        }
                        val imgUrl = part.optString("uri")
                            .ifBlank { part.optString("url") }
                            .ifBlank { part.optJSONObject("image_url")?.optString("url").orEmpty() }
                        if (imgUrl.startsWith("http", ignoreCase = true)) {
                            downloadBitmapFromUrl(imgUrl)?.let { return it }
                        }
                    }
                }
            }
        }
        // 2. Parse Interactions API outputs[] array (type == "image", inline_data, or URL)
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val outObj = outputs.optJSONObject(i) ?: continue
                val b64 = outObj.optString("data")
                    .ifBlank { outObj.optJSONObject("inline_data")?.optString("data").orEmpty() }
                    .ifBlank { outObj.optJSONObject("inlineData")?.optString("data").orEmpty() }
                    .ifBlank { outObj.optJSONObject("image")?.optString("data").orEmpty() }
                if (b64.isNotBlank()) {
                    val clean = b64.substringAfter("base64,", b64)
                    val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull()
                    val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (bmp != null && bmp.width > 0 && bmp.height > 0) return bmp
                }
                val imgUrl = outObj.optString("uri")
                    .ifBlank { outObj.optString("url") }
                    .ifBlank { outObj.optJSONObject("image_url")?.optString("url").orEmpty() }
                if (imgUrl.startsWith("http", ignoreCase = true)) {
                    downloadBitmapFromUrl(imgUrl)?.let { return it }
                }
            }
        }
        // 3. Parse standard generateContent candidates[].content.parts
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineObj = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
            val b64 = inlineObj.optString("data")
            if (b64.isNotBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) return bmp
            }
        }
        return null
    }

    private fun extractApiMessage(raw: String): String {
        val parsed = runCatching {
            val root = JSONObject(raw)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("message")
        }.getOrNull()
        val rawMsg = parsed?.takeIf { it.isNotBlank() } ?: raw.take(180)
        return SecretRedactor.sanitize(rawMsg)
    }

    suspend fun generateInteractiveArtifactSpec(
        settings: ByokSettings,
        userPrompt: String,
        existingArtifact: InteractiveArtifactPayload? = null,
        historyContext: String = ""
    ): Triple<InteractiveArtifactPayload, List<LinkedReferenceItem>, String> = withContext(Dispatchers.IO) {
        val existingJson = existingArtifact?.let { art ->
            JSONObject()
                .put("title", art.title)
                .put("kind", art.kind.name)
                .put("items", JSONArray().apply {
                    art.items.forEach {
                        put(JSONObject().put("id", it.id).put("title", it.title).put("note", it.note).put("completed", it.completed).put("tag", it.tag))
                    }
                })
                .put("fields", JSONArray().apply {
                    art.fields.forEach { put(JSONObject().put("id", it.id).put("label", it.label).put("value", it.value)) }
                })
                .toString()
        }.orEmpty()

        val specPrompt = buildString {
            appendLine("Design a clean interactive Android workspace card (NOT code/HTML) for the user's request.")
            appendLine("Return ONLY valid JSON (no markdown fences) with this exact structure:")
            appendLine("""
            {
              "briefReply": "✓ Completed step 1\n✓ Completed step 2\n\nShort 1-2 sentence impact summary (no code blocks).",
              "title": "Workspace Title",
              "subtitle": "Concise 1-sentence subtitle",
              "kind": "CHECKLIST | TRACKER | PLANNER | QUIZ | FORM | REVIEWER | WORKSPACE",
              "aiActionLabel": "AI Summarize & Next Step",
              "aiActionPrompt": "Summarize open items and suggest practical next steps.",
              "items": [
                {
                  "id": "item_1",
                  "title": "Actionable task or quiz question",
                  "note": "Helpful concise context",
                  "tag": "Priority",
                  "completed": false,
                  "options": [],
                  "correctOption": ""
                }
              ],
              "fields": [
                {
                  "id": "field_1",
                  "label": "Field Label",
                  "placeholder": "Hint...",
                  "value": "",
                  "multiline": true
                }
              ],
              "linkedItems": [
                {
                  "title": "Related follow-up action",
                  "subtitle": "1-line description",
                  "statusBadge": "Next",
                  "actionPrompt": "Exact prompt to run when tapped"
                }
              ]
            }
            """.trimIndent())
            if (existingJson.isNotBlank()) {
                appendLine("\nEXISTING WORKSPACE STATE (update/apply user follow-up cleanly while keeping valid items):")
                appendLine(existingJson.take(4000))
            }
            if (historyContext.isNotBlank()) {
                appendLine("\nRECENT THREAD CONTEXT:")
                appendLine(historyContext.take(1500))
            }
            appendLine("\nUSER REQUEST:")
            appendLine(userPrompt.take(3000))
        }

        val raw = runCatching {
            completeCombinedPoolText(
                settings = settings,
                prompt = specPrompt,
                chatTierMode = settings.chatTierMode
            )
        }.getOrNull()

        val cleaned = raw?.let { extractJsonObjectText(it) }
        val parsed = cleaned?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (parsed != null) {
            val artifactId = existingArtifact?.id ?: "art_${UUID.randomUUID().toString().take(8)}"
            val rawKind = parsed.optString("kind").uppercase()
            val kind = InteractiveArtifactKind.entries.firstOrNull { it.name == rawKind }
                ?: existingArtifact?.kind
                ?: InteractiveArtifactKind.CHECKLIST
            val itemsArr = parsed.optJSONArray("items") ?: JSONArray()
            val items = buildList {
                for (i in 0 until itemsArr.length()) {
                    val o = itemsArr.optJSONObject(i) ?: continue
                    val t = o.optString("title").trim()
                    if (t.isBlank()) continue
                    val optsArr = o.optJSONArray("options")
                    val opts = if (optsArr != null) {
                        (0 until optsArr.length()).mapNotNull { optsArr.optString(it).takeIf { s -> s.isNotBlank() } }
                    } else emptyList()
                    add(
                        InteractiveArtifactItem(
                            id = o.optString("id").ifBlank { "item_${i + 1}" },
                            title = t,
                            note = o.optString("note").trim(),
                            tag = o.optString("tag").trim(),
                            completed = o.optBoolean("completed", false),
                            options = opts,
                            correctOption = o.optString("correctOption").trim()
                        )
                    )
                }
            }
            val fieldsArr = parsed.optJSONArray("fields") ?: JSONArray()
            val fields = buildList {
                for (i in 0 until fieldsArr.length()) {
                    val o = fieldsArr.optJSONObject(i) ?: continue
                    val lbl = o.optString("label").trim()
                    if (lbl.isBlank()) continue
                    add(
                        InteractiveArtifactField(
                            id = o.optString("id").ifBlank { "field_${i + 1}" },
                            label = lbl,
                            placeholder = o.optString("placeholder").trim(),
                            value = o.optString("value"),
                            multiline = o.optBoolean("multiline", true)
                        )
                    )
                }
            }
            val linkedArr = parsed.optJSONArray("linkedItems") ?: JSONArray()
            val linkedItems = buildList {
                for (i in 0 until linkedArr.length()) {
                    val o = linkedArr.optJSONObject(i) ?: continue
                    val t = o.optString("title").trim()
                    if (t.isBlank()) continue
                    add(
                        LinkedReferenceItem(
                            id = "lnk_${i + 1}",
                            title = t,
                            subtitle = o.optString("subtitle").trim(),
                            statusBadge = o.optString("statusBadge").ifBlank { "Action" },
                            actionPrompt = o.optString("actionPrompt").ifBlank { t }
                        )
                    )
                }
            }
            val payload = InteractiveArtifactPayload(
                id = artifactId,
                title = parsed.optString("title").ifBlank { existingArtifact?.title ?: "Interactive Workspace" },
                subtitle = parsed.optString("subtitle").ifBlank { "Tap items to check off, edit fields, or run AI review." },
                kind = kind,
                items = items.ifEmpty { existingArtifact?.items.orEmpty() },
                fields = fields.ifEmpty { existingArtifact?.fields.orEmpty() },
                aiActionLabel = parsed.optString("aiActionLabel").ifBlank { "AI Summarize & Next Step" },
                aiActionPrompt = parsed.optString("aiActionPrompt").ifBlank { "Summarize progress and recommend next priorities." },
                lastAiOutput = existingArtifact?.lastAiOutput.orEmpty()
            )
            val brief = parsed.optString("briefReply").ifBlank {
                "✓ Built interactive ${kind.badgeLabel.lowercase()} workspace\n✓ Enabled local save + in-card AI actions\n\nReady to check items, edit entries, or ask follow-up updates directly in chat."
            }
            return@withContext Triple(payload, linkedItems, brief)
        }

        // Fallback if JSON did not return cleanly while still respecting real API output or prompt
        val lowerPrompt = userPrompt.lowercase()
        val inferredKind = when {
            "quiz" in lowerPrompt || "test me" in lowerPrompt -> InteractiveArtifactKind.QUIZ
            "tracker" in lowerPrompt || "habit" in lowerPrompt -> InteractiveArtifactKind.TRACKER
            "plan" in lowerPrompt || "schedule" in lowerPrompt -> InteractiveArtifactKind.PLANNER
            "form" in lowerPrompt || "intake" in lowerPrompt -> InteractiveArtifactKind.FORM
            "review" in lowerPrompt || "draft" in lowerPrompt -> InteractiveArtifactKind.REVIEWER
            else -> InteractiveArtifactKind.CHECKLIST
        }
        val fallbackId = existingArtifact?.id ?: "art_${UUID.randomUUID().toString().take(8)}"
        val fallbackPayload = existingArtifact ?: InteractiveArtifactPayload(
            id = fallbackId,
            title = userPrompt.take(44).trim().ifBlank { "Interactive ${inferredKind.badgeLabel}" },
            subtitle = "Interactive workspace saved locally",
            kind = inferredKind,
            items = listOf(
                InteractiveArtifactItem(id = "i1", title = "Review core objective & priority", tag = "Step 1"),
                InteractiveArtifactItem(id = "i2", title = "Complete primary action items", tag = "Step 2"),
                InteractiveArtifactItem(id = "i3", title = "Run AI summary check when done", tag = "Step 3")
            ),
            fields = listOf(
                InteractiveArtifactField(id = "f1", label = "Notes / Draft", placeholder = "Write notes or draft updates...", multiline = true)
            )
        )
        val fallbackBrief = raw?.take(360)?.takeIf { it.isNotBlank() }
            ?: "✓ Prepared interactive ${inferredKind.badgeLabel.lowercase()} card\n✓ Ready for live edits and persistence"
        Triple(fallbackPayload, emptyList(), fallbackBrief)
    }

    data class FirecrawlScrapeResult(
        val url: String,
        val title: String,
        val markdown: String
    )

    suspend fun scrapeUrlWithFirecrawl(
        settings: ByokSettings,
        targetUrl: String
    ): Result<FirecrawlScrapeResult> = withContext(Dispatchers.IO) {
        val keys = ApiKeyPoolScheduler.prioritizeKeys(settings.activeKeysFor(AiProvider.FIRECRAWL))
        if (keys.isEmpty()) {
            return@withContext Result.failure(
                MissingOrInvalidApiKeyException("Firecrawl API key is not configured in Admin Control.")
            )
        }
        val baseUrl = settings.endpointFor(AiProvider.FIRECRAWL).ifBlank { AiProvider.FIRECRAWL.baseUrl }.trimEnd('/')
        val payload = JSONObject()
            .put("url", targetUrl)
            .put("formats", JSONArray().put("markdown"))
            .put("onlyMainContent", true)
            .toString()

        var lastError: Exception? = null
        val client = clientForAttempt(30L, 26L)
        for (rawKey in keys) {
            val key = rawKey.trim()
            try {
                val req = Request.Builder()
                    .url("$baseUrl/scrape")
                    .addHeader("Authorization", "Bearer $key")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                client.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.isSuccessful) {
                        val root = runCatching { JSONObject(body) }.getOrNull()
                        val data = root?.optJSONObject("data") ?: root
                        val markdown = data?.optString("markdown").orEmpty().trim()
                        val title = data?.optJSONObject("metadata")?.optString("title").orEmpty()
                            .ifBlank { data?.optString("title").orEmpty() }
                            .ifBlank { targetUrl }
                        if (markdown.isNotBlank()) {
                            return@withContext Result.success(
                                FirecrawlScrapeResult(
                                    url = targetUrl,
                                    title = title,
                                    markdown = markdown.take(9000)
                                )
                            )
                        }
                    }
                    if (res.code in listOf(401, 402, 403, 429, 500, 502, 503, 504)) {
                        ApiKeyPoolScheduler.markKeyCooldown(key, 60_000L, "Firecrawl HTTP ${res.code}")
                    }
                    lastError = IllegalStateException("Firecrawl HTTP ${res.code}: ${extractApiMessage(body)}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Firecrawl scrape failed across pool keys."))
    }

    suspend fun verifyE2bSandboxHealthIfConfigured(settings: ByokSettings): String? = withContext(Dispatchers.IO) {
        val keys = ApiKeyPoolScheduler.prioritizeKeys(settings.activeKeysFor(AiProvider.E2B))
        if (keys.isEmpty()) return@withContext null
        val baseUrl = settings.endpointFor(AiProvider.E2B).ifBlank { AiProvider.E2B.baseUrl }.trimEnd('/')
        val client = clientForAttempt(15L, 12L)
        for (rawKey in keys) {
            val key = rawKey.trim()
            val outcome = runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/sandboxes")
                    .addHeader("X-API-Key", key)
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    when {
                        res.isSuccessful -> "E2B Sandbox Ready"
                        res.code in listOf(401, 403) -> null
                        else -> null
                    }
                }
            }.getOrNull()
            if (outcome != null) return@withContext outcome
        }
        null
    }

    suspend fun deployHtmlToVercelIfConfigured(
        settings: ByokSettings,
        appTitle: String,
        htmlContent: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val keys = ApiKeyPoolScheduler.prioritizeKeys(settings.activeKeysFor(AiProvider.VERCEL))
        if (keys.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Vercel token is not configured in Admin Control."))
        }
        val baseUrl = settings.endpointFor(AiProvider.VERCEL).ifBlank { AiProvider.VERCEL.baseUrl }.trimEnd('/')
        val slug = appTitle.lowercase()
            .replace(Regex("[^a-z0-9-]+"), "-")
            .trim('-')
            .take(32)
            .ifBlank { "firechat-makecode" }
        val payload = JSONObject()
            .put("name", "$slug-${UUID.randomUUID().toString().take(4)}")
            .put(
                "files",
                JSONArray().put(
                    JSONObject()
                        .put("file", "index.html")
                        .put("data", htmlContent)
                )
            )
            .put("projectSettings", JSONObject().put("framework", JSONObject.NULL))
            .toString()

        val client = clientForAttempt(30L, 25L)
        var lastError: Exception? = null
        for (rawKey in keys) {
            val key = rawKey.trim()
            try {
                val req = Request.Builder()
                    .url("$baseUrl/v13/deployments")
                    .addHeader("Authorization", "Bearer $key")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                client.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.isSuccessful) {
                        val urlHost = runCatching { JSONObject(body).optString("url") }.getOrDefault("")
                        if (urlHost.isNotBlank()) {
                            val fullUrl = if (urlHost.startsWith("http")) urlHost else "https://$urlHost"
                            return@withContext Result.success(fullUrl)
                        }
                    }
                    lastError = IllegalStateException("Vercel HTTP ${res.code}: ${extractApiMessage(body)}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Vercel deployment failed."))
    }

    suspend fun generateMakeCodeAppSpec(
        settings: ByokSettings,
        userPrompt: String,
        existingArtifact: InteractiveArtifactPayload? = null,
        historyContext: String = "",
        scrapedContext: FirecrawlScrapeResult? = null,
        scrapeNote: String? = null
    ): Triple<InteractiveArtifactPayload, List<LinkedReferenceItem>, String> = withContext(Dispatchers.IO) {
        val adminInstructions = settings.sharedAdminConfig.makeCodeInstructions.trim()
        val makeCodePrompt = buildString {
            appendLine("You are MakeCode inside Firechat ai — a Principal Software Engineer & production-grade React + TypeScript + Tailwind CSS app architect.")
            if (adminInstructions.isNotBlank()) {
                appendLine("\nADMIN MAKECODE STACK & ARCHITECTURE INSTRUCTIONS (Follow strictly):")
                appendLine(adminInstructions.take(2500))
            }
            if (scrapedContext != null) {
                appendLine("\nREAL FIRECRAWL SCRAPED WEBSITE CONTEXT (${scrapedContext.url} — ${scrapedContext.title}):")
                appendLine(scrapedContext.markdown.take(6000))
            } else if (!scrapeNote.isNullOrBlank()) {
                appendLine("\nWEB SCRAPING NOTE: $scrapeNote")
            }
            if (existingArtifact != null && existingArtifact.sourceCode.isNotBlank()) {
                appendLine("\nEXISTING MAKECODE APP (${existingArtifact.title}) — UPDATE / REFINE THIS CODE CLEANLY FOR THE USER'S FOLLOW-UP:")
                appendLine(existingArtifact.sourceCode.take(5000))
            }
            if (historyContext.isNotBlank()) {
                appendLine("\nRECENT CONVERSATION CONTEXT:")
                appendLine(historyContext.take(1500))
            }
            appendLine("\nReturn ONLY valid JSON (no markdown wrapping) with this exact schema:")
            appendLine("""
            {
              "title": "Concise App or Component Title",
              "subtitle": "1-line description of what this UI builds",
              "stackLabel": "React + TypeScript + Tailwind",
              "briefReply": "✓ Built [component/app]\n✓ Configured interactive state & Tailwind layout\n\nConcise 1-2 sentence explanation plus a clean ```tsx code block snippet of the core component if helpful.",
              "tsxCode": "import React, { useState } from 'react';\n\nexport default function App() {\n  // Complete clean React + TypeScript + Tailwind component\n  return (<div className=\"min-h-screen bg-slate-950 text-white p-6\">...</div>);\n}",
              "previewHtml": "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"><title>App</title><script src=\"https://cdn.tailwindcss.com\"></script></head><body class=\"bg-slate-950 text-slate-100 min-h-screen\">...Complete interactive HTML+CSS+Vanilla JS or React UI that renders immediately without build tools...</body></html>",
              "linkedItems": [
                {
                  "title": "Add Dark/Light Theme Switch",
                  "subtitle": "Toggle palette & persistent contrast",
                  "statusBadge": "Refine",
                  "actionPrompt": "Add a working Dark/Light theme switcher to the MakeCode app."
                },
                {
                  "title": "Polish Mobile Layout & Interactions",
                  "subtitle": "Enhance spacing, states & transitions",
                  "statusBadge": "Refine",
                  "actionPrompt": "Enhance mobile responsive layout and add interactive sample state controls."
                }
              ]
            }
            """.trimIndent())
            appendLine("\nRULES:")
            appendLine("1. `tsxCode` MUST be complete, well-typed, production-grade React + TypeScript + Tailwind CSS code tailored to the user's request with zero TODO stubs.")
            appendLine("2. `previewHtml` MUST be a complete, self-contained HTML5 document (`<!DOCTYPE html>...</html>`) with Tailwind Play CDN (`https://cdn.tailwindcss.com`) and clean vanilla JavaScript DOM interactivity so it renders instantly inside Android WebView even without a bundler. Never leave `previewHtml` blank or placeholder, and verify responsive layout, accessibility attributes, and empty/error states.")
            appendLine("3. Never output fake backend logs, fake API secrets, or fabricated metrics. Use clean realistic UI controls and local interactive state.")
            appendLine("\nUSER PROMPT:")
            appendLine(userPrompt.take(3500))
        }

        // Route across Gemini -> OpenRouter -> Groq -> OpenAI and active chat providers
        val preferredOrder = listOf(
            AiProvider.GEMINI,
            AiProvider.OPENROUTER,
            AiProvider.GROQ,
            AiProvider.OPENAI,
            AiProvider.ANTHROPIC,
            AiProvider.DEEPSEEK
        )
        val firstCodingProvider = preferredOrder.firstOrNull {
            settings.isProviderEnabled(it) && (if (it == AiProvider.GEMINI) settings.allGeminiKeys() else settings.activeKeysFor(it)).isNotEmpty()
        } ?: settings.activeProvider
        val routedSettings = settings.copy(
            activeProvider = firstCodingProvider,
            chatTierMode = ChatTierMode.MAKE_CODE
        )

        val raw = completeCombinedPoolText(
            settings = routedSettings,
            prompt = makeCodePrompt,
            personalPreferences = "",
            chatTierMode = ChatTierMode.MAKE_CODE
        )

        val cleaned = extractJsonObjectText(raw)
        val parsed = cleaned?.let { runCatching { JSONObject(it) }.getOrNull() }
        val artifactId = existingArtifact?.id ?: "mc_${UUID.randomUUID().toString().take(8)}"

        if (parsed != null) {
            val title = parsed.optString("title").trim().ifBlank { existingArtifact?.title ?: "MakeCode App" }
            val subtitle = parsed.optString("subtitle").trim().ifBlank { "React + TypeScript + Tailwind UI" }
            val stackLabel = parsed.optString("stackLabel").trim().ifBlank { "React + TypeScript + Tailwind" }
            val tsxCode = parsed.optString("tsxCode").trim()
                .ifBlank { extractCodeBlockText(raw) }
                .ifBlank { "// ${title}\n// Generated by MakeCode Builder" }
            val rawPreview = parsed.optString("previewHtml").trim()
            val previewHtml = ensureSelfContainedMakeCodeHtml(rawPreview, title, tsxCode)

            val linkedArr = parsed.optJSONArray("linkedItems") ?: JSONArray()
            val linkedItems = buildList {
                for (i in 0 until linkedArr.length()) {
                    val o = linkedArr.optJSONObject(i) ?: continue
                    val t = o.optString("title").trim()
                    if (t.isBlank()) continue
                    add(
                        LinkedReferenceItem(
                            id = "mc_lnk_${i + 1}",
                            title = t,
                            subtitle = o.optString("subtitle").trim(),
                            statusBadge = o.optString("statusBadge").ifBlank { "Refine" },
                            actionPrompt = o.optString("actionPrompt").ifBlank { t }
                        )
                    )
                }
            }

            val briefReply = parsed.optString("briefReply").trim().ifBlank {
                buildString {
                    appendLine("✓ Built **$title** ($stackLabel)")
                    if (scrapedContext != null) {
                        appendLine("✓ Grounded layout with Firecrawl scrape of `${scrapedContext.url}`")
                    } else if (!scrapeNote.isNullOrBlank()) {
                        appendLine("ℹ $scrapeNote")
                    }
                    appendLine("✓ Ready in **Live Workspace** (`Preview` & `Code` tabs) — reply to refine any section.")
                    appendLine()
                    appendLine("```tsx")
                    appendLine(tsxCode.take(2600))
                    appendLine("```")
                }
            }

            val payload = InteractiveArtifactPayload(
                id = artifactId,
                title = title,
                subtitle = subtitle,
                kind = InteractiveArtifactKind.CODE_APP,
                aiActionLabel = "AI Review & Refine Code",
                aiActionPrompt = "Review this MakeCode UI/code and suggest 3 concise improvements for UX, responsiveness, and accessibility.",
                lastAiOutput = existingArtifact?.lastAiOutput.orEmpty(),
                previewHtml = previewHtml,
                sourceCode = tsxCode,
                stackLabel = stackLabel,
                scrapeSourceUrl = scrapedContext?.url.orEmpty()
            )
            return@withContext Triple(payload, linkedItems, briefReply)
        }

        // If the AI responded with fenced code/HTML instead of pure JSON, parse real output cleanly without faking
        val extractedCode = extractCodeBlockText(raw).ifBlank { raw.trim() }
        if (extractedCode.isBlank()) {
            throw IllegalStateException("MakeCode generation returned an empty response. Tap Retry to try again.")
        }
        val title = existingArtifact?.title ?: userPrompt.trim().take(46).ifBlank { "MakeCode Build" }
        val isHtmlRaw = "<html" in extractedCode.lowercase() || "<!doctype html" in extractedCode.lowercase()
        val previewHtml = if (isHtmlRaw) {
            extractedCode
        } else {
            ensureSelfContainedMakeCodeHtml("", title, extractedCode)
        }
        val payload = InteractiveArtifactPayload(
            id = artifactId,
            title = title,
            subtitle = "React + TypeScript + Tailwind UI",
            kind = InteractiveArtifactKind.CODE_APP,
            aiActionLabel = "AI Review & Refine Code",
            aiActionPrompt = "Review this MakeCode UI/code and suggest concise improvements.",
            previewHtml = previewHtml,
            sourceCode = extractedCode,
            stackLabel = "React + TypeScript + Tailwind",
            scrapeSourceUrl = scrapedContext?.url.orEmpty()
        )
        val summary = buildString {
            appendLine("✓ Generated **$title** in Live Workspace (`Preview` & `Code` tabs)")
            if (!scrapeNote.isNullOrBlank()) appendLine("ℹ $scrapeNote")
            appendLine()
            appendLine("```tsx")
            appendLine(extractedCode.take(2600))
            appendLine("```")
        }
        Triple(payload, emptyList(), summary)
    }

    private fun extractCodeBlockText(raw: String): String {
        val match = Regex("```(?:tsx|typescript|jsx|html|javascript|js)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
            .find(raw)
        return match?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun ensureSelfContainedMakeCodeHtml(
        rawHtml: String,
        title: String,
        tsxCode: String
    ): String {
        val trimmed = rawHtml.trim()
        if (trimmed.contains("<html", ignoreCase = true) || trimmed.contains("<!doctype", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("<") && trimmed.contains(">")) {
            return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>${title.replace("<", "&lt;")}</title>
                  <script src="https://cdn.tailwindcss.com"></script>
                </head>
                <body class="bg-slate-950 text-slate-100 min-h-screen antialiased">
                $trimmed
                </body>
                </html>
            """.trimIndent()
        }
        val strippedTs = tsxCode
            .replace(Regex("""^\s*import\s+.*?;?\s*$""", RegexOption.MULTILINE), "")
            .replace(Regex("""export\s+default\s+function\s+"""), "function ")
            .replace(Regex("""export\s+default\s+"""), "const App = ")
            .replace(Regex(""":\s*(React\.FC<[^>]*>|JSX\.Element|string|number|boolean|void|any|unknown)(\[\])?"""), "")
            .trim()
        val safeTitle = title.replace("<", "&lt;").replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$safeTitle</title>
              <script src="https://cdn.tailwindcss.com"></script>
              <script crossorigin src="https://unpkg.com/react@18/umd/react.production.min.js"></script>
              <script crossorigin src="https://unpkg.com/react-dom@18/umd/react-dom.production.min.js"></script>
              <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
            </head>
            <body class="bg-slate-950 text-slate-100 min-h-screen antialiased">
              <div id="root"></div>
              <script type="text/babel" data-presets="react,typescript">
                const { useState, useEffect, useMemo, useRef, useCallback } = React;
                $strippedTs
                const target = document.getElementById('root');
                const RootComp = typeof App !== 'undefined' ? App : () => <div className="p-6 text-slate-200">Component loaded — view Source in Code tab.</div>;
                ReactDOM.createRoot(target).render(<RootComp />);
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun hasMeaningfulAlphaTransparency(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return false
        var transparentCount = 0
        val sampleCoords = listOf(
            0 to 0, (w - 1) to 0, 0 to (h - 1), (w - 1) to (h - 1),
            (w / 2) to 4.coerceAtMost(h - 1), 4.coerceAtMost(w - 1) to (h / 2)
        )
        for ((x, y) in sampleCoords) {
            val a = (bmp.getPixel(x, y) ushr 24) and 0xFF
            if (a < 235) transparentCount++
        }
        return transparentCount >= 2
    }

    private fun countOpaqueForegroundRatio(bmp: Bitmap): Float {
        val step = (maxOf(bmp.width, bmp.height) / 64).coerceAtLeast(1)
        var total = 0
        var opaque = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                total++
                val a = (bmp.getPixel(x, y) ushr 24) and 0xFF
                if (a > 24) opaque++
                x += step
            }
            y += step
        }
        return if (total == 0) 0f else opaque.toFloat() / total.toFloat()
    }

    private fun normalizeFallbackTransparencyIfOpaque(bmp: Bitmap): Bitmap {
        if (hasMeaningfulAlphaTransparency(bmp)) return bmp
        val w = bmp.width
        val h = bmp.height
        if (w < 8 || h < 8) return bmp

        val corners = listOf(
            bmp.getPixel(0, 0),
            bmp.getPixel(w - 1, 0),
            bmp.getPixel(0, h - 1),
            bmp.getPixel(w - 1, h - 1)
        )
        val baseColor = corners[0]
        val br = (baseColor ushr 16) and 0xFF
        val bg = (baseColor ushr 8) and 0xFF
        val bb = baseColor and 0xFF
        val uniformCornerBg = corners.all { c ->
            val dr = kotlin.math.abs(((c ushr 16) and 0xFF) - br)
            val dg = kotlin.math.abs(((c ushr 8) and 0xFF) - bg)
            val db = kotlin.math.abs((c and 0xFF) - bb)
            dr + dg + db < 42
        }
        if (!uniformCornerBg) return bmp

        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun tryEnqueue(idx: Int) {
            if (visited[idx]) return
            val c = pixels[idx]
            val dr = kotlin.math.abs(((c ushr 16) and 0xFF) - br)
            val dg = kotlin.math.abs(((c ushr 8) and 0xFF) - bg)
            val db = kotlin.math.abs((c and 0xFF) - bb)
            if (dr + dg + db <= 54) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            tryEnqueue(x)
            tryEnqueue((h - 1) * w + x)
        }
        for (y in 0 until h) {
            tryEnqueue(y * w)
            tryEnqueue(y * w + (w - 1))
        }
        while (head < tail) {
            val cur = queue[head++]
            pixels[cur] = 0x00000000
            val cx = cur % w
            val cy = cur / w
            if (cx > 0) tryEnqueue(cur - 1)
            if (cx + 1 < w) tryEnqueue(cur + 1)
            if (cy > 0) tryEnqueue(cur - w)
            if (cy + 1 < h) tryEnqueue(cur + w)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun resolveNearestAspectRatio(width: Int, height: Int): AspectRatioOption {
        if (width <= 0 || height <= 0) return AspectRatioOption.PORTRAIT_9_16
        val r = width.toFloat() / height.toFloat()
        return AspectRatioOption.entries.minByOrNull { opt ->
            val parts = opt.label.split(":")
            val ow = parts.getOrNull(0)?.toFloatOrNull() ?: 1f
            val oh = parts.getOrNull(1)?.toFloatOrNull() ?: 1f
            kotlin.math.abs((ow / oh) - r)
        } ?: AspectRatioOption.SQUARE_1_1
    }

    suspend fun planAcetateLayerSubjects(
        settings: ByokSettings,
        sourceBitmap: Bitmap,
        userHint: String
    ): Pair<String, List<Pair<String, String>>> {
        val planPrompt = """
            Inspect this image and identify 2 to 4 distinct foreground subjects/layers that can be cleanly cut out onto separate transparent PNG layers stacked over an inpainted background (e.g., ["Primary Person / Hero Subject", "Foreground Props / Object", "Midground Detail / Apparel"]).
            User request context: ${userHint.ifBlank { "Decompose image into RGBA acetate layers" }}
            Respond ONLY with valid JSON (no markdown fences):
            {
              "backgroundRemovalPrompt": "short description of the clean background scene once all foreground subjects are removed",
              "layers": [
                {"label": "2-3 word layer title", "segmentPrompt": "exact visual description of ONLY this subject to isolate"}
              ]
            }
        """.trimIndent()
        val raw = runCatching {
            completeCombinedPoolText(
                settings = settings,
                prompt = planPrompt,
                attachedImages = listOf(sourceBitmap),
                chatTierMode = ChatTierMode.LOW_CHAT
            )
        }.getOrDefault("")
        val cleanJson = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = runCatching { JSONObject(cleanJson) }.getOrNull()
        val bgDesc = parsed?.optString("backgroundRemovalPrompt").orEmpty().trim()
            .ifBlank { "clean natural scene background preserving exact camera angle, lighting, shadows, and surface continuity" }
        val layersArr = parsed?.optJSONArray("layers")
        val extracted = mutableListOf<Pair<String, String>>()
        if (layersArr != null) {
            for (i in 0 until layersArr.length().coerceAtMost(4)) {
                val obj = layersArr.optJSONObject(i) ?: continue
                val lbl = obj.optString("label").trim().take(28)
                val seg = obj.optString("segmentPrompt").trim()
                if (lbl.isNotBlank() && seg.isNotBlank()) {
                    extracted.add(lbl to seg)
                }
            }
        }
        val finalLayers = if (extracted.size >= 2) extracted else listOf(
            "Primary Subject" to "Isolate the single main hero subject/person cleanly from this photo in exact original position and scale",
            "Foreground Elements" to "Isolate distinct secondary props, gear, signage, or foreground elements separate from the main background"
        )
        return bgDesc to finalLayers
    }

    private fun prepareOptimalAcetateBitmap(source: Bitmap, maxDim: Int = 1024): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    suspend fun decomposeImageIntoAcetatePayload(
        context: Context,
        settings: ByokSettings,
        sourceBitmap: Bitmap,
        userHint: String = "",
        resolution: String = "1K",
        onProgress: suspend (String) -> Unit = {}
    ): AcetateLightTablePayload = withContext(Dispatchers.IO) {
        val sessionId = "ac_${System.currentTimeMillis()}"
        val outDir = File(context.filesDir, "acetate_layers/$sessionId").apply { mkdirs() }
        val origFile = File(outDir, "original.png")
        FileOutputStream(origFile).use { sourceBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        onProgress("Preparing optimal image payload for Nano Banana 3...")
        val workingBitmap = prepareOptimalAcetateBitmap(sourceBitmap, maxDim = 1024)
        val targetAspect = resolveNearestAspectRatio(workingBitmap.width, workingBitmap.height)
        val nanoSettings = settings.copy(
            providerSelectedModels = settings.providerSelectedModels + (
                AiProvider.GEMINI_NANO_BANANA to (
                    settings.activeModelFor(AiProvider.GEMINI_NANO_BANANA)
                        .takeIf { it.contains("nano-banana", ignoreCase = true) }
                        ?: "gemini-nano-banana-3"
                    )
                )
        )
        val allImgKeys = (settings.allGeminiImageKeys() + settings.activeKeysFor(AiProvider.GEMINI_NANO_BANANA)).distinct()

        onProgress("Inspecting scene geometry for layer split...")
        val (bgDesc, plannedLayers) = planAcetateLayerSubjects(settings, workingBitmap, userHint)

        val generatedLayers = mutableListOf<AcetateLayerItem>()
        var activeModelUsed = "gemini-nano-banana-3"

        onProgress("Decomposing Z0 clean base via Nano Banana 3 ($resolution)...")
        val bgPrompt = "Remove all foreground subjects, people, and focal objects from Photo 1 and cleanly inpaint the empty space. " +
            "Reconstruct: $bgDesc. Keep the exact framing, perspective, atmosphere, and $resolution resolution detail."
        val bgOutcome = generateOrEditImagesDetailed(
            apiKeys = allImgKeys,
            prompt = bgPrompt,
            sourceImages = listOf(workingBitmap),
            aspectRatio = targetAspect,
            isDesignAsset = false,
            transparentBackground = false,
            requestTimeoutSec = 120L,
            fallbackSettings = nanoSettings,
            onProgressStatus = onProgress
        )
        activeModelUsed = bgOutcome.modelUsed
        val z0File = File(outDir, "layer_z0_base.png")
        FileOutputStream(z0File).use { bgOutcome.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        generatedLayers.add(
            AcetateLayerItem(
                id = "z0_${UUID.randomUUID().toString().take(6)}",
                zLabel = "Z0",
                label = "Z0 Base",
                filePath = z0File.absolutePath,
                isBaseLayer = true,
                visible = true,
                widthPx = bgOutcome.bitmap.width,
                heightPx = bgOutcome.bitmap.height
            )
        )

        var lastSegError: Throwable? = null
        plannedLayers.forEachIndexed { idx, (label, segDesc) ->
            val zTag = "Z${idx + 1}"
            onProgress("Building RGBA layer $zTag · $label via Nano Banana 3...")
            val segPrompt = "NANO BANANA OBJECT SEGMENTATION: Extract ONLY [$label: $segDesc] from Photo 1 onto a 100% transparent alpha background (RGBA PNG). " +
                "Do NOT draw any backdrop, studio color, checkerboard, or unrelated objects. Preserve exact original camera position, scale, lighting, and crisp silhouette edges. $resolution resolution."
            val segResult = runCatching {
                generateOrEditImagesDetailed(
                    apiKeys = allImgKeys,
                    prompt = segPrompt,
                    sourceImages = listOf(workingBitmap),
                    aspectRatio = targetAspect,
                    isDesignAsset = false,
                    transparentBackground = true,
                    requestTimeoutSec = 120L,
                    fallbackSettings = nanoSettings,
                    onProgressStatus = onProgress
                )
            }
            segResult.onFailure { err ->
                if (err is CancellationException) throw err
                lastSegError = err
            }
            segResult.onSuccess { out ->
                val cleanBmp = normalizeFallbackTransparencyIfOpaque(out.bitmap)
                val opaqueRatio = countOpaqueForegroundRatio(cleanBmp)
                if (opaqueRatio >= 0.004f) {
                    val file = File(outDir, "layer_${zTag.lowercase()}_${idx}.png")
                    FileOutputStream(file).use { cleanBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    activeModelUsed = out.modelUsed
                    generatedLayers.add(
                        AcetateLayerItem(
                            id = "${zTag.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                            zLabel = zTag,
                            label = label,
                            filePath = file.absolutePath,
                            isBaseLayer = false,
                            visible = true,
                            widthPx = cleanBmp.width,
                            heightPx = cleanBmp.height
                        )
                    )
                }
                if (cleanBmp !== out.bitmap) cleanBmp.recycle()
            }
        }
        if (workingBitmap !== sourceBitmap) workingBitmap.recycle()

        if (generatedLayers.count { !it.isBaseLayer } == 0) {
            val failureDetail = lastSegError?.let { err ->
                if (isTimeoutOrNetworkError(err)) "Request timed out while building RGBA layers — tap Retry below to try again."
                else SecretRedactor.sanitize(err.message ?: "")
            }.orEmpty()
            throw IllegalStateException(
                failureDetail.ifBlank {
                    "Nano Banana 3 did not return isolated foreground RGBA layers for this image. Please try another photo or check image keys."
                }
            )
        }

        AcetateLightTablePayload(
            id = sessionId,
            title = "Acetate Light Table",
            originalImagePath = origFile.absolutePath,
            widthPx = sourceBitmap.width,
            heightPx = sourceBitmap.height,
            layers = generatedLayers,
            originalLayers = generatedLayers,
            activeModelUsed = activeModelUsed,
            selectedResolution = resolution,
            lastBackgroundPrompt = userHint
        )
    }

    suspend fun generateAcetateBackgroundLayer(
        context: Context,
        settings: ByokSettings,
        sourceBitmap: Bitmap,
        backgroundPrompt: String,
        isRelight: Boolean,
        resolution: String,
        onProgress: suspend (String) -> Unit = {}
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        val workingBitmap = prepareOptimalAcetateBitmap(sourceBitmap, maxDim = 1024)
        val targetAspect = resolveNearestAspectRatio(workingBitmap.width, workingBitmap.height)
        val nanoSettings = settings.copy(
            providerSelectedModels = settings.providerSelectedModels + (
                AiProvider.GEMINI_NANO_BANANA to (
                    settings.activeModelFor(AiProvider.GEMINI_NANO_BANANA)
                        .takeIf { it.contains("nano-banana", ignoreCase = true) }
                        ?: "gemini-nano-banana-3"
                    )
                )
        )
        val allImgKeys = (settings.allGeminiImageKeys() + settings.activeKeysFor(AiProvider.GEMINI_NANO_BANANA)).distinct()
        val prompt = if (isRelight) {
            "RELIGHT ENVIRONMENT PLATE: Keep the exact scene architecture and horizon perspective of Photo 1, but transform the environment atmosphere, color grading, and dramatic lighting to match: \"$backgroundPrompt\". Remove any central foreground subject overlap cleanly so foreground RGBA cutouts composite naturally. $resolution resolution."
        } else {
            "REPLACE SCENE BACKGROUND: Generate a clean cohesive background scene matching: \"$backgroundPrompt\", scaled to the perspective, horizon line, and depth of Photo 1 without foreground characters so transparent foreground layers composite cleanly on top. $resolution resolution."
        }
        val outcome = generateOrEditImagesDetailed(
            apiKeys = allImgKeys,
            prompt = prompt,
            sourceImages = listOf(workingBitmap),
            aspectRatio = targetAspect,
            isDesignAsset = false,
            transparentBackground = false,
            requestTimeoutSec = 120L,
            fallbackSettings = nanoSettings,
            onProgressStatus = onProgress
        )
        if (workingBitmap !== sourceBitmap) workingBitmap.recycle()
        val outDir = File(context.filesDir, "acetate_layers/bg_updates").apply { mkdirs() }
        val file = File(outDir, "z0_bg_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { outcome.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file to outcome.modelUsed
    }

    suspend fun generateSingleStickerAsset(
        context: Context,
        settings: ByokSettings,
        sourceBitmap: Bitmap,
        stickerPrompt: String,
        label: String,
        indexHint: Int,
        onProgress: suspend (String) -> Unit = {}
    ): Pair<StickerItem, String> = withContext(Dispatchers.IO) {
        val nanoSettings = settings.copy(
            providerSelectedModels = settings.providerSelectedModels + (
                AiProvider.GEMINI_NANO_BANANA to (
                    settings.activeModelFor(AiProvider.GEMINI_NANO_BANANA)
                        .takeIf { it.contains("nano-banana", ignoreCase = true) }
                        ?: "gemini-nano-banana-3"
                    )
                )
        )
        val allImgKeys = (settings.allGeminiImageKeys() + settings.activeKeysFor(AiProvider.GEMINI_NANO_BANANA)).distinct()
        onProgress("Designing vinyl die-cut sticker #$indexHint ($label)...")
        val fullPrompt = "DIE-CUT VINYL STICKER DESIGN: Using Photo 1 strictly preserving the subject's likeness and style, create a clean stylized die-cut sticker ($label): $stickerPrompt. " +
            "Render the single sticker centered with crisp vector-like edges, vibrant cel/vinyl illustration finish, and 100% transparent background (RGBA PNG, no checkerboard or backdrop clutter)."
        val outcome = generateOrEditImagesDetailed(
            apiKeys = allImgKeys,
            prompt = fullPrompt,
            sourceImages = listOf(sourceBitmap),
            aspectRatio = AspectRatioOption.SQUARE_1_1,
            isDesignAsset = true,
            transparentBackground = true,
            fallbackSettings = nanoSettings,
            onProgressStatus = onProgress
        )
        val cleanBmp = normalizeFallbackTransparencyIfOpaque(outcome.bitmap)
        val stickerId = "${System.currentTimeMillis()}_$indexHint"
        val outDir = File(context.filesDir, "sticker_press").apply { mkdirs() }
        val rawFile = File(outDir, "sticker_${stickerId}_raw.png")
        FileOutputStream(rawFile).use { cleanBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (cleanBmp !== outcome.bitmap) cleanBmp.recycle()

        val (borderedFile, dims) = StickerSheetAndZipHelper.renderDieCutStickerFiles(
            context = context,
            rawPngFile = rawFile,
            stickerId = stickerId
        )
        StickerItem(
            id = stickerId,
            label = label,
            rawPngPath = rawFile.absolutePath,
            borderedPngPath = borderedFile.absolutePath,
            widthPx = dims.first,
            heightPx = dims.second
        ) to outcome.modelUsed
    }

    suspend fun generateStickerPressPayload(
        context: Context,
        settings: ByokSettings,
        sourceBitmap: Bitmap,
        userPrompt: String,
        stickerCount: Int = 3,
        onProgress: suspend (String) -> Unit = {}
    ): StickerPressPayload = withContext(Dispatchers.IO) {
        val packId = "sp_${System.currentTimeMillis()}"
        val outDir = File(context.filesDir, "sticker_press/$packId").apply { mkdirs() }
        val sourceFile = File(outDir, "source.png")
        FileOutputStream(sourceFile).use { sourceBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val count = stickerCount.coerceIn(2, 4)
        val specsPrompt = """
            Given the attached image and user prompt ("$userPrompt"), design $count distinct die-cut vinyl sticker ideas featuring the main subject.
            Respond ONLY with valid JSON (no markdown):
            {"stickers": [{"label": "Short 2-word title", "prompt": "Pose, expression, and graphic sticker styling details"}]}
        """.trimIndent()
        val parsedSpecs = runCatching {
            val txt = completeCombinedPoolText(
                settings = settings,
                prompt = specsPrompt,
                attachedImages = listOf(sourceBitmap),
                chatTierMode = ChatTierMode.LOW_CHAT
            ).trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val arr = JSONObject(txt).optJSONArray("stickers") ?: JSONArray()
            (0 until arr.length().coerceAtMost(count)).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val lbl = obj.optString("label").trim()
                val p = obj.optString("prompt").trim()
                if (lbl.isNotBlank() && p.isNotBlank()) lbl to p else null
            }
        }.getOrDefault(emptyList())

        val fallbackSpecs = listOf(
            "Hero Pose" to "Clean expressive waist-up pose preserving exact face and outfit styling with crisp bold vinyl outline feel",
            "Happy Wave" to "Cheerful waving pose with subtle sparkle star accent around subject, stylized die-cut sticker",
            "Chill Emblem" to "Dynamic badge-framed portrait with energetic playful expression, clean die-cut sticker art",
            "Action Jump" to "Lively dynamic full-body action pose with crisp clean contours"
        )
        val finalSpecs = if (parsedSpecs.size >= 2) parsedSpecs else fallbackSpecs.take(count)

        val stickers = mutableListOf<StickerItem>()
        var modelUsed = "gemini-nano-banana-3"
        finalSpecs.forEachIndexed { idx, (label, specPrompt) ->
            val combinedPrompt = if (userPrompt.isNotBlank()) "$specPrompt. User direction: $userPrompt" else specPrompt
            val res = runCatching {
                generateSingleStickerAsset(
                    context = context,
                    settings = settings,
                    sourceBitmap = sourceBitmap,
                    stickerPrompt = combinedPrompt,
                    label = label,
                    indexHint = idx + 1,
                    onProgress = onProgress
                )
            }
            res.onSuccess { (item, m) ->
                stickers.add(item)
                modelUsed = m
            }
        }
        if (stickers.isEmpty()) {
            throw IllegalStateException("Sticker Press could not generate transparent die-cut PNGs from your active image provider.")
        }

        onProgress("Composing 300 DPI printable sticker sheet (2480 × 3508)...")
        val (cleanSheet, guidesSheet) = StickerSheetAndZipHelper.composePrintable300DpiSheets(
            context = context,
            stickerPngFiles = stickers.map { File(it.borderedPngPath.ifBlank { it.rawPngPath }) },
            sheetId = packId
        )

        StickerPressPayload(
            id = packId,
            title = "Sticker Press Studio",
            sourceImagePath = sourceFile.absolutePath,
            stickers = stickers,
            sheetCleanPath = cleanSheet.absolutePath,
            sheetGuidesPath = guidesSheet.absolutePath,
            activeModelUsed = modelUsed
        )
    }

    companion object {
        const val TAG = "GeminiStudioRepo"
        const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta"
        const val SAFE_DEFAULT_MAX_TOKENS = 4096
        const val MAX_INLINE_MEDIA_BYTES = 14 * 1024 * 1024
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val BURMESE_DIGITS = charArrayOf('၀', '၁', '၂', '၃', '၄', '၅', '၆', '၇', '၈', '၉')

        fun toBurmeseDigits(value: Long): String =
            value.toString().map { ch ->
                if (ch in '0'..'9') BURMESE_DIGITS[ch - '0'] else ch
            }.joinToString("")

        fun formatDurationClock(ms: Long): String {
            val totalSec = (ms.coerceAtLeast(0L) + 500L) / 1000L
            val hrs = totalSec / 3600L
            val mins = (totalSec % 3600L) / 60L
            val secs = totalSec % 60L
            return if (hrs > 0L) {
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

        fun formatDurationMinutesSeconds(ms: Long): String {
            val totalSec = (ms.coerceAtLeast(0L) + 500L) / 1000L
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return "${formatDurationClock(ms)} (${mins}m ${secs}s · ${toBurmeseDigits(mins)} မိနစ် ${toBurmeseDigits(secs)} စက္ကန့်)"
        }
    }
}
