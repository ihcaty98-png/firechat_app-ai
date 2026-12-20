package com.example

import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.AspectRatioOption
import com.example.data.model.ByokSettings
import com.example.data.model.McpAuthType
import com.example.data.model.McpServerConfig
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.MessageArtifactType
import com.example.data.model.SharedAdminConfig
import com.example.media.CodeInterpreterEngine
import com.example.media.McpConnectorEngine
import com.example.ui.components.ArtifactMimeType
import com.example.ui.components.buildArtifactPreviewHtml
import com.example.ui.components.classifyArtifactMimeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioCoreEnhancementsTest {

    @Test
    fun `aspect ratio 4_3 maps accurately`() {
        assertEquals(AspectRatioOption.LANDSCAPE_4_3, AspectRatioOption.fromLabel("4:3"))
        assertEquals("4:3", AspectRatioOption.LANDSCAPE_4_3.label)
    }

    @Test
    fun `prioritizedImageKeysFor puts preferred image key first without dropping failover pool`() {
        val k1 = ApiKeyEntry(id = "k1", label = "Key 1", apiKey = "key-one", enabled = true)
        val k2 = ApiKeyEntry(id = "k2", label = "Key 2", apiKey = "key-two", enabled = true)
        val k3 = ApiKeyEntry(id = "k3", label = "Key 3", apiKey = "key-disabled", enabled = false)
        val settings = ByokSettings(
            sharedAdminConfig = SharedAdminConfig(
                sharedKeyPools = mapOf(AiProvider.KIE_AI.name to listOf(k1, k2, k3)),
                preferredImageProvider = AiProvider.KIE_AI.name,
                preferredImageKeyId = "k2",
                preferredImageModel = "kling-4-0/image"
            )
        )
        val ordered = settings.prioritizedImageKeysFor(AiProvider.KIE_AI)
        assertEquals(listOf("key-two", "key-one"), ordered)
    }

    @Test
    fun `effectiveMcpServers merges shared admin servers and local mcp servers cleanly`() {
        val adminSrv = McpServerConfig(
            id = "mcp_higgs",
            name = "Higgsfield",
            url = "https://mcp.higgsfield.ai/mcp",
            enabled = true,
            authType = McpAuthType.BEARER,
            token = "tok_admin"
        )
        val localDuplicateUrl = McpServerConfig(
            id = "mcp_local_1",
            name = "Higgsfield Duplicate",
            url = "https://mcp.higgsfield.ai/mcp",
            enabled = true
        )
        val localExtra = McpServerConfig(
            id = "mcp_local_2",
            name = "CustomDocs",
            url = "https://docs.example.com/mcp",
            enabled = true
        )
        val settings = ByokSettings(
            sharedAdminConfig = SharedAdminConfig(
                sharedRuncrateEnabled = false,
                sharedMcpServers = listOf(adminSrv)
            ),
            mcpServers = listOf(localDuplicateUrl, localExtra)
        )
        val merged = settings.effectiveMcpServers()
        assertEquals(2, merged.size)
        assertEquals("Higgsfield", merged[0].name)
        assertEquals("CustomDocs", merged[1].name)
    }

    @Test
    fun `McpConnectorEngine buildAuthHeaders formats all auth modes accurately`() {
        val apiKeySrv = McpServerConfig(
            id = "s1",
            name = "S1",
            url = "https://mcp.example.com",
            authType = McpAuthType.API_KEY,
            authHeader = "X-Custom-Key",
            token = "abc123"
        )
        assertEquals(mapOf("X-Custom-Key" to "abc123"), McpConnectorEngine.buildAuthHeaders(apiKeySrv))

        val bearerSrv = apiKeySrv.copy(authType = McpAuthType.BEARER, authHeader = "Authorization", token = "secret")
        assertEquals(mapOf("Authorization" to "Bearer secret"), McpConnectorEngine.buildAuthHeaders(bearerSrv))

        val noneSrv = apiKeySrv.copy(authType = McpAuthType.NONE)
        assertTrue(McpConnectorEngine.buildAuthHeaders(noneSrv).isEmpty())
    }

    @Test
    fun `McpConnectorEngine parseJsonRpcOrSsePayload parses both JSON and SSE streams`() {
        val direct = McpConnectorEngine.parseJsonRpcOrSsePayload("""{"jsonrpc":"2.0","id":42,"result":{"tools":[]}}""", 42)
        assertEquals(42, direct.optInt("id"))
        assertNotNull(direct.optJSONObject("result"))

        val sse = """
            event: message
            data: {"jsonrpc":"2.0","id":11,"result":{"protocolVersion":"2024-11-05"}}

            event: message
            data: {"jsonrpc":"2.0","id":42,"result":{"tools":[{"name":"generate_video"}]}}
        """.trimIndent()
        val parsedSse = McpConnectorEngine.parseJsonRpcOrSsePayload(sse, expectedId = 42)
        assertEquals(42, parsedSse.optInt("id"))
        assertEquals("generate_video", parsedSse.getJSONObject("result").getJSONArray("tools").getJSONObject(0).getString("name"))
    }

    @Test
    fun `classifyArtifactMimeType and buildArtifactPreviewHtml handle React Mermaid SVG HTML Markdown`() {
        assertEquals(ArtifactMimeType.MERMAID, classifyArtifactMimeType("mermaid", "graph TD; A-->B;"))
        assertEquals(ArtifactMimeType.SVG, classifyArtifactMimeType("svg", "<svg viewBox='0 0 10 10'></svg>"))
        assertEquals(
            ArtifactMimeType.REACT,
            classifyArtifactMimeType("tsx", "export default function App() { return <div>Hello</div>; }")
        )
        assertEquals(ArtifactMimeType.HTML, classifyArtifactMimeType("html", "<html><body>Hi</body></html>"))
        assertEquals(ArtifactMimeType.MARKDOWN, classifyArtifactMimeType("markdown", "# Title"))
        assertEquals(ArtifactMimeType.TEXT, classifyArtifactMimeType("python", "print(123)"))

        assertTrue(buildArtifactPreviewHtml(ArtifactMimeType.MERMAID, "graph TD; A-->B;")!!.contains("mermaid"))
        assertTrue(buildArtifactPreviewHtml(ArtifactMimeType.REACT, "export default function App() { return <div/>; }")!!.contains("ReactDOM"))
        assertNull(buildArtifactPreviewHtml(ArtifactMimeType.TEXT, "print(123)"))
    }

    @Test
    fun `CodeInterpreterEngine recognizes runnable languages and MessageArtifactInfo retains search metadata`() {
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("python"))
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("js"))
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("typescript"))
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("html"))
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("bash"))
        assertTrue(CodeInterpreterEngine.isRunnableLanguage("sql"))
        assertFalse(CodeInterpreterEngine.isRunnableLanguage("markdown"))

        val info = MessageArtifactInfo(
            type = MessageArtifactType.WEB_BUNDLE,
            title = "Search Sources",
            searchQueries = listOf("latest gemini pricing"),
            searchProvider = "Tavily"
        )
        assertEquals("Tavily", info.searchProvider)
        assertEquals(listOf("latest gemini pricing"), info.searchQueries)
    }

    @Test
    fun `OpenRouter image defaults enforce google gemini-nano-banana-3 and reject restricted defaults`() {
        assertTrue(AiProvider.OPENROUTER.presetModels.contains("google/gemini-nano-banana-3"))
        assertFalse(AiProvider.OPENROUTER.presetModels.any { ByokSettings.isRestrictedOpenRouterImageDefault(it) })
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-2.5-flash-image"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-3.1-flash-image-preview"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("black-forest-labs/flux.2-pro"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("black-forest-labs/flux.2-flex"))
        assertFalse(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-nano-banana-3"))
    }

    @Test
    fun `gpt-6_3-astra routing resolves Experiential Labs v1 endpoint cleanly`() {
        assertTrue(ByokSettings.isExperientialAstraModel("gpt-6.3-astra"))
        assertTrue(ByokSettings.isExperientialAstraModel("openai/gpt-6.3-astra"))
        assertEquals("https://api.experientiallabs.ai/v1", ByokSettings.EXPERIENTIAL_LABS_V1_BASE)

        val repo = com.example.data.repository.GeminiStudioRepository()
        val explabsKey = ByokSettings.builtinExplabsKeyOrNull()
        if (explabsKey != null) {
            val route = repo.resolveChatRouteConfig(
                provider = AiProvider.OPENAI,
                selectedModelId = "gpt-6.3-astra",
                customEndpoint = "",
                candidateKey = "sk-other"
            )
            assertEquals("https://api.experientiallabs.ai/v1", route.baseUrl)
            assertEquals("gpt-6.3-astra", route.modelId)
            assertEquals(explabsKey, route.bearerKey)
            assertTrue(route.isAstraRoute)
        } else {
            var threwMissingKey = false
            try {
                repo.resolveChatRouteConfig(
                    provider = AiProvider.OPENAI,
                    selectedModelId = "gpt-6.3-astra",
                    customEndpoint = "",
                    candidateKey = "sk-other"
                )
            } catch (e: com.example.data.repository.MissingOrInvalidApiKeyException) {
                threwMissingKey = e.message?.contains("EXPLABS_API_KEY") == true
            }
            assertTrue(threwMissingKey)
        }
    }

    @Test
    fun `Recap duration helpers format clock and minutes plus seconds in English and Burmese`() {
        assertEquals("00:45", com.example.data.repository.GeminiStudioRepository.formatDurationClock(45_000L))
        assertEquals("12:34", com.example.data.repository.GeminiStudioRepository.formatDurationClock(754_000L))
        assertEquals("01:02:05", com.example.data.repository.GeminiStudioRepository.formatDurationClock(3_725_000L))

        val formatted = com.example.data.repository.GeminiStudioRepository.formatDurationMinutesSeconds(754_000L)
        assertTrue(formatted.contains("12:34"))
        assertTrue(formatted.contains("12m 34s"))
        assertTrue(formatted.contains("၁၂ မိနစ် ၃၄ စက္ကန့်"))
    }
}
