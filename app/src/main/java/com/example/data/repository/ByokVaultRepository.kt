package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.SecretRedactor
import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.ByokSettings
import com.example.data.model.ChatTierMode
import com.example.data.model.InteractiveArtifactPayload
import com.example.data.model.McpServerConfig
import com.example.data.model.ScheduledAutoTask
import com.example.data.model.SharedAdminConfig
import com.example.data.model.VoiceStudioSettings
import com.example.data.model.WorkspaceConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import java.net.URLEncoder
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.byokDataStore: DataStore<Preferences> by preferencesDataStore(name = "firechat_byok_vault")

class ByokVaultRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private object Keys {
        val GEMINI_API_KEY_ENC = stringPreferencesKey("gemini_api_key_enc")
        val SELECTED_GEMINI_MODEL = stringPreferencesKey("selected_gemini_model")
        val LEGACY_LLM_API_KEY_ENC = stringPreferencesKey("llm_api_key_enc")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val KEY_POOLS_ENC = stringPreferencesKey("provider_key_pools_enc")
        val PROVIDER_MODELS_JSON = stringPreferencesKey("provider_models_json")
        val MCP_SERVERS_ENC = stringPreferencesKey("mcp_servers_enc")
        val STUDIO_COINS = intPreferencesKey("studio_coins_balance")
        val EDITED_ORIGINALS_JSON = stringPreferencesKey("edited_originals_json")
        val CHAT_TIER_MODE = stringPreferencesKey("chat_tier_mode")
        val WORKSPACE_CONFIG_JSON = stringPreferencesKey("workspace_config_json")
        val SHARED_ADMIN_CONFIG_ENC = stringPreferencesKey("shared_admin_config_enc")
        val INTERACTIVE_ARTIFACTS_JSON = stringPreferencesKey("interactive_artifacts_json")
        val SCHEDULED_AUTO_TASKS_JSON = stringPreferencesKey("scheduled_auto_tasks_json")
        val VOICE_STUDIO_SETTINGS_JSON = stringPreferencesKey("voice_studio_settings_json")
    }

    val settingsFlow: Flow<ByokSettings> = context.byokDataStore.data.map { prefs ->
        val primaryEnc = prefs[Keys.GEMINI_API_KEY_ENC].orEmpty()
        val legacyEnc = prefs[Keys.LEGACY_LLM_API_KEY_ENC].orEmpty()
        val rawGeminiKey = decrypt(primaryEnc).ifBlank {
            decrypt(legacyEnc).takeIf { it.startsWith("AIza") || it.startsWith("AQ.") }.orEmpty()
        }
        val geminiModel = ByokSettings.sanitizeModelId(prefs[Keys.SELECTED_GEMINI_MODEL])
        val activeProvider = AiProvider.fromRaw(prefs[Keys.ACTIVE_PROVIDER])
            .let { if (it == AiProvider.GATEWAY) AiProvider.GEMINI else it }

        val decodedPools: Map<String, List<ApiKeyEntry>> = runCatching {
            val raw = decrypt(prefs[Keys.KEY_POOLS_ENC].orEmpty())
            if (raw.isBlank()) emptyMap()
            else json.decodeFromString<Map<String, List<ApiKeyEntry>>>(raw)
        }.getOrDefault(emptyMap())

        val poolMap = AiProvider.entries.associateWith { provider ->
            if (provider == AiProvider.GATEWAY) {
                emptyList()
            } else {
                val list = decodedPools[provider.name].orEmpty()
                if (provider == AiProvider.GEMINI && list.isEmpty() && rawGeminiKey.isNotBlank()) {
                    listOf(
                        ApiKeyEntry(
                            id = "gemini_primary",
                            label = "Primary Gemini Key",
                            apiKey = rawGeminiKey,
                            enabled = true
                        )
                    )
                } else {
                    list
                }
            }
        }

        val decodedModels: Map<String, String> = runCatching {
            val raw = prefs[Keys.PROVIDER_MODELS_JSON].orEmpty()
            if (raw.isBlank()) emptyMap()
            else json.decodeFromString<Map<String, String>>(raw)
        }.getOrDefault(emptyMap())

        val modelMap = AiProvider.entries.associateWith { provider ->
            val stored = decodedModels[provider.name]
            if (provider == AiProvider.GEMINI) {
                ByokSettings.sanitizeModelId(stored ?: geminiModel)
            } else {
                stored?.trim()?.takeIf { it.isNotEmpty() } ?: provider.defaultModel
            }
        }

        val mcpList: List<McpServerConfig> = runCatching {
            val raw = decrypt(prefs[Keys.MCP_SERVERS_ENC].orEmpty())
            if (raw.isBlank()) emptyList()
            else json.decodeFromString<List<McpServerConfig>>(raw)
        }.getOrDefault(emptyList())

        val effectiveGeminiKey = poolMap[AiProvider.GEMINI]
            ?.firstOrNull { it.enabled && it.apiKey.isNotBlank() }
            ?.apiKey
            ?: rawGeminiKey

        val coins = prefs[Keys.STUDIO_COINS] ?: ByokSettings.DEFAULT_STARTING_COINS
        val tierMode = ChatTierMode.fromRaw(prefs[Keys.CHAT_TIER_MODE])
        val sharedAdminConfig = runCatching {
            val raw = decrypt(prefs[Keys.SHARED_ADMIN_CONFIG_ENC].orEmpty())
            if (raw.isBlank()) SharedAdminConfig() else json.decodeFromString<SharedAdminConfig>(raw)
        }.getOrDefault(SharedAdminConfig())

        ByokSettings(
            geminiApiKey = effectiveGeminiKey,
            selectedGeminiModel = modelMap[AiProvider.GEMINI] ?: geminiModel,
            activeProvider = activeProvider,
            chatTierMode = tierMode,
            providerKeyPools = poolMap,
            providerSelectedModels = modelMap,
            mcpServers = mcpList,
            coinBalance = coins,
            sharedAdminConfig = sharedAdminConfig
        )
    }

    val editedOriginalsFlow: Flow<Map<String, String>> = context.byokDataStore.data.map { prefs ->
        runCatching {
            val raw = prefs[Keys.EDITED_ORIGINALS_JSON].orEmpty()
            if (raw.isBlank()) emptyMap() else json.decodeFromString<Map<String, String>>(raw)
        }.getOrDefault(emptyMap())
    }

    val workspaceConfigFlow: Flow<WorkspaceConfig> = context.byokDataStore.data.map { prefs ->
        runCatching {
            val raw = prefs[Keys.WORKSPACE_CONFIG_JSON].orEmpty()
            if (raw.isBlank()) WorkspaceConfig() else json.decodeFromString<WorkspaceConfig>(raw)
        }.getOrDefault(WorkspaceConfig())
    }

    suspend fun saveWorkspaceConfig(config: WorkspaceConfig) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.WORKSPACE_CONFIG_JSON] = json.encodeToString(config)
        }
    }

    suspend fun saveSharedAdminConfigLocal(config: SharedAdminConfig) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.SHARED_ADMIN_CONFIG_ENC] = encrypt(json.encodeToString(config))
        }
    }

    val interactiveArtifactsFlow: Flow<Map<String, InteractiveArtifactPayload>> = context.byokDataStore.data.map { prefs ->
        runCatching {
            val raw = prefs[Keys.INTERACTIVE_ARTIFACTS_JSON].orEmpty()
            if (raw.isBlank()) emptyMap()
            else json.decodeFromString<Map<String, InteractiveArtifactPayload>>(raw)
        }.getOrDefault(emptyMap())
    }

    suspend fun saveInteractiveArtifactState(payload: InteractiveArtifactPayload) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.INTERACTIVE_ARTIFACTS_JSON].orEmpty()
                if (raw.isBlank()) mutableMapOf()
                else json.decodeFromString<MutableMap<String, InteractiveArtifactPayload>>(raw)
            }.getOrDefault(mutableMapOf())
            current[payload.id] = payload.copy(updatedAtMs = System.currentTimeMillis())
            if (current.size > 40) {
                val oldestKey = current.entries.minByOrNull { it.value.updatedAtMs }?.key
                if (oldestKey != null) current.remove(oldestKey)
            }
            prefs[Keys.INTERACTIVE_ARTIFACTS_JSON] = json.encodeToString(current.toMap())
        }
    }

    suspend fun getInteractiveArtifactState(id: String): InteractiveArtifactPayload? {
        return interactiveArtifactsFlow.first()[id]
    }

    suspend fun clearAllInteractiveArtifacts() {
        context.byokDataStore.edit { prefs ->
            prefs.remove(Keys.INTERACTIVE_ARTIFACTS_JSON)
        }
    }

    val scheduledAutoTasksFlow: Flow<List<ScheduledAutoTask>> = context.byokDataStore.data.map { prefs ->
        runCatching {
            val raw = prefs[Keys.SCHEDULED_AUTO_TASKS_JSON].orEmpty()
            if (raw.isBlank()) emptyList()
            else json.decodeFromString<List<ScheduledAutoTask>>(raw)
        }.getOrDefault(emptyList())
    }

    suspend fun upsertAutoTask(task: ScheduledAutoTask) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.SCHEDULED_AUTO_TASKS_JSON].orEmpty()
                if (raw.isBlank()) mutableListOf() else json.decodeFromString<MutableList<ScheduledAutoTask>>(raw)
            }.getOrDefault(mutableListOf())
            val idx = current.indexOfFirst { it.id == task.id }
            if (idx >= 0) {
                current[idx] = task
            } else {
                current.add(0, task)
            }
            prefs[Keys.SCHEDULED_AUTO_TASKS_JSON] = json.encodeToString(current.take(25))
        }
    }

    suspend fun toggleAutoTask(taskId: String, enabled: Boolean) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.SCHEDULED_AUTO_TASKS_JSON].orEmpty()
                if (raw.isBlank()) mutableListOf() else json.decodeFromString<MutableList<ScheduledAutoTask>>(raw)
            }.getOrDefault(mutableListOf())
            val updated = current.map { if (it.id == taskId) it.copy(enabled = enabled) else it }
            prefs[Keys.SCHEDULED_AUTO_TASKS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteAutoTask(taskId: String) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.SCHEDULED_AUTO_TASKS_JSON].orEmpty()
                if (raw.isBlank()) mutableListOf() else json.decodeFromString<MutableList<ScheduledAutoTask>>(raw)
            }.getOrDefault(mutableListOf())
            prefs[Keys.SCHEDULED_AUTO_TASKS_JSON] = json.encodeToString(current.filterNot { it.id == taskId })
        }
    }

    suspend fun recordAutoTaskRun(taskId: String, runAtMs: Long, summary: String) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.SCHEDULED_AUTO_TASKS_JSON].orEmpty()
                if (raw.isBlank()) mutableListOf() else json.decodeFromString<MutableList<ScheduledAutoTask>>(raw)
            }.getOrDefault(mutableListOf())
            val updated = current.map {
                if (it.id == taskId) it.copy(lastRunAtMs = runAtMs, lastResultSummary = summary.take(220)) else it
            }
            prefs[Keys.SCHEDULED_AUTO_TASKS_JSON] = json.encodeToString(updated)
        }
    }

    val voiceStudioSettingsFlow: Flow<VoiceStudioSettings> = context.byokDataStore.data.map { prefs ->
        runCatching {
            val raw = prefs[Keys.VOICE_STUDIO_SETTINGS_JSON].orEmpty()
            if (raw.isBlank()) VoiceStudioSettings() else json.decodeFromString<VoiceStudioSettings>(raw)
        }.getOrDefault(VoiceStudioSettings())
    }

    suspend fun saveVoiceStudioSettings(settings: VoiceStudioSettings) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.VOICE_STUDIO_SETTINGS_JSON] = json.encodeToString(settings)
        }
    }

    suspend fun recordEditedImageOriginal(editedPath: String, originalPath: String) {
        context.byokDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[Keys.EDITED_ORIGINALS_JSON].orEmpty()
                if (raw.isBlank()) mutableMapOf() else json.decodeFromString<MutableMap<String, String>>(raw)
            }.getOrDefault(mutableMapOf())
            current[editedPath] = originalPath
            // Keep bounded to last 60 edits
            if (current.size > 60) {
                val firstKey = current.keys.firstOrNull()
                if (firstKey != null) current.remove(firstKey)
            }
            prefs[Keys.EDITED_ORIGINALS_JSON] = json.encodeToString(current.toMap())
        }
    }

    suspend fun migrateDeprecatedModelIfNeeded() {
        context.byokDataStore.edit { prefs ->
            val stored = prefs[Keys.SELECTED_GEMINI_MODEL]
            if (stored.isNullOrBlank() || ByokSettings.isDeprecatedModel(stored)) {
                prefs[Keys.SELECTED_GEMINI_MODEL] = ByokSettings.DEFAULT_GEMINI_MODEL
            }
            val modelsRaw = prefs[Keys.PROVIDER_MODELS_JSON]
            if (!modelsRaw.isNullOrBlank()) {
                val decoded = runCatching {
                    json.decodeFromString<MutableMap<String, String>>(modelsRaw)
                }.getOrNull()
                if (decoded != null) {
                    val gModel = decoded[AiProvider.GEMINI.name]
                    if (gModel == null || ByokSettings.isDeprecatedModel(gModel)) {
                        decoded[AiProvider.GEMINI.name] = ByokSettings.DEFAULT_GEMINI_MODEL
                        prefs[Keys.PROVIDER_MODELS_JSON] = json.encodeToString(decoded.toMap())
                    }
                }
            }
        }
    }

    suspend fun saveSettings(geminiApiKey: String, selectedGeminiModel: String) {
        val cleanKey = geminiApiKey.trim()
        val cleanModel = ByokSettings.sanitizeModelId(selectedGeminiModel)
        context.byokDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY_ENC] = encrypt(cleanKey)
            prefs[Keys.SELECTED_GEMINI_MODEL] = cleanModel

            val existingPools = decodePoolsFromPrefs(prefs).toMutableMap()
            val geminiPool = existingPools[AiProvider.GEMINI.name].orEmpty().toMutableList()
            if (cleanKey.isNotEmpty()) {
                val existingIdx = geminiPool.indexOfFirst { it.apiKey == cleanKey || it.id == "gemini_primary" }
                if (existingIdx >= 0) {
                    geminiPool[existingIdx] = geminiPool[existingIdx].copy(apiKey = cleanKey, enabled = true)
                } else {
                    geminiPool.add(
                        0,
                        ApiKeyEntry(
                            id = "gemini_primary",
                            label = "Primary Gemini Key",
                            apiKey = cleanKey,
                            enabled = true
                        )
                    )
                }
            }
            existingPools[AiProvider.GEMINI.name] = geminiPool
            prefs[Keys.KEY_POOLS_ENC] = encrypt(json.encodeToString(existingPools.toMap()))

            val existingModels = decodeModelsFromPrefs(prefs).toMutableMap()
            existingModels[AiProvider.GEMINI.name] = cleanModel
            prefs[Keys.PROVIDER_MODELS_JSON] = json.encodeToString(existingModels.toMap())
        }
    }

    suspend fun saveHubConfiguration(
        activeProvider: AiProvider,
        providerKeyPools: Map<AiProvider, List<ApiKeyEntry>>,
        providerSelectedModels: Map<AiProvider, String>
    ) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROVIDER] = activeProvider.name

            val serializedPools = providerKeyPools.entries.associate { (prov, list) ->
                prov.name to list.filter { it.apiKey.trim().isNotEmpty() }.map {
                    it.copy(apiKey = it.apiKey.trim(), label = it.label.trim().ifBlank { "${prov.displayName} Key" })
                }
            }
            prefs[Keys.KEY_POOLS_ENC] = encrypt(json.encodeToString(serializedPools))

            val serializedModels = providerSelectedModels.entries.associate { (prov, modelId) ->
                val clean = if (prov == AiProvider.GEMINI) ByokSettings.sanitizeModelId(modelId)
                else modelId.trim().ifBlank { prov.defaultModel }
                prov.name to clean
            }
            prefs[Keys.PROVIDER_MODELS_JSON] = json.encodeToString(serializedModels)

            val firstGemini = serializedPools[AiProvider.GEMINI.name]
                ?.firstOrNull { it.enabled }?.apiKey
                ?: serializedPools[AiProvider.GEMINI.name]?.firstOrNull()?.apiKey
                ?: ""
            prefs[Keys.GEMINI_API_KEY_ENC] = encrypt(firstGemini)
            prefs[Keys.SELECTED_GEMINI_MODEL] = serializedModels[AiProvider.GEMINI.name] ?: ByokSettings.DEFAULT_GEMINI_MODEL
        }
    }

    suspend fun selectActiveProviderAndModel(provider: AiProvider, modelId: String) {
        val cleanModel = if (provider == AiProvider.GEMINI) ByokSettings.sanitizeModelId(modelId)
        else modelId.trim().ifBlank { provider.defaultModel }
        context.byokDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROVIDER] = provider.name
            val models = decodeModelsFromPrefs(prefs).toMutableMap()
            models[provider.name] = cleanModel
            prefs[Keys.PROVIDER_MODELS_JSON] = json.encodeToString(models.toMap())
            if (provider == AiProvider.GEMINI) {
                prefs[Keys.SELECTED_GEMINI_MODEL] = cleanModel
            }
        }
    }

    suspend fun saveSelectedModel(selectedGeminiModel: String) {
        val cleanModel = ByokSettings.sanitizeModelId(selectedGeminiModel)
        context.byokDataStore.edit { prefs ->
            prefs[Keys.SELECTED_GEMINI_MODEL] = cleanModel
            val models = decodeModelsFromPrefs(prefs).toMutableMap()
            models[AiProvider.GEMINI.name] = cleanModel
            prefs[Keys.PROVIDER_MODELS_JSON] = json.encodeToString(models.toMap())
        }
    }

    suspend fun saveChatTierMode(mode: ChatTierMode) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.CHAT_TIER_MODE] = mode.name
        }
    }

    suspend fun saveMcpServers(servers: List<McpServerConfig>) {
        context.byokDataStore.edit { prefs ->
            prefs[Keys.MCP_SERVERS_ENC] = encrypt(json.encodeToString(servers))
        }
    }

    suspend fun deductCoins(amount: Int): Int {
        var remaining = ByokSettings.DEFAULT_STARTING_COINS
        context.byokDataStore.edit { prefs ->
            val current = prefs[Keys.STUDIO_COINS] ?: ByokSettings.DEFAULT_STARTING_COINS
            remaining = (current - amount).coerceAtLeast(0)
            prefs[Keys.STUDIO_COINS] = remaining
        }
        return remaining
    }

    suspend fun topUpCoins(amount: Int = 100): Int {
        var next = ByokSettings.DEFAULT_STARTING_COINS
        context.byokDataStore.edit { prefs ->
            val current = prefs[Keys.STUDIO_COINS] ?: ByokSettings.DEFAULT_STARTING_COINS
            next = (current + amount).coerceAtMost(9999)
            prefs[Keys.STUDIO_COINS] = next
        }
        return next
    }

    suspend fun refundCoins(amount: Int): Int {
        if (amount <= 0) return settingsFlow.first().coinBalance
        return topUpCoins(amount)
    }

    fun parseBulkKeysIntoPools(
        rawBulkText: String,
        defaultProvider: AiProvider,
        existingPools: Map<AiProvider, List<ApiKeyEntry>>
    ): Pair<Map<AiProvider, List<ApiKeyEntry>>, Int> {
        val tokens = rawBulkText
            .split('\n', '\r', ',', ';', ' ', '\t')
            .map { it.trim() }
            .filter { it.length >= 12 }
            .distinct()

        if (tokens.isEmpty()) return existingPools to 0

        val mutablePools = AiProvider.entries.associateWith { prov ->
            existingPools[prov].orEmpty().toMutableList()
        }.toMutableMap()

        var addedCount = 0
        for (token in tokens) {
            val detected = ByokSettings.detectProviderForKey(token) ?: defaultProvider
            val list = mutablePools.getOrPut(detected) { mutableListOf() }
            if (list.none { it.apiKey.trim() == token }) {
                list.add(
                    ApiKeyEntry(
                        id = UUID.randomUUID().toString().take(8),
                        label = "${detected.displayName} Key #${list.size + 1}",
                        apiKey = token,
                        enabled = true
                    )
                )
                addedCount++
            }
        }
        return mutablePools.mapValues { it.value.toList() } to addedCount
    }

    fun parseMcpJsonConfig(rawJson: String): Result<List<McpServerConfig>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Paste an mcpServers JSON config first."))
        }
        return try {
            val root = JSONObject(trimmed)
            val serversObj = root.optJSONObject("mcpServers") ?: root
            val parsed = mutableListOf<McpServerConfig>()
            val keys = serversObj.keys()
            while (keys.hasNext()) {
                val serverName = keys.next()
                val cfg = serversObj.optJSONObject(serverName) ?: continue
                val url = cfg.optString("url").ifBlank { cfg.optString("endpoint") }.ifBlank {
                    if (serverName.contains("apilayer", ignoreCase = true)) "https://mcp.apilayer.com/mcp" else ""
                }
                val command = cfg.optString("command")
                val envObj = cfg.optJSONObject("env")
                val headersObj = cfg.optJSONObject("headers")
                var token = ""
                var authHeader = "Authorization"

                if (headersObj != null) {
                    val hKeys = headersObj.keys()
                    while (hKeys.hasNext()) {
                        val hk = hKeys.next()
                        val hv = headersObj.optString(hk)
                        if (hv.isNotBlank()) {
                            authHeader = hk
                            token = hv.removePrefix("Bearer ").trim()
                            break
                        }
                    }
                }
                if (token.isBlank() && envObj != null) {
                    val eKeys = envObj.keys()
                    while (eKeys.hasNext()) {
                        val ek = eKeys.next()
                        val ev = envObj.optString(ek)
                        if (ev.isNotBlank()) {
                            token = ev
                            break
                        }
                    }
                }

                val isStdioOnly = command.isNotBlank() && url.isBlank()
                parsed.add(
                    McpServerConfig(
                        id = UUID.randomUUID().toString().take(8),
                        name = serverName,
                        url = url,
                        authHeader = authHeader,
                        token = token,
                        enabled = !isStdioOnly && url.isNotBlank(),
                        transport = if (isStdioOnly) "STDIO" else "HTTP",
                        warningNote = if (isStdioOnly) {
                            "Android cannot run local '$command' stdio processes. Add a hosted HTTP/SSE MCP endpoint URL to activate."
                        } else null
                    )
                )
            }
            if (parsed.isEmpty()) {
                Result.failure(IllegalArgumentException("No server entries found inside JSON."))
            } else {
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON format: ${e.localizedMessage}"))
        }
    }

    suspend fun testMcpEndpoint(server: McpServerConfig): Result<String> = withContext(Dispatchers.IO) {
        if (server.url.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    server.warningNote ?: "Missing HTTP/SSE MCP endpoint URL."
                )
            )
        }
        try {
            val initPayload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", 1)
                .put("method", "initialize")
                .put(
                    "params",
                    JSONObject()
                        .put("protocolVersion", "2024-11-05")
                        .put("capabilities", JSONObject())
                        .put("clientInfo", JSONObject().put("name", "Firechat ai").put("version", "1.0"))
                )
                .toString()

            val builder = Request.Builder()
                .url(server.url.trim())
                .addHeader("Accept", "application/json, text/event-stream")
                .post(initPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (server.token.isNotBlank()) {
                val headerVal = if (server.authHeader.equals("Authorization", ignoreCase = true) &&
                    !server.token.startsWith("Bearer ", ignoreCase = true)
                ) {
                    "Bearer ${server.token.trim()}"
                } else {
                    server.token.trim()
                }
                builder.addHeader(server.authHeader.ifBlank { "Authorization" }, headerVal)
            }

            httpClient.newCall(builder.build()).execute().use { res ->
                if (res.isSuccessful || res.code == 405) {
                    Result.success("MCP Connector reachable (HTTP ${res.code})")
                } else {
                    Result.failure(IllegalStateException("MCP server returned HTTP ${res.code}"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("MCP check failed: ${e.localizedMessage}"))
        }
    }

    suspend fun testProviderApiKey(
        provider: AiProvider,
        apiKey: String,
        customBaseUrl: String? = null,
        testCapability: String = "DEFAULT",
        selectedModel: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a ${provider.displayName} API key first."))
        }
        val cap = testCapability.uppercase()
        val effectiveBase = customBaseUrl
            ?.trim()
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.trimEnd('/')
            ?: provider.baseUrl.trimEnd('/')
        try {
            com.example.data.model.ByokSettings.validateKeyProviderCompatibility(
                provider = provider,
                rawKey = key,
                effectiveEndpoint = effectiveBase
            )?.let { mismatchReason ->
                return@withContext Result.failure(IllegalStateException(mismatchReason))
            }

            val isGeminiCompatible = (
                provider == AiProvider.GEMINI ||
                    provider == AiProvider.GEMINI_NANO_BANANA ||
                    provider == AiProvider.GEMINI_AGENT ||
                    provider == AiProvider.GEMINI_OMNI_FLASH ||
                    (provider == AiProvider.NANO_BANANA && com.example.data.model.ByokSettings.isGeminiCompatibleKey(key))
                )
            val resolvedApinexBase = if (provider == AiProvider.APINEX) {
                normalizeApinexV1Base(effectiveBase)
            } else effectiveBase

            if (cap == "IMAGE") {
                if (isGeminiCompatible) {
                    val geminiBase = customBaseUrl
                        ?.trim()
                        ?.takeIf { it.startsWith("http", ignoreCase = true) }
                        ?.trimEnd('/')
                        ?: AiProvider.GEMINI.baseUrl
                    val (listCode, discovered, listErrDetail) = discoverSortedGeminiImageModelsWithDetail(geminiBase, key)
                    if (listCode in listOf(401, 403)) {
                        return@withContext Result.failure(
                            IllegalStateException("HTTP $listCode Unauthorized — ${provider.displayName}: ${listErrDetail.ifBlank { "rejected API key" }}")
                        )
                    }
                    if (listCode == 429) {
                        return@withContext Result.failure(
                            IllegalStateException("HTTP 429 Quota Limited — ${provider.displayName}: ${listErrDetail.ifBlank { "Free tier / daily quota limit reached" }}")
                        )
                    }
                    val (nanoGenerateModels, imagenModels) = discovered
                    var lastErrCode = listCode
                    var lastErrMsg = listErrDetail.ifBlank { "No real image output returned" }
                    val quota429Details = mutableListOf<String>()

                    // 1. Try canonical Nano Banana models via Gemini Interactions API (/v1beta/interactions + Api-Revision), respecting live selectedModel first
                    val interactionsCandidates = buildList {
                        val preferred = selectedModel?.trim().orEmpty()
                        if (preferred.isNotBlank() && ("nano-banana" in preferred.lowercase() || "image" in preferred.lowercase() || "gemini" in preferred.lowercase())) {
                            add(preferred)
                        }
                        add("gemini-nano-banana-3")
                        add("gemini-nano-banana-2.1")
                        add("gemini-3.1-flash-lite-image")
                        add("gemini-3.1-flash-image")
                        add("gemini-3-pro-image")
                        add("gemini-2.5-flash-image")
                    }.distinct()
                    for (modelId in interactionsCandidates) {
                        val interactionsPayload = JSONObject()
                            .put("model", modelId)
                            .put("input", "minimalist red circle icon on dark slate background")
                            .put(
                                "response_format",
                                JSONObject()
                                    .put("type", "image")
                                    .put("aspect_ratio", "1:1")
                                    .put("image_size", "1K")
                            )
                            .toString()
                        val intReq = Request.Builder()
                            .url("$geminiBase/interactions")
                            .addHeader("x-goog-api-key", key)
                            .addHeader("Api-Revision", GEMINI_INTERACTIONS_API_REVISION)
                            .post(interactionsPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                        httpClient.newCall(intReq).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            lastErrCode = res.code
                            if (!res.isSuccessful) {
                                lastErrMsg = sanitizeProbeError(res.code, raw)
                                if (res.code in listOf(401, 403)) {
                                    return@withContext Result.failure(
                                        IllegalStateException("HTTP ${res.code} Unauthorized — ${provider.displayName}: $lastErrMsg")
                                    )
                                }
                                if (res.code == 429) {
                                    quota429Details.add("$modelId: $lastErrMsg")
                                    // If user explicitly chose this model, report exact 429 right away unless another model shouldn't mask it
                                    return@withContext Result.failure(
                                        IllegalStateException("HTTP 429 Quota Limited ($modelId): $lastErrMsg — switch Nano Banana model or use OpenRouter / Kie AI failover.")
                                    )
                                }
                                return@use
                            }
                            val dims = extractGeminiInlineImageDimensions(raw)
                            if (dims != null) {
                                return@withContext Result.success("Image Ready ($modelId · Interactions · ${dims.first}x${dims.second})")
                            }
                        }
                    }

                    // 2. Try ONLY ListModels-verified generateContent image models (no guessed -preview IDs)
                    val probePayload = JSONObject()
                        .put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", "minimalist red circle icon on dark slate background"))
                                )
                            )
                        )
                        .put(
                            "generationConfig",
                            JSONObject().put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                        )
                        .toString()

                    for (modelId in nanoGenerateModels.take(4)) {
                        val genReq = Request.Builder()
                            .url("$geminiBase/models/$modelId:generateContent")
                            .addHeader("x-goog-api-key", key)
                            .post(probePayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                        httpClient.newCall(genReq).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            lastErrCode = res.code
                            if (!res.isSuccessful) {
                                lastErrMsg = sanitizeProbeError(res.code, raw)
                                if (res.code in listOf(401, 403)) {
                                    return@withContext Result.failure(
                                        IllegalStateException("HTTP ${res.code} Unauthorized — ${provider.displayName}: $lastErrMsg")
                                    )
                                }
                                return@use
                            }
                            val dims = extractGeminiInlineImageDimensions(raw)
                            if (dims != null) {
                                return@withContext Result.success("Image Ready ($modelId · ${dims.first}x${dims.second})")
                            }
                            lastErrMsg = "Model $modelId returned text/empty payload instead of real image bytes"
                        }
                    }

                    for (imagenId in imagenModels.take(2)) {
                        val predPayload = JSONObject()
                            .put("instances", JSONArray().put(JSONObject().put("prompt", "minimalist red circle icon")))
                            .put("parameters", JSONObject().put("sampleCount", 1).put("aspectRatio", "1:1"))
                            .toString()
                        val predReq = Request.Builder()
                            .url("$geminiBase/models/$imagenId:predict")
                            .addHeader("x-goog-api-key", key)
                            .post(predPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                        httpClient.newCall(predReq).execute().use { res ->
                            val raw = res.body?.string().orEmpty()
                            lastErrCode = res.code
                            if (res.isSuccessful) {
                                val b64 = runCatching {
                                    JSONObject(raw).optJSONArray("predictions")?.optJSONObject(0)?.optString("bytesBase64Encoded")
                                }.getOrNull().orEmpty()
                                val bmp = decodeAndVerifyBitmapBase64(b64)
                                if (bmp != null) {
                                    return@withContext Result.success("Image Ready ($imagenId · ${bmp.width}x${bmp.height})")
                                }
                                lastErrMsg = "Imagen $imagenId returned empty image bytes"
                            } else {
                                lastErrMsg = sanitizeProbeError(res.code, raw)
                            }
                        }
                    }

                    return@withContext Result.failure(
                        IllegalStateException("Image test failed (HTTP $lastErrCode): $lastErrMsg")
                    )
                }

                return@withContext verifyNonGeminiImageProvider(
                    provider = provider,
                    apiKey = key,
                    effectiveBase = effectiveBase,
                    selectedModel = selectedModel
                )
            }

            if (cap == "VIDEO") {
                if (provider == AiProvider.KIE_AI) {
                    return@withContext testKieAiProvider(
                        apiKey = key,
                        effectiveBase = effectiveBase,
                        capability = "VIDEO",
                        selectedModel = selectedModel
                    )
                }
                if (provider == AiProvider.GEMINI_OMNI_FLASH) {
                    return@withContext testGeminiOmniFlashVideo(
                        apiKey = key,
                        effectiveBase = effectiveBase
                    )
                }
                if (isGeminiCompatible) {
                    val geminiBase = customBaseUrl
                        ?.trim()
                        ?.takeIf { it.startsWith("http", ignoreCase = true) }
                        ?.trimEnd('/')
                        ?: AiProvider.GEMINI.baseUrl
                    val modelsReq = Request.Builder()
                        .url("$geminiBase/models?pageSize=100")
                        .addHeader("x-goog-api-key", key)
                        .get()
                        .build()
                    httpClient.newCall(modelsReq).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        if (res.code in listOf(401, 403)) {
                            return@withContext Result.failure(IllegalStateException("HTTP ${res.code} Unauthorized — Veo probe rejected key"))
                        }
                        if (res.code == 429) {
                            return@withContext Result.failure(IllegalStateException("429 Quota Limited on Veo probe"))
                        }
                        if (res.isSuccessful) {
                            val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
                            val veoIds = (0 until arr.length()).mapNotNull { idx ->
                                arr.optJSONObject(idx)?.optString("name")?.removePrefix("models/")
                            }.filter { "veo" in it.lowercase() }
                            if (veoIds.isNotEmpty()) {
                                return@withContext Result.success("Video Ready (${veoIds.first()})")
                            }
                        }
                        // Direct predictLongRunning probe on veo-3.0-generate-preview
                        val veoReq = Request.Builder()
                            .url("$geminiBase/models/veo-3.0-generate-preview:predictLongRunning")
                            .addHeader("x-goog-api-key", key)
                            .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                        httpClient.newCall(veoReq).execute().use { vRes ->
                            val vBody = vRes.body?.string().orEmpty()
                            return@withContext when {
                                vRes.code in listOf(401, 403) ->
                                    Result.failure(IllegalStateException("HTTP ${vRes.code} Unauthorized — Veo probe failed"))
                                vRes.code == 429 ->
                                    Result.failure(IllegalStateException("429 Veo Quota Limited (will failover)"))
                                vRes.code == 404 ->
                                    Result.failure(IllegalStateException("404 No Veo model active on this Gemini key (use Fal/PiAPI)"))
                                vRes.code in 200..299 ->
                                    Result.success("Video Ready (Veo HTTP ${vRes.code})")
                                else ->
                                    Result.failure(IllegalStateException("Veo HTTP ${vRes.code}: ${sanitizeProbeError(vRes.code, vBody)}"))
                            }
                        }
                    }
                }

                val vidReq = when (provider) {
                    AiProvider.FAL_AI -> {
                        val falQueueBase = effectiveBase.replace("://fal.run", "://queue.fal.run")
                        Request.Builder()
                            .url("$falQueueBase/fal-ai/minimax/video-01")
                            .addHeader("Authorization", "Key $key")
                            .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProvider.PIAPI_MINIMAX -> {
                        val taskUrl = if (effectiveBase.endsWith("/task", ignoreCase = true)) effectiveBase else "$effectiveBase/task"
                        val p = JSONObject().put("model", "Qubico/minimax-h3").put("task_type", "video_generation").toString()
                        Request.Builder()
                            .url(taskUrl)
                            .addHeader("X-API-KEY", key)
                            .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProvider.KLING -> {
                        val token = if ("|" in key) key.substringAfter("|").trim() else key
                        Request.Builder()
                            .url("$effectiveBase/videos/text2video?pageNum=1&pageSize=1")
                            .addHeader("Authorization", "Bearer $token")
                            .get()
                            .build()
                    }
                    AiProvider.RUNWAY -> {
                        Request.Builder()
                            .url("$effectiveBase/image_to_video")
                            .addHeader("Authorization", "Bearer $key")
                            .addHeader("X-Runway-Version", "2024-11-06")
                            .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProvider.SEEDREAM_ARK -> {
                        val p = JSONObject().put("model", "doubao-seedance-1-0-pro-250528").toString()
                        Request.Builder()
                            .url("$effectiveBase/contents/generations/tasks")
                            .addHeader("Authorization", "Bearer $key")
                            .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProvider.ATLASCLOUD -> {
                        val p = JSONObject().put("model", "alibaba/wan-2.1/t2v-720p").toString()
                        Request.Builder()
                            .url("$effectiveBase/model/prediction")
                            .addHeader("Authorization", "Bearer $key")
                            .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProvider.FREEMODEL_VIDEO -> {
                        Request.Builder()
                            .url("$effectiveBase/videos/models")
                            .addHeader("Authorization", "Bearer $key")
                            .get()
                            .build()
                    }
                    else -> {
                        Request.Builder()
                            .url("$effectiveBase/models")
                            .addHeader("Authorization", "Bearer $key")
                            .get()
                            .build()
                    }
                }
                if (provider == AiProvider.FREEMODEL_VIDEO) {
                    httpClient.newCall(vidReq).execute().use { firstRes ->
                        val firstBody = firstRes.body?.string().orEmpty()
                        if (firstRes.code != 404) {
                            val code = firstRes.code
                            val authFailed = code in listOf(401, 403) ||
                                firstBody.contains("unauthorized", ignoreCase = true) ||
                                firstBody.contains("invalid api key", ignoreCase = true)
                            val insufficient = code == 402 ||
                                firstBody.contains("insufficient balance", ignoreCase = true) ||
                                firstBody.contains("insufficient credit", ignoreCase = true)
                            return@withContext when {
                                authFailed -> Result.failure(IllegalStateException("HTTP $code Unauthorized — FreeModel Video rejected key"))
                                insufficient -> Result.failure(IllegalStateException("402 Insufficient Balance — FreeModel Video"))
                                code == 429 -> Result.failure(IllegalStateException("429 Rate Limited — FreeModel Video"))
                                code in 200..299 -> Result.success("Video Ready (FreeModel HTTP $code)")
                                else -> Result.failure(IllegalStateException("Video probe HTTP $code: ${sanitizeProbeError(code, firstBody)}"))
                            }
                        }
                    }
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { fbRes ->
                        val fbBody = fbRes.body?.string().orEmpty()
                        return@withContext when {
                            fbRes.code in listOf(401, 403) -> Result.failure(IllegalStateException("HTTP ${fbRes.code} Unauthorized — FreeModel Video rejected key"))
                            fbRes.code == 402 -> Result.failure(IllegalStateException("402 Insufficient Balance — FreeModel Video"))
                            fbRes.code == 429 -> Result.failure(IllegalStateException("429 Rate Limited — FreeModel Video"))
                            fbRes.isSuccessful -> Result.success("Video Ready (FreeModel HTTP ${fbRes.code})")
                            else -> Result.failure(IllegalStateException("Video probe HTTP ${fbRes.code}: ${sanitizeProbeError(fbRes.code, fbBody)}"))
                        }
                    }
                }
                httpClient.newCall(vidReq).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    val code = res.code
                    val authFailed = code in listOf(401, 403) ||
                        body.contains("unauthorized", ignoreCase = true) ||
                        body.contains("invalid api key", ignoreCase = true) ||
                        body.contains("failed to get api key", ignoreCase = true)
                    val insufficient = code == 402 ||
                        body.contains("insufficient balance", ignoreCase = true) ||
                        body.contains("insufficient credit", ignoreCase = true) ||
                        body.contains("insufficient_quota", ignoreCase = true)
                    return@withContext when {
                        authFailed -> Result.failure(IllegalStateException("HTTP $code Unauthorized — ${provider.displayName} video probe rejected key"))
                        insufficient -> Result.failure(IllegalStateException("402 Insufficient Balance — ${provider.displayName} (will failover)"))
                        code == 429 -> Result.failure(IllegalStateException("429 Rate Limited — ${provider.displayName} (will failover)"))
                        code in 200..299 ->
                            Result.success("Video Ready (HTTP $code)")
                        else -> Result.failure(IllegalStateException("Video probe HTTP $code: ${sanitizeProbeError(code, body)}"))
                    }
                }
            }

            if (isGeminiCompatible && cap !in listOf("IMAGE", "VIDEO")) {
                val geminiBase = customBaseUrl
                    ?.trim()
                    ?.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?.trimEnd('/')
                    ?: AiProvider.GEMINI.baseUrl
                val probeCandidates = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3-flash-preview")
                val payload = JSONObject()
                    .put(
                        "contents",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                        )
                    )
                    .put("generationConfig", JSONObject().put("maxOutputTokens", 8))
                    .toString()

                var lastFailureCode = 0
                var lastFailureMsg = ""
                var gotQuota = false
                for (probeModel in probeCandidates) {
                    val chatReq = Request.Builder()
                        .url("$geminiBase/models/$probeModel:generateContent")
                        .addHeader("x-goog-api-key", key)
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(chatReq).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        val code = res.code
                        if (res.isSuccessful) {
                            return@withContext Result.success("Live Chat & Search Grounding Ready · $probeModel (HTTP $code)")
                        }
                        if (code in listOf(401, 403)) {
                            return@withContext Result.failure(
                                IllegalStateException("HTTP $code Unauthorized — ${provider.displayName} rejected key")
                            )
                        }
                        if (code == 402 || body.contains("insufficient balance", ignoreCase = true)) {
                            return@withContext Result.failure(
                                IllegalStateException("402 Insufficient Balance — ${provider.displayName} (failover ready)")
                            )
                        }
                        if (code == 429) {
                            gotQuota = true
                        }
                        lastFailureCode = code
                        lastFailureMsg = sanitizeProbeError(code, body)
                    }
                }
                return@withContext if (gotQuota) {
                    Result.failure(IllegalStateException("429 Quota Busy — key valid, daily/rate limit reached (failover ready)"))
                } else {
                    Result.failure(IllegalStateException("HTTP $lastFailureCode: $lastFailureMsg"))
                }
            }

            if (provider == AiProvider.GEMINI_AGENT && cap !in listOf("IMAGE", "VIDEO")) {
                return@withContext testGeminiAgentProvider(
                    apiKey = key,
                    effectiveBase = effectiveBase,
                    agentId = selectedModel?.takeIf { it.isNotBlank() } ?: AiProvider.GEMINI_AGENT.defaultModel
                )
            }

            if (provider == AiProvider.KIE_AI) {
                return@withContext testKieAiProvider(
                    apiKey = key,
                    effectiveBase = effectiveBase,
                    capability = if (cap == "IMAGE") "IMAGE" else "VIDEO",
                    selectedModel = selectedModel
                )
            }

            if (provider == AiProvider.GEMINI_OMNI_FLASH) {
                return@withContext testGeminiOmniFlashVideo(
                    apiKey = key,
                    effectiveBase = effectiveBase
                )
            }

            if (provider == AiProvider.CLOUDFLARE && cap !in listOf("IMAGE", "VIDEO")) {
                val (cfBase, cfToken) = resolveCloudflareEndpointAndToken(key, customBaseUrl)
                val probeModels = listOfNotNull(
                    selectedModel?.trim()?.takeIf { it.isNotBlank() }
                ).plus(AiProvider.CLOUDFLARE.presetModels).distinct().take(2)
                var lastCode = 0
                var lastBody = ""
                for (probeModel in probeModels) {
                    val chatPayload = JSONObject()
                        .put("model", probeModel)
                        .put("max_tokens", 8)
                        .put(
                            "messages",
                            JSONArray().put(
                                JSONObject().put("role", "user").put("content", "Reply OK")
                            )
                        )
                        .toString()
                    val chatReq = Request.Builder()
                        .url("$cfBase/chat/completions")
                        .addHeader("Authorization", "Bearer $cfToken")
                        .post(chatPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(chatReq).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        val code = res.code
                        lastCode = code
                        lastBody = body
                        if (res.isSuccessful) {
                            return@withContext Result.success("Live Chat Ready · $probeModel (HTTP $code)")
                        }
                        if (code in listOf(401, 403)) {
                            return@withContext Result.failure(
                                IllegalStateException("$code Unauthorized — Cloudflare AI rejected token")
                            )
                        }
                        if (code == 429) {
                            return@withContext Result.failure(
                                IllegalStateException("429 Rate Limited — Cloudflare AI (failover ready)")
                            )
                        }
                        if (code !in listOf(404, 405, 500, 502, 503, 504)) {
                            return@withContext Result.failure(IllegalStateException("HTTP $code: ${sanitizeProbeError(code, body)}"))
                        }
                    }
                }
                return@withContext Result.failure(IllegalStateException("HTTP $lastCode: ${sanitizeProbeError(lastCode, lastBody)}"))
            }

            val isStandardOpenAiChatProbe = provider in listOf(
                AiProvider.OPENROUTER,
                AiProvider.GROQ,
                AiProvider.OPENAI,
                AiProvider.DEEPSEEK,
                AiProvider.GROK,
                AiProvider.KILO,
                AiProvider.Z_AI,
                AiProvider.KIMI,
                AiProvider.FREEMODEL
            ) && cap !in listOf("IMAGE", "VIDEO")

            if (isStandardOpenAiChatProbe) {
                val probeModels = listOfNotNull(
                    selectedModel?.trim()?.takeIf { it.isNotBlank() }
                ).plus(provider.presetModels.take(2).ifEmpty { listOf(provider.defaultModel) }).distinct()
                var lastCode = 0
                var lastBody = ""
                for (probeModel in probeModels) {
                    val isAstra = ByokSettings.isExperientialAstraModel(probeModel)
                    val targetBase = if (isAstra) ByokSettings.EXPERIENTIAL_LABS_V1_BASE else effectiveBase
                    val targetToken = if (isAstra) {
                        ByokSettings.builtinExplabsKeyOrNull()
                            ?: return@withContext Result.failure(
                                IllegalStateException("EXPLABS_API_KEY is missing in Secrets/environment for gpt-6.3-astra.")
                            )
                    } else key
                    val chatPayload = JSONObject()
                        .put("model", if (isAstra) ByokSettings.EXPERIENTIAL_ASTRA_MODEL else probeModel)
                        .put("max_tokens", 8)
                        .put(
                            "messages",
                            JSONArray().put(
                                JSONObject().put("role", "user").put("content", "Reply OK")
                            )
                        )
                        .toString()
                    val chatReqBuilder = Request.Builder()
                        .url("$targetBase/chat/completions")
                        .addHeader("Authorization", "Bearer $targetToken")
                        .post(chatPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    if (provider == AiProvider.OPENROUTER && !isAstra) {
                        chatReqBuilder.addHeader("HTTP-Referer", "https://firechat.ai")
                        chatReqBuilder.addHeader("X-Title", "Firechat ai")
                    }
                    httpClient.newCall(chatReqBuilder.build()).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        val code = res.code
                        lastCode = code
                        lastBody = body
                        if (res.isSuccessful) {
                            return@withContext Result.success("Live Chat Ready · $probeModel (HTTP $code)")
                        }
                        if (code in listOf(401, 403)) {
                            return@withContext Result.failure(
                                IllegalStateException("$code Unauthorized — ${provider.displayName} rejected key")
                            )
                        }
                        if (code == 402 || body.contains("insufficient balance", ignoreCase = true) ||
                            body.contains("insufficient_quota", ignoreCase = true) ||
                            body.contains("more credits", ignoreCase = true)
                        ) {
                            return@withContext Result.failure(
                                IllegalStateException("402 Insufficient Balance — ${provider.displayName} (failover ready)")
                            )
                        }
                        if (code == 429) {
                            return@withContext Result.failure(
                                IllegalStateException("429 Rate Limited — ${provider.displayName} (failover ready)")
                            )
                        }
                        if (code !in listOf(404, 500, 502, 503, 504)) {
                            return@withContext Result.failure(IllegalStateException("HTTP $code: ${sanitizeProbeError(code, body)}"))
                        }
                    }
                }
                val failPrefix = if (lastCode == 503) "503 Service Unavailable (failover ready)" else "HTTP $lastCode"
                return@withContext Result.failure(IllegalStateException("$failPrefix: ${sanitizeProbeError(lastCode, lastBody)}"))
            }

            val req = when {
                isGeminiCompatible -> {
                    val geminiBase = customBaseUrl
                        ?.trim()
                        ?.takeIf { it.startsWith("http", ignoreCase = true) }
                        ?.trimEnd('/')
                        ?: AiProvider.GEMINI.baseUrl
                    Request.Builder()
                        .url("$geminiBase/models")
                        .addHeader("x-goog-api-key", key)
                        .get()
                        .build()
                }
                provider == AiProvider.ANTHROPIC -> {
                    val payload = JSONObject()
                        .put("model", AiProvider.ANTHROPIC.defaultModel)
                        .put("max_tokens", 1)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "hi")))
                        .toString()
                    Request.Builder()
                        .url("$effectiveBase/messages")
                        .addHeader("x-api-key", key)
                        .addHeader("anthropic-version", "2023-06-01")
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.APINEX -> {
                    Request.Builder()
                        .url("$resolvedApinexBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                provider == AiProvider.CLOUDFLARE -> {
                    val (cfBase, cfToken) = resolveCloudflareEndpointAndToken(key, customBaseUrl)
                    val chatPayload = JSONObject()
                        .put("model", AiProvider.CLOUDFLARE.defaultModel)
                        .put("max_tokens", 8)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
                        .toString()
                    Request.Builder()
                        .url("$cfBase/chat/completions")
                        .addHeader("Authorization", "Bearer $cfToken")
                        .post(chatPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.MINIMAX_MUSIC -> {
                    Request.Builder()
                        .url("$effectiveBase/music_generation")
                        .addHeader("Authorization", "Bearer $key")
                        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.PIAPI_MINIMAX -> {
                    val taskUrl = if (effectiveBase.endsWith("/task", ignoreCase = true)) effectiveBase else "$effectiveBase/task"
                    Request.Builder()
                        .url(taskUrl)
                        .addHeader("X-API-KEY", key)
                        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.PEXELS -> {
                    Request.Builder()
                        .url("$effectiveBase/search?query=nature&per_page=1")
                        .addHeader("Authorization", key)
                        .get()
                        .build()
                }
                provider == AiProvider.PIXABAY -> {
                    val encKey = URLEncoder.encode(key, "UTF-8")
                    Request.Builder()
                        .url("$effectiveBase/?key=$encKey&q=nature&per_page=3")
                        .get()
                        .build()
                }
                provider == AiProvider.OPENROUTER -> {
                    Request.Builder()
                        .url("$effectiveBase/auth/key")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                provider == AiProvider.NANO_BANANA -> {
                    Request.Builder()
                        .url("$effectiveBase/nanobanana/generate")
                        .addHeader("Authorization", "Bearer $key")
                        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.ATLASCLOUD -> {
                    Request.Builder()
                        .url("$effectiveBase/model/prediction/healthcheck")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                provider == AiProvider.ELEVENLABS -> {
                    Request.Builder()
                        .url("$effectiveBase/user")
                        .addHeader("xi-api-key", key)
                        .get()
                        .build()
                }
                provider == AiProvider.SEARCH_API -> {
                    val isSerper = effectiveBase.contains("serper", ignoreCase = true) ||
                        (!key.startsWith("tvly-") && key.length in 30..48 && customBaseUrl.isNullOrBlank())
                    if (isSerper && effectiveBase.contains("serper", ignoreCase = true)) {
                        val payload = JSONObject().put("q", "test").put("num", 1).toString()
                        Request.Builder()
                            .url("${effectiveBase.trimEnd('/')}/search")
                            .addHeader("X-API-KEY", key)
                            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    } else {
                        val payload = JSONObject()
                            .put("api_key", key)
                            .put("query", "test")
                            .put("max_results", 1)
                            .toString()
                        Request.Builder()
                            .url("$effectiveBase/search")
                            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                }
                provider == AiProvider.SUPABASE -> {
                    val parts = key.split("|", limit = 2)
                    val supaUrl = parts.getOrNull(0)?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                        ?: effectiveBase
                    val supaKey = parts.getOrNull(1)?.trim().orEmpty().ifBlank { key }
                    Request.Builder()
                        .url("$supaUrl/rest/v1/")
                        .addHeader("apikey", supaKey)
                        .addHeader("Authorization", "Bearer $supaKey")
                        .get()
                        .build()
                }
                provider == AiProvider.FAL_AI -> {
                    val probePayload = JSONObject().put("prompt", "test").toString()
                    Request.Builder()
                        .url("$effectiveBase/fal-ai/flux/dev")
                        .addHeader("Authorization", "Key $key")
                        .post(probePayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                provider == AiProvider.RUNWAY -> {
                    Request.Builder()
                        .url("$effectiveBase/organization")
                        .addHeader("Authorization", "Bearer $key")
                        .addHeader("X-Runway-Version", "2024-11-06")
                        .get()
                        .build()
                }
                provider == AiProvider.KLING -> {
                    val token = if ("|" in key) key.substringAfter("|").trim() else key
                    Request.Builder()
                        .url("$effectiveBase/videos/text2video?pageNum=1&pageSize=1")
                        .addHeader("Authorization", "Bearer $token")
                        .get()
                        .build()
                }
                provider == AiProvider.FIRECRAWL -> {
                    Request.Builder()
                        .url("$effectiveBase/team/credit-usage")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                provider == AiProvider.E2B -> {
                    Request.Builder()
                        .url("$effectiveBase/sandboxes")
                        .addHeader("X-API-Key", key)
                        .get()
                        .build()
                }
                provider == AiProvider.VERCEL -> {
                    Request.Builder()
                        .url("$effectiveBase/v2/user")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                provider == AiProvider.FREEMODEL_VIDEO -> {
                    Request.Builder()
                        .url("$effectiveBase/videos/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                else -> {
                    Request.Builder()
                        .url("$effectiveBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
            }

            fun evaluateProbeResponse(code: Int, body: String): Result<String> {
                val minimaxRejected = provider == AiProvider.MINIMAX_MUSIC && (
                    body.contains("\"status_code\":1004", ignoreCase = true) ||
                        body.contains("login fail", ignoreCase = true) ||
                        body.contains("unauthorized", ignoreCase = true)
                    )
                val piapiRejected = provider == AiProvider.PIAPI_MINIMAX && (
                    code == 401 || code == 403 ||
                        body.contains("invalid api key", ignoreCase = true) ||
                        body.contains("unauthorized", ignoreCase = true) ||
                        body.contains("failed to get api key", ignoreCase = true)
                    )
                val nanoRejected = provider == AiProvider.NANO_BANANA && !isGeminiCompatible && (
                    code == 401 || code == 403 ||
                        body.contains("unauthorized", ignoreCase = true) ||
                        body.contains("invalid", ignoreCase = true) && body.contains("key", ignoreCase = true)
                    )
                val minimaxParamsOnly = provider == AiProvider.MINIMAX_MUSIC &&
                    !minimaxRejected &&
                    code == 422 &&
                    !body.contains("invalid", ignoreCase = true)
                val piapiParamsOnly = provider == AiProvider.PIAPI_MINIMAX &&
                    !piapiRejected &&
                    code == 422 &&
                    !body.contains("invalid", ignoreCase = true)
                val nanoParamsOnly = provider == AiProvider.NANO_BANANA &&
                    !isGeminiCompatible &&
                    !nanoRejected &&
                    code == 422 &&
                    !body.contains("invalid", ignoreCase = true)
                val seedreamParamsOnly = provider == AiProvider.SEEDREAM_ARK &&
                    code == 422 &&
                    !body.contains("AuthenticationError", ignoreCase = true) &&
                    !body.contains("Unauthorized", ignoreCase = true) &&
                    !body.contains("invalid", ignoreCase = true)
                val falParamsOnly = provider == AiProvider.FAL_AI &&
                    code == 422 &&
                    !body.contains("unauthorized", ignoreCase = true) &&
                    !body.contains("invalid", ignoreCase = true)
                val insufficientBalance = code == 402 ||
                    body.contains("insufficient balance", ignoreCase = true) ||
                    body.contains("insufficient_quota", ignoreCase = true) ||
                    body.contains("insufficient credit", ignoreCase = true) ||
                    body.contains("insufficient credits", ignoreCase = true)

                return when {
                    minimaxRejected || piapiRejected || nanoRejected || code == 401 -> {
                        Result.failure(IllegalStateException("401 Unauthorized — ${provider.displayName} rejected key"))
                    }
                    insufficientBalance -> {
                        Result.failure(IllegalStateException("402 Insufficient Balance — ${provider.displayName} (failover ready)"))
                    }
                    code == 403 -> {
                        Result.failure(IllegalStateException("403 Forbidden — check key permissions"))
                    }
                    code == 429 -> {
                        Result.failure(IllegalStateException("429 Rate Limited: ${sanitizeProbeError(code, body)}"))
                    }
                    provider == AiProvider.FIRECRAWL && code in 200..299 -> {
                        val credits = runCatching {
                            JSONObject(body).optJSONObject("data")?.optLong("remaining_credits", -1L) ?: -1L
                        }.getOrDefault(-1L)
                        if (credits >= 0L) {
                            Result.success("Firecrawl Ready · $credits credits")
                        } else {
                            Result.success("Firecrawl Ready (HTTP $code)")
                        }
                    }
                    provider == AiProvider.E2B && code in 200..299 -> {
                        Result.success("E2B Sandbox Ready (HTTP $code)")
                    }
                    provider == AiProvider.VERCEL && code in 200..299 -> {
                        val username = runCatching {
                            JSONObject(body).optJSONObject("user")?.optString("username").orEmpty()
                        }.getOrDefault("")
                        if (username.isNotBlank()) {
                            Result.success("Vercel Connected (@$username)")
                        } else {
                            Result.success("Vercel Connected (HTTP $code)")
                        }
                    }
                    code in 200..299 -> {
                        Result.success("Active (HTTP $code)")
                    }
                    minimaxParamsOnly || piapiParamsOnly || nanoParamsOnly || seedreamParamsOnly || falParamsOnly -> {
                        Result.success("Auth Accepted (Schema HTTP $code)")
                    }
                    else -> {
                        Result.failure(IllegalStateException("HTTP $code: ${sanitizeProbeError(code, body)}"))
                    }
                }
            }

            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (provider == AiProvider.FIRECRAWL && res.code in listOf(404, 405)) {
                    val scrapeProbe = JSONObject()
                        .put("url", "https://example.com")
                        .put("formats", JSONArray().put("markdown"))
                        .toString()
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/scrape")
                        .addHeader("Authorization", "Bearer $key")
                        .post(scrapeProbe.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { fcRes ->
                        return@withContext evaluateProbeResponse(fcRes.code, fcRes.body?.string().orEmpty())
                    }
                }
                if (provider == AiProvider.OPENROUTER && res.code in listOf(404, 405)) {
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { orRes ->
                        return@withContext evaluateProbeResponse(orRes.code, orRes.body?.string().orEmpty())
                    }
                }
                if (provider == AiProvider.ATLASCLOUD && res.code in listOf(404, 405)) {
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { atlRes ->
                        return@withContext evaluateProbeResponse(atlRes.code, atlRes.body?.string().orEmpty())
                    }
                }
                if (provider == AiProvider.APINEX && res.code in listOf(404, 405)) {
                    val chatPayload = JSONObject()
                        .put("model", "claude-fable-5.2")
                        .put("max_tokens", 1)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "hi")))
                        .toString()
                    val fallbackReq = Request.Builder()
                        .url("$resolvedApinexBase/chat/completions")
                        .addHeader("Authorization", "Bearer $key")
                        .post(chatPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { chatRes ->
                        return@withContext evaluateProbeResponse(chatRes.code, chatRes.body?.string().orEmpty())
                    }
                }
                if (provider == AiProvider.SEEDREAM_ARK && res.code in listOf(404, 405)) {
                    val seedPayload = JSONObject()
                        .put("model", AiProvider.SEEDREAM_ARK.defaultModel)
                        .put("prompt", "test")
                        .toString()
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/images/generations")
                        .addHeader("Authorization", "Bearer $key")
                        .post(seedPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { arkRes ->
                        return@withContext evaluateProbeResponse(arkRes.code, arkRes.body?.string().orEmpty())
                    }
                }
                evaluateProbeResponse(res.code, body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Network error: ${com.example.core.SecretRedactor.sanitize(e.localizedMessage)}"))
        }
    }

    suspend fun testGeminiApiKey(apiKey: String): Result<String> = testProviderApiKey(AiProvider.GEMINI, apiKey)

    suspend fun fetchLiveModelsForProvider(
        provider: AiProvider,
        apiKey: String,
        customBaseUrl: String? = null
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a ${provider.displayName} API key first."))
        }
        val effectiveBase = customBaseUrl
            ?.trim()
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.trimEnd('/')
            ?: provider.baseUrl.trimEnd('/')
        if ((provider == AiProvider.NANO_BANANA || provider == AiProvider.GEMINI_NANO_BANANA) &&
            (key.startsWith("AIza") || key.startsWith("AQ."))
        ) {
            val (_, discovered) = discoverSortedGeminiImageModels(effectiveBase, key)
            val combined = (provider.presetModels + discovered.first).distinct()
            return@withContext Result.success(combined)
        }
        if (provider in listOf(
                AiProvider.ANTHROPIC,
                AiProvider.GEMINI_AGENT,
                AiProvider.GEMINI_NANO_BANANA,
                AiProvider.GEMINI_OMNI_FLASH,
                AiProvider.KIE_AI,
                AiProvider.NANO_BANANA,
                AiProvider.SEEDREAM_ARK,
                AiProvider.KLING,
                AiProvider.RUNWAY,
                AiProvider.FAL_AI,
                AiProvider.PIAPI_MINIMAX,
                AiProvider.MINIMAX_MUSIC,
                AiProvider.ATLASCLOUD,
                AiProvider.ELEVENLABS,
                AiProvider.SEARCH_API,
                AiProvider.SUPABASE,
                AiProvider.PEXELS,
                AiProvider.PIXABAY,
                AiProvider.FIRECRAWL,
                AiProvider.E2B,
                AiProvider.VERCEL
            )
        ) {
            return@withContext Result.success(provider.presetModels)
        }
        try {
            val req = when (provider) {
                AiProvider.GEMINI -> Request.Builder()
                    .url("$effectiveBase/models")
                    .addHeader("x-goog-api-key", key)
                    .get()
                    .build()
                AiProvider.CLOUDFLARE -> {
                    val (cfBase, cfToken) = resolveCloudflareEndpointAndToken(key, customBaseUrl)
                    Request.Builder()
                        .url("$cfBase/models")
                        .addHeader("Authorization", "Bearer $cfToken")
                        .get()
                        .build()
                }
                AiProvider.FREEMODEL_VIDEO -> Request.Builder()
                    .url("$effectiveBase/videos/models")
                    .addHeader("Authorization", "Bearer $key")
                    .get()
                    .build()
                else -> Request.Builder()
                    .url("$effectiveBase/models")
                    .addHeader("Authorization", "Bearer $key")
                    .get()
                    .build()
            }
            fun parseOpenAiOrModelList(rawJson: String): List<String> {
                val rootObj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
                val arr = rootObj.optJSONArray("data") ?: rootObj.optJSONArray("models") ?: JSONArray()
                val models = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    val id = when (item) {
                        is JSONObject -> item.optString("id").ifBlank { item.optString("name") }.trim()
                        is String -> item.trim()
                        else -> ""
                    }
                    if (id.isNotBlank()) models.add(id)
                }
                return models.distinct()
            }
            httpClient.newCall(req).execute().use { res ->
                var raw = res.body?.string().orEmpty()
                if (!res.isSuccessful && provider == AiProvider.CLOUDFLARE && res.code in listOf(404, 405)) {
                    return@withContext Result.success(AiProvider.CLOUDFLARE.presetModels)
                }
                if (!res.isSuccessful && provider == AiProvider.FREEMODEL_VIDEO && res.code == 404) {
                    val fallbackReq = Request.Builder()
                        .url("$effectiveBase/models")
                        .addHeader("Authorization", "Bearer $key")
                        .get()
                        .build()
                    httpClient.newCall(fallbackReq).execute().use { fbRes ->
                        if (!fbRes.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("Unable to fetch FreeModel video models (HTTP ${fbRes.code}).")
                            )
                        }
                        raw = fbRes.body?.string().orEmpty()
                    }
                } else if (!res.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Unable to fetch models (HTTP ${res.code}).")
                    )
                }
                if (provider == AiProvider.GEMINI) {
                    val arr = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                    val activeModels = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenContent = false
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGenContent = true
                                break
                            }
                        }
                        if (!supportsGenContent) continue
                        val id = obj.optString("name").removePrefix("models/").trim()
                        val lower = id.lowercase()
                        if (!lower.startsWith("gemini-")) continue
                        if (ByokSettings.isDeprecatedModel(id)) continue
                        if ("embedding" in lower || "tts" in lower || "robotics" in lower ||
                            "computer-use" in lower || "native-audio" in lower || "aqa" in lower
                        ) continue
                        activeModels.add(id)
                    }
                    val sorted = activeModels.distinct().sortedWith(
                        compareBy<String>(
                            { if (it == ByokSettings.DEFAULT_GEMINI_MODEL) 0 else 1 },
                            { if ("flash" in it && "lite" !in it && "image" !in it) 0 else 1 },
                            { if ("pro" in it) 0 else 1 },
                            { if ("flash-lite" in it) 0 else 1 },
                            { it }
                        )
                    )
                    if (sorted.isEmpty()) Result.failure(IllegalStateException("No active Gemini models found."))
                    else Result.success(sorted)
                } else {
                    val parsed = parseOpenAiOrModelList(raw)
                    val filtered = when (provider) {
                        AiProvider.OPENAI -> parsed.filter { it.startsWith("gpt-") || it.startsWith("o1") || it.startsWith("o3") || it.startsWith("o4") }
                        AiProvider.FREEMODEL_VIDEO -> {
                            val videoOnly = parsed.filter {
                                val l = it.lowercase()
                                "veo" in l || "video" in l || "sora" in l || "kling" in l || "wan" in l || "seedance" in l || "runway" in l
                            }
                            if (videoOnly.isNotEmpty()) videoOnly else parsed
                        }
                        else -> parsed
                    }
                    Result.success((provider.presetModels + filtered).distinct().take(36))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Fetch failed: ${e.localizedMessage}"))
        }
    }

    suspend fun fetchLiveGeminiModels(apiKey: String): Result<List<String>> =
        fetchLiveModelsForProvider(AiProvider.GEMINI, apiKey)

    private fun decodeAndVerifyBitmapBase64(b64: String?): Bitmap? {
        val clean = b64?.trim().orEmpty()
        if (clean.isEmpty()) return null
        val payload = if (clean.startsWith("data:image", ignoreCase = true) && "," in clean) {
            clean.substringAfter(",")
        } else clean
        val bytes = runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull() ?: return null
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return if (bmp.width > 0 && bmp.height > 0) bmp else null
    }

    private fun verifyBitmapUrlDimensions(url: String): Pair<Int, Int>? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val bytes = res.body?.bytes() ?: return@runCatching null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                if (bmp.width > 0 && bmp.height > 0) bmp.width to bmp.height else null
            }
        }.getOrNull()
    }

    private fun extractGeminiInlineImageDimensions(rawJson: String): Pair<Int, Int>? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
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
                        decodeAndVerifyBitmapBase64(b64)?.let { bmp -> return bmp.width to bmp.height }
                        val uri = part.optString("uri").ifBlank { part.optString("url") }
                        verifyBitmapUrlDimensions(uri)?.let { return it }
                    }
                }
            }
        }
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val directB64 = item.optString("data")
                    .ifBlank { item.optJSONObject("inline_data")?.optString("data").orEmpty() }
                    .ifBlank { item.optJSONObject("inlineData")?.optString("data").orEmpty() }
                if (directB64.isNotBlank()) {
                    val bmp = decodeAndVerifyBitmapBase64(directB64)
                    if (bmp != null) return bmp.width to bmp.height
                }
            }
        }
        val parts = root.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val p = parts.optJSONObject(i) ?: continue
            val inlineObj = p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data") ?: continue
            val bmp = decodeAndVerifyBitmapBase64(inlineObj.optString("data"))
            if (bmp != null) return bmp.width to bmp.height
        }
        return null
    }

    private fun sanitizeProbeError(code: Int, rawBody: String): String {
        val parsed = runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")
                ?.ifBlank { obj.optString("msg") }
                ?.ifBlank { obj.optString("message") }
                ?: obj.optString("msg").ifBlank { obj.optString("message") }
        }.getOrNull().orEmpty()
        val msg = parsed.ifBlank { rawBody.take(320) }.trim()
        return SecretRedactor.sanitize(msg).ifBlank { "HTTP $code" }
    }

    private fun discoverSortedGeminiImageModels(
        geminiBase: String,
        apiKey: String
    ): Pair<Int, Pair<List<String>, List<String>>> {
        val (code, pair, _) = discoverSortedGeminiImageModelsWithDetail(geminiBase, apiKey)
        return code to pair
    }

    private fun discoverSortedGeminiImageModelsWithDetail(
        geminiBase: String,
        apiKey: String
    ): Triple<Int, Pair<List<String>, List<String>>, String> {
        return runCatching {
            val req = Request.Builder()
                .url("$geminiBase/models?pageSize=100")
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@runCatching Triple(
                        res.code,
                        emptyList<String>() to emptyList<String>(),
                        sanitizeProbeError(res.code, raw)
                    )
                }
                val arr = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                val nanoModels = mutableListOf<String>()
                val imagenModels = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("name").removePrefix("models/").trim()
                    val lower = id.lowercase()
                    if (lower.startsWith("imagen-3.0") || lower.contains("imagen-3.0")) continue
                    val methods = obj.optJSONArray("supportedGenerationMethods") ?: JSONArray()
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
                val priority = listOf(
                    "gemini-nano-banana-3",
                    "gemini-nano-banana-2.1",
                    "gemini-3.1-flash-lite-image",
                    "gemini-3.1-flash-image",
                    "gemini-3-pro-image",
                    "gemini-2.5-flash-image"
                )
                val sortedNano = nanoModels.distinct().sortedWith(
                    compareBy<String>(
                        { m -> val idx = priority.indexOfFirst { p -> m.equals(p, ignoreCase = true) }; if (idx >= 0) idx else 100 },
                        { it }
                    )
                )
                Triple(res.code, sortedNano to imagenModels.distinct(), "")
            }
        }.getOrElse { err ->
            Triple(0, emptyList<String>() to emptyList<String>(), SecretRedactor.sanitize(err.localizedMessage ?: "Network error"))
        }
    }

    private suspend fun verifyNonGeminiImageProvider(
        provider: AiProvider,
        apiKey: String,
        effectiveBase: String,
        selectedModel: String? = null
    ): Result<String> {
        if (provider == AiProvider.KIE_AI) {
            return testKieAiProvider(
                apiKey = apiKey,
                effectiveBase = effectiveBase,
                capability = "IMAGE",
                selectedModel = selectedModel
            )
        }
        val probePrompt = "minimalist red circle icon on dark slate background"
        val req = when (provider) {
            AiProvider.FAL_AI -> {
                val falQueueBase = effectiveBase.replace("://fal.run", "://queue.fal.run")
                val p = JSONObject().put("prompt", probePrompt).put("num_images", 1).toString()
                Request.Builder()
                    .url("$falQueueBase/fal-ai/flux/schnell")
                    .addHeader("Authorization", "Key $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.OPENAI -> {
                val p = JSONObject()
                    .put("model", "gpt-image-1")
                    .put("prompt", probePrompt)
                    .put("n", 1)
                    .put("size", "1024x1024")
                    .toString()
                Request.Builder()
                    .url("$effectiveBase/images/generations")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.SEEDREAM_ARK -> {
                val p = JSONObject()
                    .put("model", AiProvider.SEEDREAM_ARK.defaultModel)
                    .put("prompt", probePrompt)
                    .put("size", "1024x1024")
                    .put("response_format", "b64_json")
                    .put("watermark", false)
                    .toString()
                Request.Builder()
                    .url("$effectiveBase/images/generations")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.PIAPI_MINIMAX -> {
                val taskUrl = if (effectiveBase.endsWith("/task", ignoreCase = true)) effectiveBase else "$effectiveBase/task"
                val p = JSONObject()
                    .put("model", "Qubico/flux1-dev")
                    .put("task_type", "txt2img")
                    .put("input", JSONObject().put("prompt", probePrompt).put("width", 512).put("height", 512))
                    .toString()
                Request.Builder()
                    .url(taskUrl)
                    .addHeader("X-API-KEY", apiKey)
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.NANO_BANANA -> {
                val p = JSONObject()
                    .put("prompt", probePrompt)
                    .put("type", "TEXTTOIMAGE")
                    .put("numImages", 1)
                    .put("aspectRatio", "1:1")
                    .toString()
                Request.Builder()
                    .url("$effectiveBase/nanobanana/generate")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.OPENROUTER -> {
                val explicitOrImageModel = selectedModel?.trim()?.takeIf {
                    it.isNotBlank() &&
                        !ByokSettings.isDeprecatedModel(it) &&
                        !ByokSettings.isRestrictedOpenRouterImageDefault(it) &&
                        ("image" in it.lowercase() || "nano-banana" in it.lowercase() || "flux" in it.lowercase())
                }
                val orImageCandidates = listOfNotNull(explicitOrImageModel)
                    .plus(listOf("google/gemini-nano-banana-3"))
                    .distinct()
                var lastErr = "OpenRouter image probe failed"
                for (orModel in orImageCandidates) {
                    val useStream = "gemini" in orModel.lowercase() || "nano-banana" in orModel.lowercase()
                    val p = JSONObject()
                        .put("model", orModel)
                        .put("modalities", JSONArray().put("image").put("text"))
                        .put("stream", useStream)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", probePrompt)))
                        .toString()
                    val orReq = Request.Builder()
                        .url("$effectiveBase/chat/completions")
                        .addHeader("Authorization", "Bearer $apiKey")
                        .addHeader("HTTP-Referer", "https://firechat.ai")
                        .addHeader("X-Title", "Firechat ai")
                        .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(orReq).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        val code = res.code
                        if (code in listOf(401, 403)) {
                            return Result.failure(IllegalStateException("HTTP $code Unauthorized — OpenRouter: ${sanitizeProbeError(code, raw)}"))
                        }
                        if (code == 402 || raw.contains("insufficient balance", ignoreCase = true) || raw.contains("more credits", ignoreCase = true)) {
                            return Result.failure(IllegalStateException("HTTP 402 Insufficient Balance — OpenRouter: ${sanitizeProbeError(code, raw)}"))
                        }
                        if (code == 429) {
                            return Result.failure(IllegalStateException("HTTP 429 Quota Limited — OpenRouter: ${sanitizeProbeError(code, raw)}"))
                        }
                        if (res.isSuccessful) {
                            fun verifyCandidateUrlOrData(u: String?): Pair<Int, Int>? {
                                val clean = u?.trim().orEmpty()
                                if (clean.isEmpty()) return null
                                decodeAndVerifyBitmapBase64(clean)?.let { return it.width to it.height }
                                return verifyBitmapUrlDimensions(clean)
                            }
                            fun scanImagesArray(imgs: JSONArray?): Pair<Int, Int>? {
                                if (imgs == null) return null
                                for (idx in 0 until imgs.length()) {
                                    val imgObj = imgs.optJSONObject(idx)
                                    val u = imgObj?.optJSONObject("image_url")?.optString("url")
                                        ?: imgObj?.optString("url")
                                        ?: imgObj?.optString("b64_json")
                                        ?: imgObj?.optString("data")
                                        ?: imgs.optString(idx)
                                    verifyCandidateUrlOrData(u)?.let { return it }
                                }
                                return null
                            }

                            if (useStream || raw.lineSequence().any { it.startsWith("data:") }) {
                                val textAccum = StringBuilder()
                                for (line in raw.lineSequence()) {
                                    val trimmed = line.trim()
                                    if (!trimmed.startsWith("data:")) continue
                                    val dataPart = trimmed.removePrefix("data:").trim()
                                    if (dataPart.isEmpty() || dataPart == "[DONE]") continue
                                    val chunkObj = runCatching { JSONObject(dataPart) }.getOrNull() ?: continue
                                    val choice = chunkObj.optJSONArray("choices")?.optJSONObject(0) ?: continue
                                    val delta = choice.optJSONObject("delta")
                                    val msgObj = choice.optJSONObject("message")
                                    scanImagesArray(delta?.optJSONArray("images"))?.let { (w, h) ->
                                        return Result.success("Image Ready ($orModel · ${w}x${h})")
                                    }
                                    scanImagesArray(msgObj?.optJSONArray("images"))?.let { (w, h) ->
                                        return Result.success("Image Ready ($orModel · ${w}x${h})")
                                    }
                                    delta?.optString("content")?.takeIf { it.isNotEmpty() }?.let { textAccum.append(it) }
                                }
                                val streamText = textAccum.toString()
                                val dataUri = Regex("""data:image/[a-zA-Z0-9+.\-]+;base64,[A-Za-z0-9+/=]+""").find(streamText)?.value
                                verifyCandidateUrlOrData(dataUri)?.let { (w, h) ->
                                    return Result.success("Image Ready ($orModel · ${w}x${h})")
                                }
                            }

                            val root = runCatching { JSONObject(raw) }.getOrNull()
                            val msg = root?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                            scanImagesArray(msg?.optJSONArray("images"))?.let { (w, h) ->
                                return Result.success("Image Ready ($orModel · ${w}x${h})")
                            }
                            val rawText = msg?.optString("content").orEmpty()
                            if (rawText.isNotBlank()) {
                                val dataUri = Regex("""data:image/[a-zA-Z0-9+.\-]+;base64,[A-Za-z0-9+/=]+""").find(rawText)?.value
                                val httpUrl = Regex("""https?://[^\s)\]"']+""").find(rawText)?.value
                                verifyCandidateUrlOrData(dataUri ?: httpUrl)?.let { (w, h) ->
                                    return Result.success("Image Ready ($orModel · ${w}x${h})")
                                }
                            }
                            lastErr = "OpenRouter ($orModel) returned HTTP $code without verifiable image bytes"
                        } else {
                            lastErr = "HTTP $code ($orModel): ${sanitizeProbeError(code, raw)}"
                        }
                    }
                }
                return Result.failure(IllegalStateException(lastErr))
            }
            AiProvider.ATLASCLOUD -> {
                val p = JSONObject()
                    .put("model", "black-forest-labs/flux-schnell")
                    .put("prompt", probePrompt)
                    .put("aspect_ratio", "1:1")
                    .toString()
                Request.Builder()
                    .url("$effectiveBase/model/generateImage")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            AiProvider.GROK -> {
                val p = JSONObject()
                    .put("model", "grok-2-image")
                    .put("prompt", probePrompt)
                    .put("n", 1)
                    .put("response_format", "b64_json")
                    .toString()
                Request.Builder()
                    .url("$effectiveBase/images/generations")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            else -> {
                val p = JSONObject().put("prompt", probePrompt).toString()
                Request.Builder()
                    .url("$effectiveBase/images/generations")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(p.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
        }

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val code = res.code
            val authFailed = code in listOf(401, 403) ||
                raw.contains("unauthorized", ignoreCase = true) ||
                raw.contains("invalid api key", ignoreCase = true) ||
                raw.contains("authentication", ignoreCase = true)
            val insufficient = code == 402 ||
                raw.contains("insufficient balance", ignoreCase = true) ||
                raw.contains("insufficient credit", ignoreCase = true) ||
                raw.contains("insufficient_quota", ignoreCase = true)
            if (authFailed) {
                return Result.failure(IllegalStateException("HTTP $code Unauthorized — ${provider.displayName}: ${sanitizeProbeError(code, raw)}"))
            }
            if (insufficient) {
                return Result.failure(IllegalStateException("HTTP 402 Insufficient Balance — ${provider.displayName} (will failover): ${sanitizeProbeError(code, raw)}"))
            }
            if (code == 429) {
                return Result.failure(IllegalStateException("HTTP 429 Quota Limited — ${provider.displayName}: ${sanitizeProbeError(code, raw)}"))
            }
            if (!res.isSuccessful) {
                return Result.failure(IllegalStateException("Image test failed (HTTP $code): ${sanitizeProbeError(code, raw)}"))
            }

            // 1. Direct b64_json / data array (OpenAI / Seedream / Grok)
            val root = runCatching { JSONObject(raw) }.getOrNull()
            val firstDataItem = root?.optJSONArray("data")?.optJSONObject(0)
            if (firstDataItem != null) {
                decodeAndVerifyBitmapBase64(firstDataItem.optString("b64_json"))?.let { bmp ->
                    return Result.success("Image Ready (${provider.displayName} · ${bmp.width}x${bmp.height})")
                }
                val directItemUrl = firstDataItem.optString("url")
                verifyBitmapUrlDimensions(directItemUrl)?.let { (w, h) ->
                    return Result.success("Image Ready (${provider.displayName} · ${w}x${h})")
                }
            }

            // 2. OpenRouter choices[].message.images / content
            val msg = root?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            if (msg != null) {
                val imgs = msg.optJSONArray("images")
                if (imgs != null && imgs.length() > 0) {
                    val imgObj = imgs.optJSONObject(0)
                    val u = imgObj?.optJSONObject("image_url")?.optString("url")
                        ?: imgObj?.optString("url")
                        ?: imgObj?.optString("b64_json")
                        ?: imgs.optString(0)
                    decodeAndVerifyBitmapBase64(u)?.let { bmp ->
                        return Result.success("Image Ready (${provider.displayName} · ${bmp.width}x${bmp.height})")
                    }
                    verifyBitmapUrlDimensions(u)?.let { (w, h) ->
                        return Result.success("Image Ready (${provider.displayName} · ${w}x${h})")
                    }
                }
                val contentParts = msg.optJSONArray("content")
                if (contentParts != null) {
                    for (ci in 0 until contentParts.length()) {
                        val cp = contentParts.optJSONObject(ci) ?: continue
                        val cu = cp.optJSONObject("image_url")?.optString("url")
                            ?: cp.optString("url")
                            ?: cp.optString("b64_json")
                            ?: ""
                        decodeAndVerifyBitmapBase64(cu)?.let { bmp ->
                            return Result.success("Image Ready (${provider.displayName} · ${bmp.width}x${bmp.height})")
                        }
                        verifyBitmapUrlDimensions(cu)?.let { (w, h) ->
                            return Result.success("Image Ready (${provider.displayName} · ${w}x${h})")
                        }
                    }
                }
                val rawText = msg.optString("content")
                if (rawText.isNotBlank()) {
                    val dataMatch = Regex("""data:image/[a-zA-Z0-9+.\-]+;base64,[A-Za-z0-9+/=]+""").find(rawText)?.value
                    val urlMatch = Regex("""https?://[^\s)\]"']+""").find(rawText)?.value
                    dataMatch?.let { decodeAndVerifyBitmapBase64(it) }?.let { bmp ->
                        return Result.success("Image Ready (${provider.displayName} · ${bmp.width}x${bmp.height})")
                    }
                    urlMatch?.let { verifyBitmapUrlDimensions(it) }?.let { (w, h) ->
                        return Result.success("Image Ready (${provider.displayName} · ${w}x${h})")
                    }
                }
            }

            // 3. Direct URL fields (fal.ai, AtlasCloud, NanoBanana)
            val directUrl = root?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                .ifBlank { root?.optJSONArray("outputs")?.optString(0).orEmpty() }
                .ifBlank { root?.optJSONObject("data")?.optString("resultImageUrl").orEmpty() }
                .ifBlank { root?.optJSONObject("data")?.optJSONArray("outputs")?.optString(0).orEmpty() }
            if (directUrl.startsWith("http", ignoreCase = true)) {
                verifyBitmapUrlDimensions(directUrl)?.let { (w, h) ->
                    return Result.success("Image Ready (${provider.displayName} · ${w}x${h})")
                }
            }

            // 4. Async task polling verification (up to 10s) to confirm real generated image bytes
            val falStatusUrl = root?.optString("status_url").orEmpty()
            val falRespUrl = root?.optString("response_url").orEmpty()
            if (provider == AiProvider.FAL_AI && falStatusUrl.startsWith("http", ignoreCase = true)) {
                repeat(7) {
                    delay(1400L)
                    httpClient.newCall(
                        Request.Builder().url(falStatusUrl).addHeader("Authorization", "Key $apiKey").get().build()
                    ).execute().use { pRes ->
                        val st = runCatching { JSONObject(pRes.body?.string().orEmpty()) }.getOrNull() ?: return@use
                        val status = st.optString("status").uppercase()
                        if (status == "COMPLETED") {
                            val resUrl = falRespUrl.ifBlank { falStatusUrl.removeSuffix("/status") }
                            httpClient.newCall(
                                Request.Builder().url(resUrl).addHeader("Authorization", "Key $apiKey").get().build()
                            ).execute().use { fRes ->
                                val fObj = runCatching { JSONObject(fRes.body?.string().orEmpty()) }.getOrNull()
                                val imgUrl = fObj?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                                verifyBitmapUrlDimensions(imgUrl)?.let { (w, h) ->
                                    return Result.success("Image Ready (fal.ai · ${w}x${h})")
                                }
                            }
                        } else if (status == "FAILED") {
                            return Result.failure(IllegalStateException("fal.ai image test failed during generation."))
                        }
                    }
                }
                return Result.failure(IllegalStateException("fal.ai image probe timed out without returning image output."))
            }

            if (provider == AiProvider.ATLASCLOUD) {
                val pData = root?.optJSONObject("data") ?: root
                val predId = pData?.optString("id").orEmpty()
                if (predId.isNotBlank()) {
                    repeat(7) {
                        delay(1500L)
                        httpClient.newCall(
                            Request.Builder()
                                .url("$effectiveBase/model/prediction/$predId")
                                .addHeader("Authorization", "Bearer $apiKey")
                                .get()
                                .build()
                        ).execute().use { pRes ->
                            val rawP = pRes.body?.string().orEmpty()
                            if (pRes.code == 402 || rawP.contains("insufficient balance", ignoreCase = true)) {
                                return Result.failure(IllegalStateException("HTTP 402 Insufficient Balance — AtlasCloud (will failover)"))
                            }
                            val obj = runCatching { JSONObject(rawP) }.getOrNull()
                            val d = obj?.optJSONObject("data") ?: obj
                            val outUrl = d?.optJSONArray("outputs")?.optString(0).orEmpty()
                                .ifBlank { d?.optString("output").orEmpty() }
                            verifyBitmapUrlDimensions(outUrl)?.let { (w, h) ->
                                return Result.success("Image Ready (AtlasCloud · ${w}x${h})")
                            }
                            val st = d?.optString("status")?.lowercase().orEmpty()
                            if (st == "failed" || st == "error") {
                                return Result.failure(IllegalStateException("AtlasCloud image generation failed: ${sanitizeProbeError(pRes.code, rawP)}"))
                            }
                        }
                    }
                    return Result.failure(IllegalStateException("AtlasCloud image probe timed out without image bytes."))
                }
            }

            if (provider == AiProvider.PIAPI_MINIMAX) {
                val taskId = root?.optJSONObject("data")?.optString("task_id").orEmpty()
                    .ifBlank { root?.optString("task_id").orEmpty() }
                val taskUrl = if (effectiveBase.endsWith("/task", ignoreCase = true)) effectiveBase else "$effectiveBase/task"
                if (taskId.isNotBlank()) {
                    repeat(7) {
                        delay(1500L)
                        httpClient.newCall(
                            Request.Builder().url("$taskUrl/$taskId").addHeader("X-API-KEY", apiKey).get().build()
                        ).execute().use { pRes ->
                            val rawP = pRes.body?.string().orEmpty()
                            val d = runCatching { JSONObject(rawP).let { it.optJSONObject("data") ?: it } }.getOrNull()
                            val outUrl = d?.optJSONObject("output")?.optString("image_url").orEmpty()
                                .ifBlank { d?.optJSONObject("output")?.optJSONArray("image_urls")?.optString(0).orEmpty() }
                            verifyBitmapUrlDimensions(outUrl)?.let { (w, h) ->
                                return Result.success("Image Ready (PiAPI · ${w}x${h})")
                            }
                            val st = d?.optString("status")?.lowercase().orEmpty()
                            if (st == "failed" || st == "error") {
                                return Result.failure(IllegalStateException("PiAPI image generation failed."))
                            }
                        }
                    }
                    return Result.failure(IllegalStateException("PiAPI image probe timed out without image output."))
                }
            }

            if (provider == AiProvider.NANO_BANANA) {
                val taskId = root?.optJSONObject("data")?.optString("taskId").orEmpty()
                    .ifBlank { root?.optString("taskId").orEmpty() }
                if (taskId.isNotBlank()) {
                    repeat(7) {
                        delay(1500L)
                        httpClient.newCall(
                            Request.Builder()
                                .url("$effectiveBase/nanobanana/record-info?taskId=${URLEncoder.encode(taskId, "UTF-8")}")
                                .addHeader("Authorization", "Bearer $apiKey")
                                .get()
                                .build()
                        ).execute().use { pRes ->
                            val rawP = pRes.body?.string().orEmpty()
                            val d = runCatching { JSONObject(rawP).optJSONObject("data") }.getOrNull()
                            val imgUrl = d?.optJSONObject("response")?.optString("resultImageUrl").orEmpty()
                                .ifBlank { d?.optString("resultImageUrl").orEmpty() }
                            verifyBitmapUrlDimensions(imgUrl)?.let { (w, h) ->
                                return Result.success("Image Ready (Nano Banana · ${w}x${h})")
                            }
                            val sf = d?.optInt("successFlag", 0) ?: 0
                            if (sf == 2 || sf == 3) {
                                return Result.failure(IllegalStateException("Nano Banana image generation failed."))
                            }
                        }
                    }
                    return Result.failure(IllegalStateException("Nano Banana image probe timed out without image output."))
                }
            }

            return Result.failure(
                IllegalStateException("Image test returned HTTP $code without verifiable image bytes: ${sanitizeProbeError(code, raw)}")
            )
        }
    }

    private suspend fun testKieAiProvider(
        apiKey: String,
        effectiveBase: String,
        capability: String,
        selectedModel: String? = null
    ): Result<String> {
        val base = effectiveBase.trimEnd('/')
        val isImage = capability.equals("IMAGE", ignoreCase = true)
        val modelId = if (isImage) {
            "kling-4-0/image"
        } else {
            selectedModel?.trim()?.takeIf { it == "veo-3-1" || it == "ltx/2-5-fast-text-to-video" }
                ?: "ltx/2-5-fast-text-to-video"
        }
        val inputObj = when (modelId) {
            "kling-4-0/image" -> JSONObject()
                .put("prompt", "minimalist red circle icon on dark slate background")
                .put("resolution", "2k")
                .put("aspect_ratio", "1:1")
            "veo-3-1" -> JSONObject()
                .put("prompt", "1-second smooth abstract crimson wave motion")
                .put("aspect_ratio", "16:9")
            else -> JSONObject()
                .put("prompt", "1-second smooth abstract crimson wave motion")
                .put("resolution", "1080p")
                .put("fps", 24)
                .put("duration", 10)
                .put("aspect_ratio", "16:9")
        }
        val bodyJson = JSONObject()
            .put("model", modelId)
            .put("input", inputObj)
            .toString()
        val req = Request.Builder()
            .url("$base/api/v1/jobs/createTask")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val taskId: String
        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val root = runCatching { JSONObject(raw) }.getOrNull()
            val logicalCode = root?.optInt("code", res.code) ?: res.code
            val logicalMsg = root?.optString("msg").orEmpty().ifBlank { sanitizeProbeError(res.code, raw) }
            if (res.code in listOf(401, 403) || logicalCode in listOf(401, 403)) {
                return Result.failure(IllegalStateException("HTTP ${if (res.code in 401..403) res.code else logicalCode} Unauthorized — Kie AI: $logicalMsg"))
            }
            if (res.code == 402 || logicalCode == 402 || raw.contains("insufficient", ignoreCase = true) || raw.contains("credit", ignoreCase = true) && logicalCode != 200) {
                return Result.failure(IllegalStateException("402 Insufficient Balance — Kie AI: $logicalMsg"))
            }
            if (res.code == 429 || logicalCode == 429) {
                return Result.failure(IllegalStateException("429 Rate Limited — Kie AI: $logicalMsg"))
            }
            if (!res.isSuccessful || (logicalCode !in 200..299 && logicalCode != 0)) {
                return Result.failure(IllegalStateException("Kie AI $modelId HTTP ${res.code} ($logicalCode): $logicalMsg"))
            }
            taskId = root?.optJSONObject("data")?.optString("taskId").orEmpty()
                .ifBlank { root?.optString("taskId").orEmpty() }
            if (taskId.isBlank()) {
                return Result.failure(IllegalStateException("Kie AI $modelId did not return a taskId: ${sanitizeProbeError(res.code, raw)}"))
            }
        }

        val maxPolls = if (isImage) 10 else 8
        var lastState = "waiting"
        repeat(maxPolls) {
            delay(1500L)
            val pollReq = Request.Builder()
                .url("$base/api/v1/jobs/recordInfo?taskId=${URLEncoder.encode(taskId, "UTF-8")}")
                .addHeader("Authorization", "Bearer $apiKey")
                .get()
                .build()
            httpClient.newCall(pollReq).execute().use { pRes ->
                val rawP = pRes.body?.string().orEmpty()
                val pObj = runCatching { JSONObject(rawP) }.getOrNull()
                val d = pObj?.optJSONObject("data") ?: pObj
                val state = d?.optString("state").orEmpty().lowercase()
                if (state.isNotBlank()) lastState = state
                if (state == "fail") {
                    val failCode = d?.optString("failCode").orEmpty()
                    val failMsg = d?.optString("failMsg").orEmpty().ifBlank { sanitizeProbeError(pRes.code, rawP) }
                    return Result.failure(
                        IllegalStateException("Kie AI $modelId failed${if (failCode.isNotBlank()) " ($failCode)" else ""}: $failMsg")
                    )
                }
                if (state == "success") {
                    val resultUrls = extractKieResultUrls(d)
                    val firstUrl = resultUrls.firstOrNull().orEmpty()
                    if (isImage) {
                        if (firstUrl.startsWith("http", ignoreCase = true)) {
                            verifyBitmapUrlDimensions(firstUrl)?.let { (w, h) ->
                                return Result.success("Image Ready (Kie AI · $modelId · ${w}x${h})")
                            }
                        }
                        return Result.failure(
                            IllegalStateException("Kie AI $modelId finished without returning verifiable image bytes.")
                        )
                    } else {
                        if (firstUrl.startsWith("http", ignoreCase = true)) {
                            return Result.success("Video Ready (Kie AI · $modelId · MP4)")
                        }
                        return Result.failure(
                            IllegalStateException("Kie AI $modelId finished without returning a playable video URL.")
                        )
                    }
                }
            }
        }
        return Result.failure(
            IllegalStateException("Kie AI $modelId probe did not finish in time (state: $lastState). No video/image output confirmed yet.")
        )
    }

    private fun extractKieResultUrls(dataObj: JSONObject?): List<String> {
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

    private fun testGeminiOmniFlashVideo(
        apiKey: String,
        effectiveBase: String
    ): Result<String> {
        val payload = JSONObject()
            .put("model", "gemini-omni-1.2-flash")
            .put("input", "1-second abstract crimson wave motion")
            .put(
                "response_format",
                JSONObject()
                    .put("type", "video")
                    .put("aspect_ratio", "16:9")
                    .put("resolution", "720p")
                    .put("duration", 3)
            )
            .toString()
        val req = Request.Builder()
            .url("${effectiveBase.trimEnd('/')}/interactions")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Api-Revision", GEMINI_INTERACTIONS_API_REVISION)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            return when {
                res.code in listOf(401, 403) ->
                    Result.failure(IllegalStateException("HTTP ${res.code} Unauthorized — Gemini Omni Flash rejected key"))
                res.code == 402 ->
                    Result.failure(IllegalStateException("402 Quota/Billing Required — Gemini Omni Flash"))
                res.code == 429 ->
                    Result.failure(IllegalStateException("429 Rate Limited — Gemini Omni Flash (failover ready)"))
                res.isSuccessful ->
                    Result.success("Video Ready (gemini-omni-1.2-flash · HTTP ${res.code})")
                else ->
                    Result.failure(IllegalStateException("Omni Flash HTTP ${res.code}: ${sanitizeProbeError(res.code, raw)}"))
            }
        }
    }

    private fun testGeminiAgentProvider(
        apiKey: String,
        effectiveBase: String,
        agentId: String
    ): Result<String> {
        val payload = JSONObject()
            .put("agent", agentId.ifBlank { AiProvider.GEMINI_AGENT.defaultModel })
            .put("input", "Reply with OK.")
            .put("environment", JSONObject().put("type", "remote"))
            .toString()
        val req = Request.Builder()
            .url("${effectiveBase.trimEnd('/')}/interactions")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Api-Revision", GEMINI_INTERACTIONS_API_REVISION)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            return when {
                res.code in listOf(401, 403) ->
                    Result.failure(IllegalStateException("HTTP ${res.code} Unauthorized — Gemini Agent rejected key"))
                res.code == 402 ->
                    Result.failure(IllegalStateException("402 Billing Required — Gemini Agent"))
                res.code == 429 ->
                    Result.failure(IllegalStateException("429 Rate Limited — Gemini Agent"))
                res.isSuccessful ->
                    Result.success("Agent Ready (${agentId.ifBlank { AiProvider.GEMINI_AGENT.defaultModel }} · HTTP ${res.code})")
                else ->
                    Result.failure(IllegalStateException("Gemini Agent HTTP ${res.code}: ${sanitizeProbeError(res.code, raw)}"))
            }
        }
    }

    suspend fun createGeminiCustomAgent(
        apiKey: String,
        customBaseUrl: String? = null,
        agentId: String,
        baseAgent: String = AiProvider.GEMINI_AGENT.defaultModel,
        systemInstruction: String = "",
        agentsMd: String = "",
        repoUrl: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Add an active Gemini Agent API key first."))
        }
        val cleanId = agentId.trim().ifBlank {
            return@withContext Result.failure(IllegalArgumentException("Enter a custom Agent ID (e.g., my-research-agent)."))
        }
        val base = customBaseUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
            ?: AiProvider.GEMINI_AGENT.baseUrl
        try {
            val body = JSONObject()
                .put("id", cleanId)
                .put("base_agent", baseAgent.trim().ifBlank { AiProvider.GEMINI_AGENT.defaultModel })
                .put("agent_config", JSONObject().put("type", "antigravity"))
            if (systemInstruction.isNotBlank()) {
                body.put("system_instruction", systemInstruction.trim())
            }
            val envObj = JSONObject().put("type", "remote")
            if (agentsMd.isNotBlank()) {
                envObj.put("agents_md", agentsMd.trim())
            }
            if (repoUrl.isNotBlank()) {
                envObj.put("repository", repoUrl.trim())
            }
            body.put("base_environment", envObj)

            val req = Request.Builder()
                .url("$base/agents")
                .addHeader("x-goog-api-key", key)
                .addHeader("Api-Revision", GEMINI_INTERACTIONS_API_REVISION)
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (res.isSuccessful) {
                    val createdId = runCatching { JSONObject(raw).optString("id") }.getOrNull().orEmpty().ifBlank { cleanId }
                    Result.success("Custom Agent Created: $createdId")
                } else {
                    Result.failure(IllegalStateException("Create Agent HTTP ${res.code}: ${sanitizeProbeError(res.code, raw)}"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Create Agent failed: ${SecretRedactor.sanitize(e.localizedMessage)}"))
        }
    }

    private fun decodePoolsFromPrefs(prefs: Preferences): Map<String, List<ApiKeyEntry>> {
        return runCatching {
            val raw = decrypt(prefs[Keys.KEY_POOLS_ENC].orEmpty())
            if (raw.isBlank()) emptyMap()
            else json.decodeFromString<Map<String, List<ApiKeyEntry>>>(raw)
        }.getOrDefault(emptyMap())
    }

    private fun decodeModelsFromPrefs(prefs: Preferences): Map<String, String> {
        return runCatching {
            val raw = prefs[Keys.PROVIDER_MODELS_JSON].orEmpty()
            if (raw.isBlank()) emptyMap()
            else json.decodeFromString<Map<String, String>>(raw)
        }.getOrDefault(emptyMap())
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLength = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLength)
            val cipherText = combined.copyOfRange(1 + ivLength, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val KEY_ALIAS = "firechat_byok_aes_key_v1"
        const val GEMINI_INTERACTIONS_API_REVISION = "2026-05-20"

        fun normalizeApinexV1Base(rawBase: String): String {
            val clean = rawBase.trim().trimEnd('/')
            return when {
                clean.isEmpty() -> AiProvider.APINEX.baseUrl
                clean.endsWith("/v1", ignoreCase = true) -> clean
                else -> "$clean/v1"
            }
        }

        fun resolveCloudflareEndpointAndToken(
            rawKey: String,
            customBaseUrl: String? = null
        ): Pair<String, String> {
            val clean = rawKey.trim()
            val idx = clean.indexOf('|')
            val first = if (idx > 0) clean.substring(0, idx).trim() else ""
            val token = if (idx >= 0) clean.substring(idx + 1).trim() else clean
            val customClean = customBaseUrl
                ?.trim()
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?.trimEnd('/')
                ?.removeSuffix("/chat/completions")
                ?.removeSuffix("/models")
                ?.trimEnd('/')

            val baseUrl = when {
                !customClean.isNullOrBlank() -> {
                    when {
                        customClean.endsWith("/ai/v1", ignoreCase = true) -> customClean
                        customClean.contains("/accounts/", ignoreCase = true) && !customClean.endsWith("/ai/v1", ignoreCase = true) ->
                            "${customClean.removeSuffix("/ai")}/ai/v1"
                        first.isNotBlank() && !first.startsWith("http", ignoreCase = true) ->
                            "https://api.cloudflare.com/client/v4/accounts/$first/ai/v1"
                        else -> "$customClean/ai/v1"
                    }
                }
                first.startsWith("http", ignoreCase = true) -> {
                    val cleanUrl = first.trimEnd('/').removeSuffix("/chat/completions").removeSuffix("/models").trimEnd('/')
                    if (cleanUrl.endsWith("/ai/v1", ignoreCase = true)) cleanUrl else "$cleanUrl/ai/v1"
                }
                first.isNotBlank() ->
                    "https://api.cloudflare.com/client/v4/accounts/$first/ai/v1"
                else ->
                    "https://api.cloudflare.com/client/v4/accounts/default/ai/v1"
            }
            return baseUrl to token
        }
    }
}
