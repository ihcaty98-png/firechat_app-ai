package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.example.core.SecretRedactor
import com.example.data.model.AiProvider
import com.example.data.model.ByokSettings
import com.example.data.model.WorkspaceConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CodeExecutionResult(
    val blockKey: String,
    val language: String,
    val success: Boolean,
    val runtimeLabel: String,
    val stdout: String,
    val stderr: String,
    val generatedFiles: List<String> = emptyList(),
    val durationMs: Long = 0L
)

private data class ActiveE2bSandbox(
    val sandboxId: String,
    val domain: String,
    val accessToken: String,
    val apiKey: String
)

/**
 * 100% Real Code Interpreter execution engine:
 * - JavaScript / HTML: runs inside a sandboxed headless Android WebView on real Chromium V8,
 *   capturing console.log/warn/error, runtime exceptions, and final expression result.
 * - Python / Bash / TypeScript / SQL: executes inside a session-persistent E2B cloud sandbox
 *   when an E2B key is configured in Admin Control -> MakeCode, or via the paired Companion Bridge /exec.
 * - Never fabricates simulated outputs if no live runtime is available.
 */
object CodeInterpreterEngine {

    private val RUNNABLE_LANGUAGES = setOf(
        "python", "py",
        "javascript", "js",
        "typescript", "ts",
        "html", "htm",
        "bash", "sh", "shell",
        "sql"
    )

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    private val sessionSandboxes = ConcurrentHashMap<String, ActiveE2bSandbox>()
    private val sandboxMutex = Mutex()

    fun isRunnableLanguage(language: String): Boolean =
        language.trim().lowercase() in RUNNABLE_LANGUAGES

    fun resetSessionSandbox(sessionId: String) {
        sessionSandboxes.remove(sessionId)
    }

    suspend fun executeCodeBlock(
        context: Context,
        sessionId: String,
        blockKey: String,
        language: String,
        code: String,
        settings: ByokSettings,
        workspaceConfig: WorkspaceConfig
    ): CodeExecutionResult {
        val normLang = normalizeLanguage(language)
        val startedAt = System.currentTimeMillis()
        if (!isRunnableLanguage(normLang)) {
            return CodeExecutionResult(
                blockKey = blockKey,
                language = normLang,
                success = false,
                runtimeLabel = "Unsupported",
                stdout = "",
                stderr = "Language '$language' cannot be executed directly."
            )
        }

        // 1. Real session-persistent E2B Sandbox when configured (handles Python, JS, TS, Bash, SQL)
        val e2bKeys = settings.activeKeysFor(AiProvider.E2B)
        if (e2bKeys.isNotEmpty()) {
            val e2bResult = runInE2bSandbox(
                sessionId = sessionId,
                blockKey = blockKey,
                language = normLang,
                code = code,
                e2bKeys = e2bKeys,
                customEndpoint = settings.endpointFor(AiProvider.E2B),
                startedAt = startedAt
            )
            if (e2bResult != null) return e2bResult
        }

        // 2. Real Companion Bridge /exec when user paired local Linux/ADB workspace
        val bridgeUrl = workspaceConfig.bridgeUrl.ifBlank { workspaceConfig.tailscaleUrl }.trim().trimEnd('/')
        if (bridgeUrl.startsWith("http", ignoreCase = true) && normLang != "html") {
            val bridgeResult = runOnCompanionBridge(
                blockKey = blockKey,
                language = normLang,
                code = code,
                bridgeUrl = bridgeUrl,
                startedAt = startedAt
            )
            if (bridgeResult != null) return bridgeResult
        }

        // 3. Real On-Device Chromium WebView JS/HTML runtime (zero mocks)
        if (normLang == "javascript" || normLang == "html") {
            return runInWebViewSandbox(
                context = context,
                blockKey = blockKey,
                language = normLang,
                code = code,
                startedAt = startedAt
            )
        }

        // 4. Honest unconfigured diagnostic (100% No Fake)
        return CodeExecutionResult(
            blockKey = blockKey,
            language = normLang,
            success = false,
            runtimeLabel = "Runtime Not Configured",
            stdout = "",
            stderr = "Configure an E2B Sandbox key (Admin Control → MakeCode) or pair a local Companion Bridge to run ${normLang.uppercase()} on a real runtime.",
            durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun runInWebViewSandbox(
        context: Context,
        blockKey: String,
        language: String,
        code: String,
        startedAt: Long
    ): CodeExecutionResult = withContext(Dispatchers.Main) {
        val consoleLogs = mutableListOf<String>()
        val consoleErrors = mutableListOf<String>()
        val completion = CompletableDeferred<String>()
        val webView = WebView(context)
        try {
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = false
            webView.settings.allowFileAccess = false
            webView.webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                    if (msg != null) {
                        val line = msg.message().orEmpty()
                        if (msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                            consoleErrors.add(line)
                        } else {
                            consoleLogs.add(line)
                        }
                    }
                    return true
                }
            }
            val html = if (language == "html") {
                """
                <!DOCTYPE html>
                <html><head><meta charset="utf-8"/></head><body>
                $code
                </body></html>
                """.trimIndent()
            } else {
                "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/></head><body></body></html>"
            }
            webView.loadDataWithBaseURL("https://sandbox.firechat.local/", html, "text/html", "UTF-8", null)
            kotlinx.coroutines.delay(180L)

            if (language == "html") {
                webView.evaluateJavascript(
                    "(function(){ return document.body ? (document.body.innerText || '').trim().slice(0, 1500) : ''; })()"
                ) { raw ->
                    completion.complete(unquoteJsString(raw))
                }
            } else {
                val wrappedJs = """
                    (function() {
                        const __out = [];
                        const __origLog = console.log;
                        const __origErr = console.error;
                        console.log = function() {
                            __out.push(Array.from(arguments).map(x => typeof x === 'object' ? JSON.stringify(x) : String(x)).join(' '));
                            __origLog.apply(console, arguments);
                        };
                        console.error = function() {
                            __out.push('ERROR: ' + Array.from(arguments).map(x => typeof x === 'object' ? JSON.stringify(x) : String(x)).join(' '));
                            __origErr.apply(console, arguments);
                        };
                        try {
                            const __res = (0, eval)(${JSONObject.quote(code)});
                            if (__res !== undefined) {
                                __out.push(typeof __res === 'object' ? JSON.stringify(__res, null, 2) : String(__res));
                            }
                            return JSON.stringify({ ok: true, output: __out.join('\n') });
                        } catch (e) {
                            return JSON.stringify({ ok: false, error: (e && e.stack) ? String(e.stack) : String(e), output: __out.join('\n') });
                        }
                    })();
                """.trimIndent()
                webView.evaluateJavascript(wrappedJs) { raw ->
                    completion.complete(unquoteJsString(raw))
                }
            }

            val evalPayload = withTimeout(12_000L) { completion.await() }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            if (language == "html") {
                val out = buildString {
                    if (evalPayload.isNotBlank()) appendLine(evalPayload)
                    if (consoleLogs.isNotEmpty()) appendLine(consoleLogs.joinToString("\n"))
                }.trim()
                val err = consoleErrors.joinToString("\n").trim()
                CodeExecutionResult(
                    blockKey = blockKey,
                    language = language,
                    success = err.isEmpty(),
                    runtimeLabel = "Android WebView DOM/V8",
                    stdout = out.ifBlank { "HTML rendered cleanly in sandboxed WebView (${code.length} chars)." },
                    stderr = err,
                    durationMs = elapsed
                )
            } else {
                val parsed = runCatching { JSONObject(evalPayload) }.getOrNull()
                val ok = parsed?.optBoolean("ok", true) ?: (consoleErrors.isEmpty())
                val out = parsed?.optString("output").orEmpty().ifBlank { consoleLogs.joinToString("\n") }.trim()
                val err = parsed?.optString("error").orEmpty().ifBlank { consoleErrors.joinToString("\n") }.trim()
                CodeExecutionResult(
                    blockKey = blockKey,
                    language = language,
                    success = ok && err.isBlank(),
                    runtimeLabel = "Android WebView V8",
                    stdout = out,
                    stderr = err,
                    durationMs = elapsed
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CodeExecutionResult(
                blockKey = blockKey,
                language = language,
                success = false,
                runtimeLabel = "Android WebView V8",
                stdout = consoleLogs.joinToString("\n"),
                stderr = e.localizedMessage ?: "WebView sandbox execution failed.",
                durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            )
        } finally {
            runCatching {
                webView.stopLoading()
                webView.destroy()
            }
        }
    }

    private suspend fun runInE2bSandbox(
        sessionId: String,
        blockKey: String,
        language: String,
        code: String,
        e2bKeys: List<String>,
        customEndpoint: String,
        startedAt: Long
    ): CodeExecutionResult? = withContext(Dispatchers.IO) {
        val baseUrl = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.E2B.baseUrl
        var lastErr = ""

        for (rawKey in e2bKeys) {
            val apiKey = rawKey.trim()
            if (apiKey.isEmpty()) continue
            try {
                val sandbox = getOrCreateE2bSandbox(sessionId, baseUrl, apiKey)
                val execResult = executeInsideE2bEnvd(sandbox, blockKey, language, code, startedAt)
                if (execResult != null) return@withContext execResult
                // If existing cached sandbox expired, recreate once
                sessionSandboxes.remove(sessionId)
                val fresh = getOrCreateE2bSandbox(sessionId, baseUrl, apiKey)
                val retryResult = executeInsideE2bEnvd(fresh, blockKey, language, code, startedAt)
                if (retryResult != null) return@withContext retryResult
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = SecretRedactor.sanitize(e.localizedMessage ?: "E2B request failed")
            }
        }

        if (lastErr.isNotBlank() && language != "javascript" && language != "html") {
            CodeExecutionResult(
                blockKey = blockKey,
                language = language,
                success = false,
                runtimeLabel = "E2B Sandbox",
                stdout = "",
                stderr = lastErr,
                durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            )
        } else null
    }

    private suspend fun getOrCreateE2bSandbox(
        sessionId: String,
        baseUrl: String,
        apiKey: String
    ): ActiveE2bSandbox = sandboxMutex.withLock {
        sessionSandboxes[sessionId]?.let { existing ->
            if (existing.apiKey == apiKey) return@withLock existing
        }
        val payload = JSONObject()
            .put("templateID", "code-interpreter-v1")
            .put("timeout", 300)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/sandboxes")
            .addHeader("X-API-Key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                // Retry default base template if code-interpreter-v1 isn't enabled on this account
                val fallbackReq = Request.Builder()
                    .url("$baseUrl/sandboxes")
                    .addHeader("X-API-Key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(JSONObject().put("timeout", 300).toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                httpClient.newCall(fallbackReq).execute().use { fbRes ->
                    val fbRaw = fbRes.body?.string().orEmpty()
                    if (!fbRes.isSuccessful) {
                        throw IllegalStateException("E2B create sandbox HTTP ${fbRes.code}: ${fbRaw.take(180)}")
                    }
                    val obj = JSONObject(fbRaw)
                    val sbx = ActiveE2bSandbox(
                        sandboxId = obj.optString("sandboxID").ifBlank { obj.optString("sandboxId") },
                        domain = obj.optString("domain").ifBlank { "e2b.dev" },
                        accessToken = obj.optString("envdAccessToken"),
                        apiKey = apiKey
                    )
                    if (sbx.sandboxId.isBlank()) throw IllegalStateException("E2B did not return sandboxID")
                    sessionSandboxes[sessionId] = sbx
                    return@withLock sbx
                }
            }
            val obj = JSONObject(raw)
            val sbx = ActiveE2bSandbox(
                sandboxId = obj.optString("sandboxID").ifBlank { obj.optString("sandboxId") },
                domain = obj.optString("domain").ifBlank { "e2b.dev" },
                accessToken = obj.optString("envdAccessToken"),
                apiKey = apiKey
            )
            if (sbx.sandboxId.isBlank()) throw IllegalStateException("E2B did not return sandboxID")
            sessionSandboxes[sessionId] = sbx
            return@withLock sbx
        }
    }

    private fun executeInsideE2bEnvd(
        sandbox: ActiveE2bSandbox,
        blockKey: String,
        language: String,
        code: String,
        startedAt: Long
    ): CodeExecutionResult? {
        val codeToRun = when (language) {
            "bash" -> code
            "sql" -> "python3 - <<'EOF'\nimport sqlite3, json\nprint('Running SQL in Python sqlite3')\nconn = sqlite3.connect(':memory:')\nfor stmt in '''${code.replace("'''", "\\'\\'\\'")}'''.split(';'):\n    s = stmt.strip()\n    if not s: continue\n    cur = conn.execute(s)\n    rows = cur.fetchall()\n    if rows: print(json.dumps(rows, indent=2))\nconn.close()\nEOF"
            "typescript" -> "npx --yes tsx -e ${shellSingleQuote(code)} 2>&1 || node -e ${shellSingleQuote(code)}"
            else -> code
        }
        val effectiveLang = when (language) {
            "python" -> "python"
            "javascript" -> "js"
            else -> "bash"
        }

        // E2B Jupyter Code Interpreter endpoint (port 49999)
        val jupyterUrl = "https://49999-${sandbox.sandboxId}.${sandbox.domain}/execute"
        val jupyterPayload = JSONObject()
            .put("code", codeToRun)
            .put("language", effectiveLang)
            .toString()
        val reqBuilder = Request.Builder()
            .url(jupyterUrl)
            .addHeader("Content-Type", "application/json")
            .post(jupyterPayload.toRequestBody(JSON_MEDIA_TYPE))
        if (sandbox.accessToken.isNotBlank()) {
            reqBuilder.addHeader("X-Access-Token", sandbox.accessToken)
        }

        httpClient.newCall(reqBuilder.build()).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (res.code == 404 || res.code == 502) return null
            if (!res.isSuccessful) {
                throw IllegalStateException("E2B execute HTTP ${res.code}: ${raw.take(220)}")
            }
            val stdoutSb = StringBuilder()
            val stderrSb = StringBuilder()
            val files = mutableListOf<String>()
            var hasRuntimeErr = false

            // E2B code-interpreter streams newline-delimited JSON events
            raw.lines().map { it.trim() }.filter { it.startsWith("{") }.forEach { line ->
                val obj = runCatching { JSONObject(line) }.getOrNull() ?: return@forEach
                when (obj.optString("type").lowercase()) {
                    "stdout" -> stdoutSb.append(obj.optString("text"))
                    "stderr" -> stderrSb.append(obj.optString("text"))
                    "error" -> {
                        hasRuntimeErr = true
                        val name = obj.optString("name")
                        val value = obj.optString("value")
                        val tb = obj.optString("traceback")
                        stderrSb.appendLine(listOf(name, value, tb).filter { it.isNotBlank() }.joinToString(": "))
                    }
                    "result" -> {
                        val txt = obj.optString("text")
                        if (txt.isNotBlank()) stdoutSb.appendLine(txt)
                    }
                    else -> {
                        obj.optString("stdout").takeIf { it.isNotBlank() }?.let { stdoutSb.append(it) }
                        obj.optString("stderr").takeIf { it.isNotBlank() }?.let { stderrSb.append(it) }
                        val resultsArr = obj.optJSONArray("results") ?: JSONArray()
                        for (i in 0 until resultsArr.length()) {
                            val r = resultsArr.optJSONObject(i) ?: continue
                            r.optString("text").takeIf { it.isNotBlank() }?.let { stdoutSb.appendLine(it) }
                            if (r.has("png")) files.add("chart_${i + 1}.png")
                            if (r.has("svg")) files.add("diagram_${i + 1}.svg")
                        }
                    }
                }
            }
            if (stdoutSb.isEmpty() && stderrSb.isEmpty() && raw.trim().startsWith("{")) {
                val single = runCatching { JSONObject(raw.trim()) }.getOrNull()
                single?.optJSONObject("logs")?.let { logs ->
                    logs.optJSONArray("stdout")?.let { arr ->
                        for (i in 0 until arr.length()) stdoutSb.append(arr.optString(i))
                    }
                    logs.optJSONArray("stderr")?.let { arr ->
                        for (i in 0 until arr.length()) stderrSb.append(arr.optString(i))
                    }
                }
                single?.optJSONObject("error")?.let { errObj ->
                    hasRuntimeErr = true
                    stderrSb.appendLine("${errObj.optString("name")}: ${errObj.optString("value")}")
                }
            }

            return CodeExecutionResult(
                blockKey = blockKey,
                language = language,
                success = !hasRuntimeErr,
                runtimeLabel = "E2B Sandbox (${sandbox.sandboxId.take(8)})",
                stdout = stdoutSb.toString().trim(),
                stderr = stderrSb.toString().trim(),
                generatedFiles = files,
                durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            )
        }
    }

    private suspend fun runOnCompanionBridge(
        blockKey: String,
        language: String,
        code: String,
        bridgeUrl: String,
        startedAt: Long
    ): CodeExecutionResult? = withContext(Dispatchers.IO) {
        val shellCmd = when (language) {
            "python" -> "python3 - <<'FIRECHAT_EOF'\n$code\nFIRECHAT_EOF"
            "javascript" -> "node -e ${shellSingleQuote(code)}"
            "typescript" -> "npx --yes tsx -e ${shellSingleQuote(code)} 2>&1 || node -e ${shellSingleQuote(code)}"
            "bash" -> code
            "sql" -> "python3 -c \"import sqlite3,sys;conn=sqlite3.connect(':memory:');print('\\n'.join(str(r) for s in sys.stdin.read().split(';') if s.strip() for r in conn.execute(s).fetchall()))\" <<'FIRECHAT_EOF'\n$code\nFIRECHAT_EOF"
            else -> return@withContext null
        }
        return@withContext runCatching {
            val req = Request.Builder()
                .url("$bridgeUrl/exec")
                .addHeader("Content-Type", "application/json")
                .post(JSONObject().put("command", shellCmd).toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@use null
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                val exitCode = obj?.optInt("exitCode", 0) ?: 0
                val out = obj?.optString("stdout")?.ifBlank { obj.optString("output") } ?: raw
                val err = obj?.optString("stderr").orEmpty()
                CodeExecutionResult(
                    blockKey = blockKey,
                    language = language,
                    success = exitCode == 0 && err.isBlank(),
                    runtimeLabel = "Companion Bridge",
                    stdout = out.trim(),
                    stderr = err.trim(),
                    durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                )
            }
        }.getOrNull()
    }

    private fun normalizeLanguage(raw: String): String = when (raw.trim().lowercase()) {
        "py" -> "python"
        "js" -> "javascript"
        "ts" -> "typescript"
        "htm" -> "html"
        "sh", "shell" -> "bash"
        else -> raw.trim().lowercase()
    }

    private fun shellSingleQuote(text: String): String =
        "'" + text.replace("'", "'\"'\"'") + "'"

    private fun unquoteJsString(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t == "null" || t == "undefined" || t.isEmpty()) return ""
        return runCatching {
            JSONArray("[$t]").optString(0)
        }.getOrDefault(t.removeSurrounding("\""))
    }
}
