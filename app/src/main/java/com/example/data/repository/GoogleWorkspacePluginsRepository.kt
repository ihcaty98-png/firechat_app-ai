package com.example.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.SecretRedactor
import com.example.data.model.ConnectedGooglePluginState
import com.example.data.model.ConnectedGooglePluginsStore
import com.example.data.model.GoogleWorkspacePluginId
import com.example.data.model.WebLinkCardInfo
import com.example.data.model.WorkspacePluginFetchResult
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.KeyStore
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.googlePluginsDataStore: DataStore<Preferences> by preferencesDataStore(name = "firechat_google_plugins")

class GoogleWorkspacePluginsRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private object Keys {
        val PLUGINS_STORE_ENC = stringPreferencesKey("plugins_store_enc")
    }

    val pluginsStateFlow: Flow<Map<GoogleWorkspacePluginId, ConnectedGooglePluginState>> =
        context.googlePluginsDataStore.data.map { prefs ->
            val rawEnc = prefs[Keys.PLUGINS_STORE_ENC].orEmpty()
            val decoded = runCatching {
                val raw = decrypt(rawEnc)
                if (raw.isBlank()) ConnectedGooglePluginsStore()
                else json.decodeFromString<ConnectedGooglePluginsStore>(raw)
            }.getOrDefault(ConnectedGooglePluginsStore())

            GoogleWorkspacePluginId.entries.associateWith { plugin ->
                decoded.plugins[plugin.name] ?: ConnectedGooglePluginState(pluginId = plugin.name)
            }
        }

    fun buildAuthorizationRequest(plugins: List<GoogleWorkspacePluginId>): AuthorizationRequest {
        val currentMap = kotlinx.coroutines.runBlocking { pluginsStateFlow.first() }
        val existingScopes = currentMap.values.filter { it.connected }.flatMap { it.grantedScopes }
        val targetScopes = plugins.flatMap { it.allRequestedScopes() }
        val mergedScopes = (existingScopes + targetScopes + "https://www.googleapis.com/auth/userinfo.email")
            .distinct()
            .map { Scope(it) }
        return AuthorizationRequest.builder()
            .setRequestedScopes(mergedScopes)
            .build()
    }

    suspend fun buildBrowserOAuthUrl(
        clientId: String,
        targetPlugins: List<GoogleWorkspacePluginId>,
        stateToken: String,
        redirectUri: String = LOOPBACK_REDIRECT_URI
    ): String {
        val canonicalRedirect = canonicalizeRedirectUri(redirectUri)
        val currentMap = pluginsStateFlow.first()
        val existingScopes = currentMap.values.filter { it.connected }.flatMap { it.grantedScopes }
        val targetScopes = targetPlugins.flatMap { it.allRequestedScopes() }
        val mergedScopes = (existingScopes + targetScopes + "https://www.googleapis.com/auth/userinfo.email")
            .distinct()
            .joinToString(" ")
        return Uri.parse("https://accounts.google.com/o/oauth2/v2/auth")
            .buildUpon()
            .appendQueryParameter("client_id", clientId.trim())
            .appendQueryParameter("redirect_uri", canonicalRedirect)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("scope", mergedScopes)
            .appendQueryParameter("include_granted_scopes", "true")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter("state", stateToken)
            .build()
            .toString()
    }

    /**
     * Runs a temporary 127.0.0.1 HTTP listener so Chrome / Android browser redirects
     * from https://accounts.google.com/o/oauth2/v2/auth capture #access_token + expires_in + scope cleanly
     * without popup blocking or disallowed_useragent WebView failures.
     */
    suspend fun awaitLoopbackOAuthCallback(
        timeoutMs: Long = 180_000L,
        redirectUri: String = LOOPBACK_REDIRECT_URI
    ): Result<Map<String, String>> = withContext(Dispatchers.IO) {
        var serverSocket: ServerSocket? = null
        val targetPort = resolveLoopbackPort(redirectUri)
        try {
            serverSocket = ServerSocket(targetPort, 8, InetAddress.getByName("127.0.0.1")).apply {
                reuseAddress = true
                soTimeout = 10_000
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val client = try {
                    serverSocket.accept()
                } catch (_: SocketTimeoutException) {
                    continue
                }
                client.use { socket ->
                    socket.soTimeout = 8_000
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val requestLine = reader.readLine().orEmpty()
                    var line = reader.readLine()
                    while (!line.isNullOrBlank()) {
                        line = reader.readLine()
                    }
                    val pathWithQuery = requestLine.split(" ").getOrNull(1).orEmpty()
                    val os = socket.getOutputStream()

                    if (pathWithQuery.startsWith("/token_capture")) {
                        val query = pathWithQuery.substringAfter("?", "")
                        val params = parseQueryString(query)
                        val body = """{"ok":true}"""
                        val resp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                        os.write(resp.toByteArray(Charsets.UTF_8))
                        os.flush()
                        return@withContext Result.success(params)
                    }

                    val directQuery = pathWithQuery.substringAfter("?", "")
                    val directParams = parseQueryString(directQuery)
                    if (!directParams["error"].isNullOrBlank() || !directParams["access_token"].isNullOrBlank()) {
                        val errMsg = directParams["error_description"] ?: directParams["error"]
                        val html = buildRedirectReturnHtml(
                            title = if (errMsg.isNullOrBlank()) "Connected to Firechat ai" else "Google OAuth Error",
                            message = errMsg ?: "Returning to Firechat ai..."
                        )
                        val bytes = html.toByteArray(Charsets.UTF_8)
                        val resp = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        os.write(resp.toByteArray(Charsets.UTF_8))
                        os.write(bytes)
                        os.flush()
                        return@withContext Result.success(directParams)
                    }

                    // Standard fragment callback page: extracts window.location.hash and posts to /token_capture
                    val html = """
                        <!doctype html>
                        <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                        <title>Firechat ai · Google OAuth</title>
                        <style>body{background:#111216;color:#f3f4f6;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:92vh;margin:0;text-align:center;padding:24px;}
                        .card{max-width:420px;background:#1b1d24;border:1px solid #2e323e;border-radius:16px;padding:24px;}</style>
                        </head><body><div class="card"><h2 id="st">Finalizing Google Workspace connection…</h2>
                        <p id="sub" style="color:#9ca3af;font-size:14px;">Returning automatically to Firechat ai Settings → Plugins.</p>
                        </div><script>
                        (function(){
                          var raw = (window.location.hash || '').replace(/^#/, '') || (window.location.search || '').replace(/^\?/, '');
                          fetch('/token_capture?' + raw).finally(function(){
                            document.getElementById('st').textContent = 'Google OAuth Complete';
                            document.getElementById('sub').textContent = 'You can return to Firechat ai now.';
                            setTimeout(function(){ window.location.href = 'firechatai://oauth2redirect?done=1'; }, 250);
                          });
                        })();
                        </script></body></html>
                    """.trimIndent()
                    val bytes = html.toByteArray(Charsets.UTF_8)
                    val resp = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    os.write(resp.toByteArray(Charsets.UTF_8))
                    os.write(bytes)
                    os.flush()
                }
            }
            Result.failure(IllegalStateException("Google OAuth sign-in timed out before completing."))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { serverSocket?.close() }
        }
    }

    private fun buildRedirectReturnHtml(title: String, message: String): String = """
        <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>$title</title></head><body style="background:#111216;color:#f3f4f6;font-family:sans-serif;padding:28px;text-align:center;">
        <h2>$title</h2><p>$message</p>
        <script>setTimeout(function(){ window.location.href = 'firechatai://oauth2redirect?done=1'; }, 350);</script>
        </body></html>
    """.trimIndent()

    private fun parseQueryString(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val k = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
            val v = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
            k to v
        }.toMap()
    }

    suspend fun saveAuthorizedGrant(
        plugin: GoogleWorkspacePluginId,
        accessToken: String,
        grantedScopes: List<String>,
        expiresInSec: Long = 3600L
    ) {
        saveAuthorizedGrantBatch(
            targetPlugins = listOf(plugin),
            accessToken = accessToken,
            grantedScopes = grantedScopes,
            expiresInSec = expiresInSec
        )
    }

    suspend fun saveAuthorizedGrantBatch(
        targetPlugins: List<GoogleWorkspacePluginId>,
        accessToken: String,
        grantedScopes: List<String>,
        expiresInSec: Long = 3600L
    ) {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            targetPlugins.forEach {
                markPluginError(it, "Google OAuth did not return an access token.", invalidateToken = true)
            }
            return
        }
        val accountEmail = fetchGoogleUserEmail(cleanToken).orEmpty()
        val normalizedScopes = grantedScopes
            .flatMap { it.split(" ", ",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val nowMs = System.currentTimeMillis()
        val expiresAtMs = nowMs + expiresInSec.coerceAtLeast(300L) * 1000L

        updateStore { store ->
            val updated = store.plugins.toMutableMap()
            GoogleWorkspacePluginId.entries.forEach { entry ->
                val existing = updated[entry.name]
                val matchesTarget = entry in targetPlugins
                val scopeGranted = entry.primaryScope in normalizedScopes
                if (matchesTarget || scopeGranted) {
                    val combinedScopes = (existing?.grantedScopes.orEmpty() + normalizedScopes + entry.allRequestedScopes()).distinct()
                    updated[entry.name] = ConnectedGooglePluginState(
                        pluginId = entry.name,
                        connected = true,
                        accountEmail = accountEmail.ifBlank { existing?.accountEmail.orEmpty() },
                        accessToken = cleanToken,
                        tokenAcquiredAtMs = nowMs,
                        expiresAtMs = expiresAtMs,
                        grantedScopes = combinedScopes,
                        lastError = null
                    )
                }
            }
            store.copy(plugins = updated)
        }
    }

    suspend fun disconnectPlugin(plugin: GoogleWorkspacePluginId) {
        val allMap = pluginsStateFlow.first()
        val existing = allMap[plugin]
        val token = existing?.accessToken.orEmpty().trim()
        val stillUsedElsewhere = token.isNotBlank() && allMap.any { (id, st) ->
            id != plugin && st.connected && st.accessToken == token
        }
        if (token.isNotBlank() && !stillUsedElsewhere) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = URLEncoder.encode(token, "UTF-8")
                    val req = Request.Builder()
                        .url("https://oauth2.googleapis.com/revoke?token=$encoded")
                        .post("".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
        }
        updateStore { store ->
            val updated = store.plugins.toMutableMap()
            updated[plugin.name] = ConnectedGooglePluginState(
                pluginId = plugin.name,
                connected = false,
                accountEmail = "",
                accessToken = "",
                tokenAcquiredAtMs = 0L,
                expiresAtMs = 0L,
                grantedScopes = emptyList(),
                lastError = null
            )
            store.copy(plugins = updated)
        }
    }

    suspend fun disconnectAllPlugins() {
        val tokens = pluginsStateFlow.first().values.mapNotNull { it.accessToken.trim().takeIf { t -> t.isNotBlank() } }.distinct()
        withContext(Dispatchers.IO) {
            tokens.forEach { token ->
                runCatching {
                    val encoded = URLEncoder.encode(token, "UTF-8")
                    val req = Request.Builder()
                        .url("https://oauth2.googleapis.com/revoke?token=$encoded")
                        .post("".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
        }
        clearAllPlugins()
    }

    suspend fun markPluginError(
        plugin: GoogleWorkspacePluginId,
        errorMessage: String,
        invalidateToken: Boolean = false
    ) {
        val cleanErr = SecretRedactor.sanitize(errorMessage).take(260)
        updateStore { store ->
            val current = store.plugins[plugin.name] ?: ConnectedGooglePluginState(pluginId = plugin.name)
            val next = if (invalidateToken) {
                current.copy(
                    connected = false,
                    accessToken = "",
                    expiresAtMs = 0L,
                    lastError = cleanErr
                )
            } else {
                current.copy(lastError = cleanErr)
            }
            val updated = store.plugins.toMutableMap()
            updated[plugin.name] = next
            store.copy(plugins = updated)
        }
    }

    suspend fun clearAllPlugins() {
        context.googlePluginsDataStore.edit { it.clear() }
    }

    fun detectWorkspaceIntent(rawPrompt: String): GoogleWorkspacePluginId? {
        val lower = rawPrompt.trim().lowercase()
        if (lower.isBlank()) return null

        val isConceptualQuestion = (
            lower.startsWith("what is ") ||
                lower.startsWith("how to use ") ||
                lower.startsWith("explain ") ||
                lower.startsWith("what does ")
            ) &&
            !lower.contains("my ") &&
            !lower.contains("check ") &&
            !lower.contains("list ") &&
            !lower.contains("read ") &&
            !lower.contains("show ") &&
            !lower.contains("search ") &&
            !lower.contains("find ") &&
            !lower.contains("fetch ")

        if (isConceptualQuestion) return null

        return when {
            lower.contains("google drive") || lower.contains("my drive") ||
                lower.contains("drive files") || lower.contains("drive folder") ||
                lower.contains("in drive") || lower.contains("on drive") -> GoogleWorkspacePluginId.GOOGLE_DRIVE

            lower.contains("google sheet") || lower.contains("google sheets") ||
                lower.contains("my sheets") || lower.contains("spreadsheet") -> GoogleWorkspacePluginId.GOOGLE_SHEETS

            lower.contains("gmail") || lower.contains("my email") ||
                lower.contains("my emails") || lower.contains("unread email") ||
                lower.contains("recent email") || lower.contains("check email") ||
                lower.contains("search email") || lower.contains("my inbox") ||
                lower.contains("in inbox") -> GoogleWorkspacePluginId.GMAIL

            lower.contains("google calendar") || lower.contains("my calendar") ||
                lower.contains("upcoming event") || lower.contains("upcoming events") ||
                lower.contains("today's schedule") || lower.contains("my agenda") ||
                lower.contains("calendar events") || lower.contains("check calendar") ||
                lower.contains("my meetings") -> GoogleWorkspacePluginId.GOOGLE_CALENDAR

            lower.contains("google doc") || lower.contains("google docs") ||
                lower.contains("my docs") || lower.contains("my google document") -> GoogleWorkspacePluginId.GOOGLE_DOCS

            lower.contains("google slide") || lower.contains("google slides") ||
                lower.contains("my slides") || lower.contains("my presentations") -> GoogleWorkspacePluginId.GOOGLE_SLIDES

            lower.contains("google task") || lower.contains("google tasks") ||
                lower.contains("my tasks") || lower.contains("create task") ||
                lower.contains("add task") -> GoogleWorkspacePluginId.GOOGLE_TASKS

            lower.contains("google chat") || lower.contains("chat spaces") ||
                lower.contains("chat space") -> GoogleWorkspacePluginId.GOOGLE_CHAT

            lower.contains("google form") || lower.contains("google forms") ||
                lower.contains("form responses") -> GoogleWorkspacePluginId.GOOGLE_FORMS

            lower.contains("google keep") || lower.contains("my keep") ||
                lower.contains("keep notes") -> GoogleWorkspacePluginId.GOOGLE_KEEP

            lower.contains("google meet") || lower.contains("meet recording") ||
                lower.contains("meet conferences") || lower.contains("meeting records") -> GoogleWorkspacePluginId.GOOGLE_MEET

            lower.contains("google contact") || lower.contains("google contacts") ||
                lower.contains("my contacts") || lower.contains("find contact") -> GoogleWorkspacePluginId.GOOGLE_CONTACTS

            else -> null
        }
    }

    suspend fun fetchLiveWorkspaceContext(
        plugin: GoogleWorkspacePluginId,
        userPrompt: String
    ): Result<WorkspacePluginFetchResult> = withContext(Dispatchers.IO) {
        val state = pluginsStateFlow.first()[plugin]
        val token = state?.accessToken.orEmpty().trim()
        if (state?.connected != true || token.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("${plugin.title} is not connected. Open Settings → Plugins to sign in with Google.")
            )
        }
        if (state.expiresAtMs > 0L && System.currentTimeMillis() > state.expiresAtMs) {
            markPluginError(
                plugin = plugin,
                errorMessage = "${plugin.title} OAuth access token expired. Tap Connect in Settings → Plugins.",
                invalidateToken = true
            )
            return@withContext Result.failure(
                IllegalStateException("${plugin.title} OAuth access token expired. Reconnect in Settings → Plugins.")
            )
        }

        val outcome = when (plugin) {
            GoogleWorkspacePluginId.GOOGLE_DRIVE -> fetchDriveFiles(token, userPrompt)
            GoogleWorkspacePluginId.GOOGLE_SHEETS -> fetchSheetsData(token, userPrompt)
            GoogleWorkspacePluginId.GMAIL -> fetchGmailMessages(token, userPrompt)
            GoogleWorkspacePluginId.GOOGLE_CALENDAR -> fetchCalendarEvents(token)
            GoogleWorkspacePluginId.GOOGLE_DOCS -> fetchDocsData(token, userPrompt)
            GoogleWorkspacePluginId.GOOGLE_SLIDES -> fetchSlidesData(token, userPrompt)
            GoogleWorkspacePluginId.GOOGLE_TASKS -> fetchOrCreateTasks(token, userPrompt)
            GoogleWorkspacePluginId.GOOGLE_CHAT -> fetchChatSpaces(token)
            GoogleWorkspacePluginId.GOOGLE_FORMS -> fetchFormsData(token)
            GoogleWorkspacePluginId.GOOGLE_KEEP -> fetchKeepNotes(token)
            GoogleWorkspacePluginId.GOOGLE_MEET -> fetchMeetConferences(token)
            GoogleWorkspacePluginId.GOOGLE_CONTACTS -> fetchContacts(token, userPrompt)
        }

        outcome.onFailure { err ->
            val msg = err.message.orEmpty()
            val isUnauthorized = msg.contains("HTTP 401", ignoreCase = true) ||
                msg.contains("invalid_token", ignoreCase = true) ||
                msg.contains("Invalid Credentials", ignoreCase = true)
            if (isUnauthorized) {
                markPluginError(
                    plugin = plugin,
                    errorMessage = "Google OAuth session expired. Reconnect in Settings → Plugins.",
                    invalidateToken = true
                )
            } else {
                markPluginError(plugin = plugin, errorMessage = msg, invalidateToken = false)
            }
        }
        outcome
    }

    private suspend fun fetchGoogleUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val body = res.body?.string().orEmpty()
                val obj = JSONObject(body)
                obj.optString("email").takeIf { it.isNotBlank() }
                    ?: obj.optString("name").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun executeAuthorizedGet(url: String, token: String): Result<JSONObject> {
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = parseGoogleErrorMessage(res.code, raw)
                    throw IllegalStateException(msg)
                }
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }
        }
    }

    private fun executeAuthorizedPost(url: String, token: String, payload: JSONObject): Result<JSONObject> {
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = parseGoogleErrorMessage(res.code, raw)
                    throw IllegalStateException(msg)
                }
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }
        }
    }

    private fun parseGoogleErrorMessage(code: Int, raw: String): String {
        val parsed = runCatching {
            val errObj = JSONObject(raw).optJSONObject("error")
            val message = errObj?.optString("message").orEmpty()
            val status = errObj?.optString("status").orEmpty()
            listOf(status, message).filter { it.isNotBlank() }.joinToString(": ")
        }.getOrNull().orEmpty()
        return if (parsed.isNotBlank()) "Google API HTTP $code ($parsed)" else "Google API HTTP $code"
    }

    private fun fetchDriveFiles(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val queryTerm = extractSearchTerm(userPrompt, listOf("drive", "files", "folder", "search", "find", "list", "show", "my", "check"))
        val qParam = if (queryTerm.isNotBlank()) {
            val safe = queryTerm.replace("'", "")
            "&q=${URLEncoder.encode("name contains '$safe' and trashed = false", "UTF-8")}"
        } else {
            "&q=${URLEncoder.encode("trashed = false", "UTF-8")}"
        }
        val url = "https://www.googleapis.com/drive/v3/files?pageSize=12&orderBy=modifiedTime%20desc&fields=files(id,name,mimeType,modifiedTime,webViewLink)$qParam"
        val jsonObj = executeAuthorizedGet(url, token).getOrElse { return Result.failure(it) }
        val files = jsonObj.optJSONArray("files") ?: JSONArray()
        val links = mutableListOf<WebLinkCardInfo>()
        val sb = StringBuilder()
        sb.appendLine("### Google Drive Files (${files.length()})")
        if (files.length() == 0) {
            sb.appendLine("No matching files were found in your Google Drive.")
        } else {
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name", "Untitled")
                val mime = f.optString("mimeType", "").substringAfterLast('.')
                val modified = f.optString("modifiedTime", "").take(16).replace('T', ' ')
                val webLink = f.optString("webViewLink", "")
                sb.appendLine("- **$name** ($mime)${if (modified.isNotBlank()) " · modified $modified" else ""}")
                if (webLink.isNotBlank()) {
                    links.add(WebLinkCardInfo(url = webLink, title = name, domain = "drive.google.com", summary = mime))
                }
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_DRIVE,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = files.length()
            )
        )
    }

    private fun fetchSheetsData(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val searchUrl = "https://www.googleapis.com/drive/v3/files?pageSize=5&orderBy=modifiedTime%20desc&fields=files(id,name,webViewLink)&q=${
            URLEncoder.encode("mimeType='application/vnd.google-apps.spreadsheet' and trashed = false", "UTF-8")
        }"
        val driveObj = executeAuthorizedGet(searchUrl, token).getOrElse { return Result.failure(it) }
        val files = driveObj.optJSONArray("files") ?: JSONArray()
        if (files.length() == 0) {
            return Result.success(
                WorkspacePluginFetchResult(
                    plugin = GoogleWorkspacePluginId.GOOGLE_SHEETS,
                    summaryMarkdown = "No spreadsheets found in your Google Drive.",
                    itemCount = 0
                )
            )
        }
        val links = mutableListOf<WebLinkCardInfo>()
        val sb = StringBuilder()
        val topSheet = files.optJSONObject(0)!!
        val topId = topSheet.optString("id")
        val topTitle = topSheet.optString("name", "Spreadsheet")
        val topLink = topSheet.optString("webViewLink")
        if (topLink.isNotBlank()) {
            links.add(WebLinkCardInfo(url = topLink, title = topTitle, domain = "docs.google.com", summary = "Google Sheets"))
        }

        val metaUrl = "https://sheets.googleapis.com/v4/spreadsheets/$topId?fields=properties.title,sheets.properties.title"
        val metaObj = executeAuthorizedGet(metaUrl, token).getOrNull()
        val firstTab = metaObj?.optJSONArray("sheets")?.optJSONObject(0)
            ?.optJSONObject("properties")?.optString("title").orEmpty()
        sb.appendLine("### Google Sheets: $topTitle")
        if (firstTab.isNotBlank()) {
            val range = URLEncoder.encode("'$firstTab'!A1:H20", "UTF-8")
            val valuesObj = executeAuthorizedGet("https://sheets.googleapis.com/v4/spreadsheets/$topId/values/$range", token).getOrNull()
            val rows = valuesObj?.optJSONArray("values") ?: JSONArray()
            sb.appendLine("Tab **$firstTab** (${rows.length()} row(s) loaded):")
            for (r in 0 until rows.length().coerceAtMost(12)) {
                val rowArr = rows.optJSONArray(r) ?: continue
                val cells = (0 until rowArr.length()).map { idx -> rowArr.optString(idx) }
                sb.appendLine("- Row ${r + 1}: ${cells.joinToString(" | ")}")
            }
        }
        if (files.length() > 1) {
            sb.appendLine("\nOther recent spreadsheets:")
            for (i in 1 until files.length()) {
                val item = files.optJSONObject(i) ?: continue
                val link = item.optString("webViewLink")
                val name = item.optString("name")
                sb.appendLine("- $name")
                if (link.isNotBlank()) links.add(WebLinkCardInfo(url = link, title = name, domain = "docs.google.com", summary = "Google Sheets"))
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_SHEETS,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = files.length()
            )
        )
    }

    private fun fetchGmailMessages(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val lower = userPrompt.lowercase()
        val qClause = when {
            lower.contains("unread") -> "&q=${URLEncoder.encode("is:unread", "UTF-8")}"
            else -> ""
        }
        val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=6$qClause"
        val listObj = executeAuthorizedGet(listUrl, token).getOrElse { return Result.failure(it) }
        val messages = listObj.optJSONArray("messages") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Gmail Inbox (${messages.length()} message(s))")
        if (messages.length() == 0) {
            sb.appendLine("No messages matched your query.")
        } else {
            for (i in 0 until messages.length().coerceAtMost(6)) {
                val id = messages.optJSONObject(i)?.optString("id").orEmpty()
                if (id.isBlank()) continue
                val detail = executeAuthorizedGet(
                    "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=Subject&metadataHeaders=From&metadataHeaders=Date",
                    token
                ).getOrNull() ?: continue
                val headers = detail.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
                var subject = "(No subject)"
                var from = "Unknown sender"
                var date = ""
                for (h in 0 until headers.length()) {
                    val hdr = headers.optJSONObject(h) ?: continue
                    when (hdr.optString("name")) {
                        "Subject" -> subject = hdr.optString("value").ifBlank { subject }
                        "From" -> from = hdr.optString("value").ifBlank { from }
                        "Date" -> date = hdr.optString("value").take(22)
                    }
                }
                val snippet = detail.optString("snippet").trim()
                sb.appendLine("- **$subject** — $from${if (date.isNotBlank()) " ($date)" else ""}")
                if (snippet.isNotBlank()) sb.appendLine("  $snippet")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GMAIL,
                summaryMarkdown = sb.toString().trim(),
                links = listOf(WebLinkCardInfo(url = "https://mail.google.com", title = "Open Gmail", domain = "mail.google.com")),
                itemCount = messages.length()
            )
        )
    }

    private fun fetchCalendarEvents(token: String): Result<WorkspacePluginFetchResult> {
        val nowIso = URLEncoder.encode(Instant.now().toString(), "UTF-8")
        val url = "https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=12&singleEvents=true&orderBy=startTime&timeMin=$nowIso"
        val calObj = executeAuthorizedGet(url, token).getOrElse { return Result.failure(it) }
        val items = calObj.optJSONArray("items") ?: JSONArray()
        val links = mutableListOf<WebLinkCardInfo>()
        val sb = StringBuilder()
        sb.appendLine("### Upcoming Google Calendar Events (${items.length()})")
        if (items.length() == 0) {
            sb.appendLine("No upcoming events found on your primary calendar.")
        } else {
            for (i in 0 until items.length()) {
                val ev = items.optJSONObject(i) ?: continue
                val summary = ev.optString("summary", "(Untitled event)")
                val startObj = ev.optJSONObject("start")
                val startTime = startObj?.optString("dateTime").orEmpty().ifBlank { startObj?.optString("date").orEmpty() }
                val location = ev.optString("location")
                val htmlLink = ev.optString("htmlLink")
                sb.appendLine("- **$summary** · $startTime${if (location.isNotBlank()) " · $location" else ""}")
                if (htmlLink.isNotBlank()) {
                    links.add(WebLinkCardInfo(url = htmlLink, title = summary, domain = "calendar.google.com", summary = startTime))
                }
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_CALENDAR,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = items.length()
            )
        )
    }

    private fun fetchDocsData(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val searchUrl = "https://www.googleapis.com/drive/v3/files?pageSize=6&orderBy=modifiedTime%20desc&fields=files(id,name,webViewLink)&q=${
            URLEncoder.encode("mimeType='application/vnd.google-apps.document' and trashed = false", "UTF-8")
        }"
        val driveObj = executeAuthorizedGet(searchUrl, token).getOrElse { return Result.failure(it) }
        val files = driveObj.optJSONArray("files") ?: JSONArray()
        if (files.length() == 0) {
            return Result.success(
                WorkspacePluginFetchResult(
                    plugin = GoogleWorkspacePluginId.GOOGLE_DOCS,
                    summaryMarkdown = "No Google Docs documents found in your Drive.",
                    itemCount = 0
                )
            )
        }
        val topDoc = files.optJSONObject(0)!!
        val docId = topDoc.optString("id")
        val docName = topDoc.optString("name", "Untitled Doc")
        val docUrl = topDoc.optString("webViewLink")
        val docJson = executeAuthorizedGet("https://docs.googleapis.com/v1/documents/$docId", token).getOrNull()
        val excerpt = buildString {
            val contentArr = docJson?.optJSONObject("body")?.optJSONArray("content") ?: JSONArray()
            for (i in 0 until contentArr.length()) {
                val para = contentArr.optJSONObject(i)?.optJSONObject("paragraph") ?: continue
                val elems = para.optJSONArray("elements") ?: continue
                for (j in 0 until elems.length()) {
                    val txt = elems.optJSONObject(j)?.optJSONObject("textRun")?.optString("content").orEmpty()
                    if (txt.isNotBlank()) append(txt)
                }
                if (length >= 1600) break
            }
        }.trim().take(1600)

        val sb = StringBuilder()
        sb.appendLine("### Google Docs: $docName")
        if (excerpt.isNotBlank()) {
            sb.appendLine(excerpt)
        } else {
            sb.appendLine("Document is empty or contains non-text elements.")
        }
        val links = mutableListOf<WebLinkCardInfo>()
        for (i in 0 until files.length()) {
            val item = files.optJSONObject(i) ?: continue
            val link = item.optString("webViewLink")
            if (link.isNotBlank()) {
                links.add(WebLinkCardInfo(url = link, title = item.optString("name"), domain = "docs.google.com", summary = "Google Docs"))
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_DOCS,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = files.length()
            )
        )
    }

    private fun fetchSlidesData(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val searchUrl = "https://www.googleapis.com/drive/v3/files?pageSize=6&orderBy=modifiedTime%20desc&fields=files(id,name,webViewLink)&q=${
            URLEncoder.encode("mimeType='application/vnd.google-apps.presentation' and trashed = false", "UTF-8")
        }"
        val driveObj = executeAuthorizedGet(searchUrl, token).getOrElse { return Result.failure(it) }
        val files = driveObj.optJSONArray("files") ?: JSONArray()
        if (files.length() == 0) {
            return Result.success(
                WorkspacePluginFetchResult(
                    plugin = GoogleWorkspacePluginId.GOOGLE_SLIDES,
                    summaryMarkdown = "No Google Slides presentations found in your Drive.",
                    itemCount = 0
                )
            )
        }
        val topDeck = files.optJSONObject(0)!!
        val deckId = topDeck.optString("id")
        val deckTitle = topDeck.optString("name", "Presentation")
        val presObj = executeAuthorizedGet("https://slides.googleapis.com/v1/presentations/$deckId", token).getOrNull()
        val slidesArr = presObj?.optJSONArray("slides") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Google Slides: $deckTitle (${slidesArr.length()} slide(s))")
        for (s in 0 until slidesArr.length().coerceAtMost(8)) {
            val slide = slidesArr.optJSONObject(s) ?: continue
            val pageElems = slide.optJSONArray("pageElements") ?: JSONArray()
            val slideText = buildString {
                for (p in 0 until pageElems.length()) {
                    val textElems = pageElems.optJSONObject(p)?.optJSONObject("shape")?.optJSONObject("text")?.optJSONArray("textElements") ?: continue
                    for (t in 0 until textElems.length()) {
                        val content = textElems.optJSONObject(t)?.optJSONObject("textRun")?.optString("content").orEmpty().trim()
                        if (content.isNotBlank()) append("$content ")
                    }
                }
            }.trim().take(160)
            sb.appendLine("- Slide ${s + 1}: ${slideText.ifBlank { "(visual slide)" }}")
        }
        val links = (0 until files.length()).mapNotNull { idx ->
            val item = files.optJSONObject(idx) ?: return@mapNotNull null
            val link = item.optString("webViewLink")
            if (link.isBlank()) null else WebLinkCardInfo(url = link, title = item.optString("name"), domain = "docs.google.com", summary = "Google Slides")
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_SLIDES,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = files.length()
            )
        )
    }

    private fun fetchOrCreateTasks(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val createMatch = Regex("""^(?:create|add)\s+(?:a\s+)?(?:google\s+)?task(?:\s+to)?\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(userPrompt.trim())
        val sb = StringBuilder()
        if (createMatch != null) {
            val title = createMatch.groupValues[1].trim()
            if (title.isNotBlank()) {
                val created = executeAuthorizedPost(
                    "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks",
                    token,
                    JSONObject().put("title", title)
                ).getOrElse { return Result.failure(it) }
                val createdTitle = created.optString("title", title)
                sb.appendLine("Created real Google Task: **$createdTitle**")
                return Result.success(
                    WorkspacePluginFetchResult(
                        plugin = GoogleWorkspacePluginId.GOOGLE_TASKS,
                        summaryMarkdown = sb.toString().trim(),
                        itemCount = 1
                    )
                )
            }
        }

        val tasksObj = executeAuthorizedGet("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?maxResults=20&showCompleted=false", token)
            .getOrElse { return Result.failure(it) }
        val items = tasksObj.optJSONArray("items") ?: JSONArray()
        sb.appendLine("### Google Tasks (${items.length()} open task(s))")
        if (items.length() == 0) {
            sb.appendLine("Your default Google Tasks list has no open tasks.")
        } else {
            for (i in 0 until items.length()) {
                val t = items.optJSONObject(i) ?: continue
                val title = t.optString("title", "(Untitled task)")
                val due = t.optString("due").take(10)
                val notes = t.optString("notes").take(80)
                sb.appendLine("- **$title**${if (due.isNotBlank()) " · due $due" else ""}${if (notes.isNotBlank()) " — $notes" else ""}")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_TASKS,
                summaryMarkdown = sb.toString().trim(),
                itemCount = items.length()
            )
        )
    }

    private fun fetchChatSpaces(token: String): Result<WorkspacePluginFetchResult> {
        val spacesObj = executeAuthorizedGet("https://chat.googleapis.com/v1/spaces?pageSize=10", token)
            .getOrElse { return Result.failure(it) }
        val spaces = spacesObj.optJSONArray("spaces") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Google Chat Spaces (${spaces.length()})")
        if (spaces.length() == 0) {
            sb.appendLine("No Google Chat spaces returned for this account.")
        } else {
            for (i in 0 until spaces.length()) {
                val s = spaces.optJSONObject(i) ?: continue
                val name = s.optString("displayName").ifBlank { s.optString("name") }
                val type = s.optString("spaceType")
                sb.appendLine("- **$name** ($type)")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_CHAT,
                summaryMarkdown = sb.toString().trim(),
                itemCount = spaces.length()
            )
        )
    }

    private fun fetchFormsData(token: String): Result<WorkspacePluginFetchResult> {
        val searchUrl = "https://www.googleapis.com/drive/v3/files?pageSize=6&orderBy=modifiedTime%20desc&fields=files(id,name,webViewLink)&q=${
            URLEncoder.encode("mimeType='application/vnd.google-apps.form' and trashed = false", "UTF-8")
        }"
        val driveObj = executeAuthorizedGet(searchUrl, token).getOrElse { return Result.failure(it) }
        val files = driveObj.optJSONArray("files") ?: JSONArray()
        if (files.length() == 0) {
            return Result.success(
                WorkspacePluginFetchResult(
                    plugin = GoogleWorkspacePluginId.GOOGLE_FORMS,
                    summaryMarkdown = "No Google Forms found in your Drive.",
                    itemCount = 0
                )
            )
        }
        val topForm = files.optJSONObject(0)!!
        val formId = topForm.optString("id")
        val formName = topForm.optString("name", "Untitled Form")
        val formJson = executeAuthorizedGet("https://forms.googleapis.com/v1/forms/$formId", token).getOrNull()
        val responsesJson = executeAuthorizedGet("https://forms.googleapis.com/v1/forms/$formId/responses", token).getOrNull()
        val responsesArr = responsesJson?.optJSONArray("responses") ?: JSONArray()
        val questionsCount = formJson?.optJSONArray("items")?.length() ?: 0
        val sb = StringBuilder()
        sb.appendLine("### Google Forms: $formName")
        sb.appendLine("- Questions: $questionsCount · Recorded responses: ${responsesArr.length()}")
        val links = (0 until files.length()).mapNotNull { idx ->
            val item = files.optJSONObject(idx) ?: return@mapNotNull null
            val link = item.optString("webViewLink")
            if (link.isBlank()) null else WebLinkCardInfo(url = link, title = item.optString("name"), domain = "docs.google.com", summary = "Google Forms")
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_FORMS,
                summaryMarkdown = sb.toString().trim(),
                links = links,
                itemCount = files.length()
            )
        )
    }

    private fun fetchKeepNotes(token: String): Result<WorkspacePluginFetchResult> {
        val notesObj = executeAuthorizedGet("https://keep.googleapis.com/v1/notes?pageSize=12", token)
            .getOrElse { return Result.failure(it) }
        val notes = notesObj.optJSONArray("notes") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Google Keep Notes (${notes.length()})")
        if (notes.length() == 0) {
            sb.appendLine("No notes returned from Google Keep.")
        } else {
            for (i in 0 until notes.length()) {
                val n = notes.optJSONObject(i) ?: continue
                val title = n.optString("title", "Untitled note")
                val bodyText = n.optJSONObject("body")?.optJSONObject("text")?.optString("text").orEmpty().take(180)
                sb.appendLine("- **$title**${if (bodyText.isNotBlank()) ": $bodyText" else ""}")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_KEEP,
                summaryMarkdown = sb.toString().trim(),
                itemCount = notes.length()
            )
        )
    }

    private fun fetchMeetConferences(token: String): Result<WorkspacePluginFetchResult> {
        val meetObj = executeAuthorizedGet("https://meet.googleapis.com/v2/conferenceRecords?pageSize=10", token)
            .getOrElse { return Result.failure(it) }
        val records = meetObj.optJSONArray("conferenceRecords") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Google Meet Conference Records (${records.length()})")
        if (records.length() == 0) {
            sb.appendLine("No recent Google Meet conference records were found.")
        } else {
            for (i in 0 until records.length()) {
                val r = records.optJSONObject(i) ?: continue
                val startTime = r.optString("startTime")
                val endTime = r.optString("endTime")
                val space = r.optString("space")
                sb.appendLine("- Meeting **$space** · $startTime${if (endTime.isNotBlank()) " to $endTime" else ""}")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_MEET,
                summaryMarkdown = sb.toString().trim(),
                itemCount = records.length()
            )
        )
    }

    private fun fetchContacts(token: String, userPrompt: String): Result<WorkspacePluginFetchResult> {
        val searchTerm = extractSearchTerm(userPrompt, listOf("google", "contacts", "contact", "find", "search", "my", "check", "for", "number", "email"))
        val url = if (searchTerm.isNotBlank()) {
            "https://people.googleapis.com/v1/people:searchContacts?query=${URLEncoder.encode(searchTerm, "UTF-8")}&readMask=names,emailAddresses,phoneNumbers&pageSize=15"
        } else {
            "https://people.googleapis.com/v1/people/me/connections?personFields=names,emailAddresses,phoneNumbers&pageSize=15"
        }
        val resObj = executeAuthorizedGet(url, token).getOrElse { return Result.failure(it) }
        val items = resObj.optJSONArray("results") ?: resObj.optJSONArray("connections") ?: JSONArray()
        val sb = StringBuilder()
        sb.appendLine("### Google Contacts (${items.length()})")
        if (items.length() == 0) {
            sb.appendLine("No matching contacts were found.")
        } else {
            for (i in 0 until items.length()) {
                val rawObj = items.optJSONObject(i) ?: continue
                val person = rawObj.optJSONObject("person") ?: rawObj
                val name = person.optJSONArray("names")?.optJSONObject(0)?.optString("displayName") ?: "Unnamed contact"
                val email = person.optJSONArray("emailAddresses")?.optJSONObject(0)?.optString("value").orEmpty()
                val phone = person.optJSONArray("phoneNumbers")?.optJSONObject(0)?.optString("value").orEmpty()
                val details = listOf(email, phone).filter { it.isNotBlank() }.joinToString(" · ")
                sb.appendLine("- **$name**${if (details.isNotBlank()) " ($details)" else ""}")
            }
        }
        return Result.success(
            WorkspacePluginFetchResult(
                plugin = GoogleWorkspacePluginId.GOOGLE_CONTACTS,
                summaryMarkdown = sb.toString().trim(),
                itemCount = items.length()
            )
        )
    }

    private fun extractSearchTerm(rawPrompt: String, stopWords: List<String>): String {
        val tokens = rawPrompt.trim()
            .replace(Regex("""[^\p{L}\p{N}\s._-]"""), " ")
            .split(Regex("\\s+"))
            .filter { token ->
                val clean = token.lowercase()
                clean.length >= 2 && clean !in stopWords && clean !in setOf("in", "on", "to", "the", "a", "an", "from", "with", "of", "and")
            }
        return tokens.take(3).joinToString(" ").trim()
    }

    private suspend fun updateStore(transform: (ConnectedGooglePluginsStore) -> ConnectedGooglePluginsStore) {
        context.googlePluginsDataStore.edit { prefs ->
            val currentRaw = decrypt(prefs[Keys.PLUGINS_STORE_ENC].orEmpty())
            val current = if (currentRaw.isBlank()) ConnectedGooglePluginsStore()
            else runCatching { json.decodeFromString<ConnectedGooglePluginsStore>(currentRaw) }
                .getOrDefault(ConnectedGooglePluginsStore())
            val next = transform(current)
            prefs[Keys.PLUGINS_STORE_ENC] = encrypt(json.encodeToString(next))
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault("")
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isBlank()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return ""
            val ivLength = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLength)
            val cipherText = combined.copyOfRange(1 + ivLength, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "firechat_google_plugins_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val LOOPBACK_PORT = 48912
        const val LOOPBACK_REDIRECT_URI = "http://127.0.0.1:48912/oauth2callback"

        fun canonicalizeRedirectUri(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return LOOPBACK_REDIRECT_URI
            val clean = trimmed
                .substringBefore('#')
                .substringBefore('?')
                .trim()
            if (clean.isEmpty()) return LOOPBACK_REDIRECT_URI
            val lower = clean.lowercase()
            return if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("firechatai://")) {
                clean
            } else {
                LOOPBACK_REDIRECT_URI
            }
        }

        fun resolveLoopbackPort(redirectUri: String?): Int {
            val canonical = canonicalizeRedirectUri(redirectUri)
            val afterScheme = canonical.substringAfter("://", "")
            val authority = afterScheme.substringBefore("/")
            val portStr = authority.substringAfterLast(":", "")
            return portStr.toIntOrNull()?.takeIf { it in 1024..65535 } ?: LOOPBACK_PORT
        }
    }
}
