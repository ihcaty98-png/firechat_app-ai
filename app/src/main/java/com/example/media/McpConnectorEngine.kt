package com.example.media

import android.content.Context
import android.util.Base64
import com.example.core.SecretRedactor
import com.example.data.model.McpAuthType
import com.example.data.model.McpConnectionStatus
import com.example.data.model.McpServerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class McpRemoteTool(
    val name: String,
    val description: String,
    val inputSchemaJson: String
)

data class McpTestOutcome(
    val status: McpConnectionStatus,
    val message: String,
    val tools: List<McpRemoteTool> = emptyList(),
    val sessionId: String? = null
)

data class McpExecutionResult(
    val serverName: String,
    val toolName: String,
    val textSummary: String,
    val downloadedImageFile: File? = null,
    val downloadedVideoFile: File? = null,
    val rawMediaUrls: List<String> = emptyList()
)

object McpConnectorEngine {

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val nextRpcId = AtomicInteger(10)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .build()

    fun isHiggsfieldOrMcpMentioned(prompt: String, servers: List<McpServerConfig>): Boolean {
        val l = prompt.lowercase()
        if ("@higgsfield" in l || "higgsfield" in l || "@mcp" in l) return true
        return servers.any {
            it.enabled && it.url.isNotBlank() && (
                "@${it.name.lowercase()}" in l ||
                    it.name.lowercase() in l
                )
        }
    }

    fun selectTargetMcpServer(prompt: String, servers: List<McpServerConfig>): McpServerConfig? {
        val enabled = servers.filter { it.enabled && it.url.isNotBlank() }
        if (enabled.isEmpty()) return null
        val l = prompt.lowercase()
        if ("higgsfield" in l) {
            enabled.firstOrNull { "higgsfield" in it.name.lowercase() || "higgsfield" in it.url.lowercase() }
                ?.let { return it }
        }
        return enabled.firstOrNull { "@${it.name.lowercase()}" in l }
            ?: enabled.firstOrNull { it.name.lowercase() in l }
            ?: enabled.firstOrNull()
    }

    fun buildAuthHeaders(server: McpServerConfig): Map<String, String> {
        val token = server.token.trim()
        if (token.isBlank() || server.authType == McpAuthType.NONE) return emptyMap()
        val headers = linkedMapOf<String, String>()
        when (server.authType) {
            McpAuthType.API_KEY -> {
                val hdr = server.authHeader.trim().ifBlank { "X-API-Key" }
                headers[hdr] = token
            }
            McpAuthType.BEARER,
            McpAuthType.OAUTH -> {
                val hdr = server.authHeader.trim().ifBlank { "Authorization" }
                val value = if (hdr.equals("Authorization", ignoreCase = true) &&
                    !token.startsWith("Bearer ", ignoreCase = true)
                ) {
                    "Bearer $token"
                } else token
                headers[hdr] = value
            }
            McpAuthType.BASIC -> {
                val encoded = if (token.startsWith("Basic ", ignoreCase = true)) {
                    token
                } else {
                    val b64 = runCatching {
                        Base64.encodeToString(token.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    }.getOrElse {
                        java.util.Base64.getEncoder().encodeToString(token.toByteArray(Charsets.UTF_8))
                    }
                    "Basic $b64"
                }
                headers["Authorization"] = encoded
            }
            McpAuthType.CUSTOM -> {
                val hdr = server.authHeader.trim().ifBlank { "Authorization" }
                headers[hdr] = token
            }
            McpAuthType.NONE -> Unit
        }
        return headers
    }

    suspend fun testAndDiscoverServer(server: McpServerConfig): McpTestOutcome = withContext(Dispatchers.IO) {
        val cleanUrl = server.url.trim()
        if (cleanUrl.isBlank()) {
            return@withContext McpTestOutcome(
                status = McpConnectionStatus.ERROR,
                message = "Enter a valid HTTPS MCP server URL first."
            )
        }
        try {
            val (sid, tools) = initializeAndListTools(server)
            val previewNames = tools.take(4).joinToString(", ") { it.name }
            val msg = if (tools.isNotEmpty()) {
                "Connected (${server.transport.lowercase()}) · ${tools.size} tool(s): $previewNames"
            } else {
                "Connected (${server.transport.lowercase()}) · Handshake succeeded (0 tools listed)"
            }
            McpTestOutcome(
                status = McpConnectionStatus.CONNECTED,
                message = msg,
                tools = tools,
                sessionId = sid
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: McpAuthRequiredException) {
            McpTestOutcome(
                status = McpConnectionStatus.NEEDS_AUTH,
                message = SecretRedactor.sanitize(e.localizedMessage ?: "Authentication required (${server.authType.label}).")
            )
        } catch (e: Exception) {
            McpTestOutcome(
                status = McpConnectionStatus.ERROR,
                message = SecretRedactor.sanitize(e.localizedMessage ?: "MCP connection failed.")
            )
        }
    }

    suspend fun initializeAndListTools(server: McpServerConfig): Pair<String?, List<McpRemoteTool>> =
        withContext(Dispatchers.IO) {
            val initId = nextRpcId.incrementAndGet()
            val initPayload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", initId)
                .put("method", "initialize")
                .put(
                    "params",
                    JSONObject()
                        .put("protocolVersion", "2024-11-05")
                        .put("capabilities", JSONObject())
                        .put("clientInfo", JSONObject().put("name", "Firechat ai").put("version", "1.0"))
                )
                .toString()

            var sessionId: String? = null
            var ssePostUrl: String? = null
            val isSse = server.transport.equals("SSE", ignoreCase = true)

            if (isSse) {
                val handshake = runSseHandshake(server, initPayload, initId)
                sessionId = handshake.first
                ssePostUrl = handshake.second
            } else {
                try {
                    val (sid, _) = executeStreamableHttpRpc(server, initPayload, null, expectedId = initId)
                    if (!sid.isNullOrBlank()) sessionId = sid
                } catch (authEx: McpAuthRequiredException) {
                    throw authEx
                } catch (_: Exception) {
                    // Some MCP endpoints skip initialize and accept tools/list directly.
                }
            }

            val listId = nextRpcId.incrementAndGet()
            val listPayload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", listId)
                .put("method", "tools/list")
                .put("params", JSONObject())
                .toString()

            val (listSid, listObj) = if (isSse && !ssePostUrl.isNullOrBlank()) {
                executeRpcOverSse(server, ssePostUrl, listPayload, sessionId, listId)
            } else {
                executeStreamableHttpRpc(server, listPayload, sessionId, expectedId = listId)
            }
            val effectiveSession = listSid ?: sessionId
            val errObj = listObj.optJSONObject("error")
            if (errObj != null) {
                throw IllegalStateException(
                    "${server.name} tools/list failed: ${errObj.optString("message").ifBlank { errObj.toString() }}"
                )
            }
            val arr = listObj.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
            val tools = mutableListOf<McpRemoteTool>()
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val name = t.optString("name").trim()
                if (name.isNotBlank()) {
                    tools.add(
                        McpRemoteTool(
                            name = name,
                            description = t.optString("description"),
                            inputSchemaJson = t.optJSONObject("inputSchema")?.toString() ?: "{}"
                        )
                    )
                }
            }
            effectiveSession to tools
        }

    suspend fun callTool(
        context: Context,
        server: McpServerConfig,
        sessionId: String?,
        toolName: String,
        argumentsJson: JSONObject
    ): McpExecutionResult = withContext(Dispatchers.IO) {
        val rpcId = nextRpcId.incrementAndGet()
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", rpcId)
            .put("method", "tools/call")
            .put(
                "params",
                JSONObject()
                    .put("name", toolName)
                    .put("arguments", argumentsJson)
            )
            .toString()

        val (_, respObj) = if (server.transport.equals("SSE", ignoreCase = true)) {
            val (_, ssePostUrl) = runSseHandshake(server, null, null)
            if (!ssePostUrl.isNullOrBlank()) {
                executeRpcOverSse(server, ssePostUrl, payload, sessionId, rpcId)
            } else {
                executeStreamableHttpRpc(server, payload, sessionId, expectedId = rpcId)
            }
        } else {
            executeStreamableHttpRpc(server, payload, sessionId, expectedId = rpcId)
        }

        val errObj = respObj.optJSONObject("error")
        if (errObj != null) {
            throw IllegalStateException(
                "MCP ${server.name} tool '$toolName' error: ${errObj.optString("message").ifBlank { errObj.toString() }}"
            )
        }

        val result = respObj.optJSONObject("result")
        val contentArr = result?.optJSONArray("content") ?: JSONArray()
        val textSb = StringBuilder()
        val urls = mutableListOf<String>()

        for (i in 0 until contentArr.length()) {
            val item = contentArr.optJSONObject(i) ?: continue
            val type = item.optString("type")
            val text = item.optString("text")
            if (text.isNotBlank()) {
                textSb.appendLine(text)
                Regex("""https?://[^\s"'<>)]+""").findAll(text).forEach { m ->
                    urls.add(m.value.trimEnd('.', ',', ';'))
                }
            }
            val directUrl = item.optString("url").ifBlank { item.optString("uri") }
            if (directUrl.startsWith("http")) urls.add(directUrl)
            if (type == "image" && item.optString("data").isNotBlank()) {
                runCatching {
                    val bytes = Base64.decode(item.optString("data"), Base64.DEFAULT)
                    val dir = File(context.filesDir, "studio_images").apply { mkdirs() }
                    val f = File(dir, "mcp_${System.currentTimeMillis()}.png")
                    f.writeBytes(bytes)
                    return@withContext McpExecutionResult(
                        serverName = server.name,
                        toolName = toolName,
                        textSummary = textSb.toString().ifBlank { "Completed via ${server.name} ($toolName)" },
                        downloadedImageFile = f,
                        rawMediaUrls = urls.distinct()
                    )
                }
            }
        }

        val distinctUrls = urls.distinct()
        var downloadedImg: File? = null
        var downloadedVid: File? = null
        for (mediaUrl in distinctUrls) {
            val l = mediaUrl.lowercase()
            if (downloadedVid == null && (".mp4" in l || ".webm" in l || ".mov" in l || "video" in l)) {
                downloadedVid = downloadRemoteMedia(context, mediaUrl, isVideo = true)
            } else if (downloadedImg == null && (".png" in l || ".jpg" in l || ".jpeg" in l || ".webp" in l || "image" in l)) {
                downloadedImg = downloadRemoteMedia(context, mediaUrl, isVideo = false)
            }
        }

        McpExecutionResult(
            serverName = server.name,
            toolName = toolName,
            textSummary = textSb.toString().trim().ifBlank {
                result?.toString()?.take(600) ?: "Executed $toolName via ${server.name}."
            },
            downloadedImageFile = downloadedImg,
            downloadedVideoFile = downloadedVid,
            rawMediaUrls = distinctUrls
        )
    }

    private fun runSseHandshake(
        server: McpServerConfig,
        optionalInitPayload: String?,
        optionalInitId: Int?
    ): Pair<String?, String?> {
        val sseClient = client.newBuilder()
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
        val reqBuilder = Request.Builder()
            .url(server.url.trim())
            .addHeader("Accept", "text/event-stream")
            .get()
        buildAuthHeaders(server).forEach { (k, v) -> reqBuilder.addHeader(k, v) }

        var sessionId: String? = null
        var endpointUrl: String? = null

        sseClient.newCall(reqBuilder.build()).execute().use { res ->
            if (res.code == 401 || res.code == 403) {
                throw McpAuthRequiredException(
                    "${server.name} authentication required (HTTP ${res.code}). Verify ${server.authType.label} credentials in Admin Control."
                )
            }
            if (!res.isSuccessful) {
                // Fallback: server might only accept POST Streamable HTTP on this URL
                if (res.code == 405 && optionalInitPayload != null) {
                    val (sid, _) = executeStreamableHttpRpc(server, optionalInitPayload, null, expectedId = optionalInitId)
                    return sid to server.url.trim()
                }
                val errBody = res.body?.string().orEmpty().take(180)
                throw IllegalStateException("${server.name} SSE handshake returned HTTP ${res.code}: $errBody")
            }
            sessionId = res.header("Mcp-Session-Id")?.takeIf { it.isNotBlank() }
            val reader = res.body?.charStream()?.buffered() ?: return sessionId to null
            var currentEvent = ""
            var linesRead = 0
            while (linesRead < 40) {
                val line = runCatching { reader.readLine() }.getOrNull() ?: break
                linesRead++
                when {
                    line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                    line.startsWith("data:") -> {
                        val data = line.removePrefix("data:").trim()
                        if (currentEvent.equals("endpoint", ignoreCase = true) ||
                            (data.startsWith("/") || data.startsWith("http", ignoreCase = true))
                        ) {
                            endpointUrl = resolveRelativeEndpoint(server.url.trim(), data)
                            break
                        }
                    }
                }
            }
        }

        if (!endpointUrl.isNullOrBlank() && optionalInitPayload != null) {
            runCatching {
                executeRpcOverSse(server, endpointUrl!!, optionalInitPayload, sessionId, optionalInitId)
            }
        }
        return sessionId to (endpointUrl ?: server.url.trim())
    }

    private fun executeRpcOverSse(
        server: McpServerConfig,
        postUrl: String,
        payload: String,
        sessionId: String?,
        expectedId: Int?
    ): Pair<String?, JSONObject> {
        return executeStreamableHttpRpc(
            server = server.copy(url = postUrl),
            payload = payload,
            sessionId = sessionId,
            expectedId = expectedId
        )
    }

    private fun resolveRelativeEndpoint(baseUrl: String, discovered: String): String {
        val clean = discovered.trim()
        if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            return clean
        }
        return runCatching {
            URI(baseUrl).resolve(clean).toString()
        }.getOrDefault(baseUrl)
    }

    private fun downloadRemoteMedia(context: Context, url: String, isVideo: Boolean): File? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "FirechatAI/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val folder = File(context.filesDir, if (isVideo) "studio_videos" else "studio_images").apply { mkdirs() }
                val ext = if (isVideo) "mp4" else "png"
                val out = File(folder, "mcp_${System.currentTimeMillis()}.$ext")
                res.body?.byteStream()?.use { input ->
                    FileOutputStream(out).use { fos -> input.copyTo(fos) }
                } ?: return@runCatching null
                if (out.length() > 1024L) out else null
            }
        }.getOrNull()
    }

    private fun executeStreamableHttpRpc(
        server: McpServerConfig,
        payload: String,
        sessionId: String?,
        expectedId: Int? = null
    ): Pair<String?, JSONObject> {
        val builder = Request.Builder()
            .url(server.url.trim())
            .addHeader("Accept", "application/json, text/event-stream")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))

        if (!sessionId.isNullOrBlank()) {
            builder.addHeader("Mcp-Session-Id", sessionId)
        }
        buildAuthHeaders(server).forEach { (k, v) -> builder.addHeader(k, v) }

        client.newCall(builder.build()).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val nextSid = res.header("Mcp-Session-Id")?.takeIf { it.isNotBlank() }
            if (!res.isSuccessful) {
                if (res.code == 401 || res.code == 403) {
                    throw McpAuthRequiredException(
                        "${server.name} authentication failed (HTTP ${res.code}). Check credentials in Admin Control."
                    )
                }
                throw IllegalStateException("${server.name} returned HTTP ${res.code}: ${raw.take(220)}")
            }
            val parsedObj = parseJsonRpcOrSsePayload(raw, expectedId)
            return nextSid to parsedObj
        }
    }

    fun parseJsonRpcOrSsePayload(raw: String, expectedId: Int? = null): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JSONObject()
        if (trimmed.startsWith("{")) {
            return runCatching { JSONObject(trimmed) }.getOrDefault(JSONObject())
        }
        val candidates = trimmed.lines()
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.startsWith("{") }
            .mapNotNull { runCatching { JSONObject(it) }.getOrNull() }
        if (candidates.isEmpty()) return JSONObject()
        if (expectedId != null) {
            candidates.lastOrNull { it.optInt("id", Int.MIN_VALUE) == expectedId }?.let { return it }
        }
        return candidates.lastOrNull { it.has("result") || it.has("error") } ?: candidates.last()
    }
}

class McpAuthRequiredException(message: String) : IllegalStateException(message)
