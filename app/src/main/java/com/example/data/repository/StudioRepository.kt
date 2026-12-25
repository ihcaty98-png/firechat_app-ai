package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.isStrictAdminUser
import com.example.core.resolvePrimaryUserEmail
import com.example.data.model.AdminUserSummary
import com.example.data.model.ApiKeyEntry
import com.example.data.model.ByokSettings
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.DailyUsageRecord
import com.example.data.model.MyanmarPaymentConfig
import com.example.data.model.RecapProject
import com.example.data.model.SharedAdminConfig
import com.example.data.model.SharedMessageLink
import com.example.data.model.StudioMode
import com.example.data.model.UsageCategory
import com.example.data.model.UserProfile
import com.example.data.model.VipActivationSource
import com.example.data.model.VipEntitlement
import com.example.data.model.VipKeyRecord
import com.example.data.model.VipKeyStatus
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipPaymentRequest
import com.example.data.model.VipPaymentRequestStatus
import com.example.data.model.VipPlanConfig
import com.example.data.model.VipTier
import com.google.firebase.Timestamp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
private data class LocalProfileData(
    val greetingName: String = "Ko",
    val preferredMode: String = StudioMode.CHAT.name,
    val preferredModel: String = ByokSettings.DEFAULT_GEMINI_MODEL,
    val preferredVoice: String = "Burmese Storytelling",
    val preferredAspectRatio: String = "9:16",
    val darkThemeMode: String = "SYSTEM",
    val personalPreferences: String = ""
)

@Serializable
private data class LocalSessionData(
    val id: String,
    val ownerUserId: String = "local_guest",
    val title: String,
    val mode: String,
    val lastMessagePreview: String = "",
    val sourceUrl: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
private data class LocalMessageData(
    val id: String,
    val ownerUserId: String = "local_guest",
    val sessionId: String,
    val role: String,
    val text: String,
    val attachmentType: String = "NONE",
    val attachmentLabel: String? = null,
    val localMediaPath: String? = null,
    val modelUsed: String? = null,
    val artifactJson: String? = null,
    val stepsJson: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
private data class LocalProjectData(
    val id: String,
    val ownerUserId: String = "local_guest",
    val title: String,
    val sourceUrl: String? = null,
    val localVideoPath: String? = null,
    val exportedVideoPath: String? = null,
    val localThumbnailPath: String? = null,
    val originalTranscript: String? = null,
    val burmeseScript: String? = null,
    val hookHeadline: String? = null,
    val voiceProfile: String = "Burmese Storytelling",
    val aspectRatio: String = "9:16",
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
    val status: String = "DRAFT",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
private data class LocalVipKeyData(
    val code: String,
    val tier: String = VipTier.VIP_V1.id,
    val durationDays: Int = 30,
    val status: String = VipKeyStatus.ACTIVE.name,
    val expiresAtMs: Long = 0L,
    val note: String = "",
    val createdByEmail: String = "",
    val createdAtMs: Long = 0L,
    val redeemedByUid: String = "",
    val redeemedByEmail: String = "",
    val redeemedAtMs: Long = 0L
) {
    fun toVipKeyRecord(): VipKeyRecord = VipKeyRecord(
        id = code,
        code = code,
        tier = tier,
        durationDays = durationDays,
        status = status,
        expiresAtMs = expiresAtMs,
        note = note,
        createdByEmail = createdByEmail,
        createdAtMs = createdAtMs,
        redeemedByUid = redeemedByUid,
        redeemedByEmail = redeemedByEmail,
        redeemedAtMs = redeemedAtMs
    )
}

private fun VipKeyRecord.toLocalVipKey(): LocalVipKeyData = LocalVipKeyData(
    code = code,
    tier = tier,
    durationDays = durationDays,
    status = status,
    expiresAtMs = expiresAtMs,
    note = note,
    createdByEmail = createdByEmail,
    createdAtMs = createdAtMs,
    redeemedByUid = redeemedByUid,
    redeemedByEmail = redeemedByEmail,
    redeemedAtMs = redeemedAtMs
)

@Serializable
private data class LocalVipEntitlementData(
    val id: String = "",
    val userId: String = "",
    val email: String = "",
    val vipTier: String = VipTier.FREE.id,
    val activatedAtMs: Long = 0L,
    val vipExpiresAtMs: Long = 0L,
    val dailyCreditAllocation: Int = 0,
    val remainingCredits: Int = 0,
    val lastCreditResetDate: String = "",
    val vipActivationSource: String = VipActivationSource.NONE.name,
    val vipKeyCode: String = "",
    val activatedByEmail: String = "",
    val note: String = "",
    val updatedAtMs: Long = 0L
) {
    fun toVipEntitlement(): VipEntitlement = VipEntitlement(
        id = id.ifBlank { userId },
        userId = userId,
        email = email,
        vipTier = vipTier,
        activatedAtMs = activatedAtMs,
        vipExpiresAtMs = vipExpiresAtMs,
        dailyCreditAllocation = dailyCreditAllocation,
        remainingCredits = remainingCredits,
        lastCreditResetDate = lastCreditResetDate,
        vipActivationSource = vipActivationSource,
        vipKeyCode = vipKeyCode,
        activatedByEmail = activatedByEmail,
        note = note,
        updatedAtMs = updatedAtMs
    )
}

private fun VipEntitlement.toLocalVipEntitlement(): LocalVipEntitlementData = LocalVipEntitlementData(
    id = id.ifBlank { userId },
    userId = userId,
    email = email,
    vipTier = vipTier,
    activatedAtMs = activatedAtMs,
    vipExpiresAtMs = vipExpiresAtMs,
    dailyCreditAllocation = dailyCreditAllocation,
    remainingCredits = remainingCredits,
    lastCreditResetDate = lastCreditResetDate,
    vipActivationSource = vipActivationSource,
    vipKeyCode = vipKeyCode,
    activatedByEmail = activatedByEmail,
    note = note,
    updatedAtMs = updatedAtMs
)

@Serializable
private data class LocalStudioStore(
    val profile: LocalProfileData = LocalProfileData(),
    val sessions: List<LocalSessionData> = emptyList(),
    val messages: List<LocalMessageData> = emptyList(),
    val projects: List<LocalProjectData> = emptyList(),
    val sharedLinks: List<SharedMessageLink> = emptyList(),
    val dailyUsageByOwnerAndDate: Map<String, DailyUsageRecord> = emptyMap(),
    val vipKeys: Map<String, LocalVipKeyData> = emptyMap(),
    val vipEntitlementsByUid: Map<String, LocalVipEntitlementData> = emptyMap(),
    val vipEntitlementsByEmail: Map<String, LocalVipEntitlementData> = emptyMap()
)

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
        appContext = context.applicationContext
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val localMutex = Mutex()
    private val localStoreFlow = MutableStateFlow(loadLocalStoreFromDisk())

    private fun isLocalMode(targetUserId: String? = null): Boolean {
        if (targetUserId == LOCAL_GUEST_UID) return true
        return auth.currentUser == null
    }

    private fun localCacheFile(): File? =
        appContext?.let { File(it.filesDir, "local_byok_studio_store.json") }

    private fun loadLocalStoreFromDisk(): LocalStudioStore {
        val file = localCacheFile() ?: return LocalStudioStore()
        if (!file.exists()) return LocalStudioStore()
        return runCatching {
            json.decodeFromString<LocalStudioStore>(file.readText())
        }.getOrDefault(LocalStudioStore())
    }

    private suspend fun mutateLocalStore(transform: (LocalStudioStore) -> LocalStudioStore) {
        localMutex.withLock {
            val next = transform(localStoreFlow.value)
            localStoreFlow.value = next
            withContext(Dispatchers.IO) {
                localCacheFile()?.writeText(json.encodeToString(next))
            }
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    UserProfile(
                        id = LOCAL_GUEST_UID,
                        userId = LOCAL_GUEST_UID,
                        greetingName = store.profile.greetingName,
                        preferredMode = store.profile.preferredMode,
                        preferredModel = store.profile.preferredModel,
                        preferredVoice = store.profile.preferredVoice,
                        preferredAspectRatio = store.profile.preferredAspectRatio,
                        darkThemeMode = store.profile.darkThemeMode,
                        personalPreferences = store.profile.personalPreferences
                    )
                }
            )
            return@flow
        }

        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for profile observation." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, defaultGreetingName: String): Result<Unit> {
        if (isLocalMode(userId)) {
            val safe = defaultGreetingName.trim().ifBlank { "Ko" }.take(60)
            mutateLocalStore { store ->
                if (store.profile.greetingName.isBlank()) {
                    store.copy(profile = store.profile.copy(greetingName = safe))
                } else store
            }
            return Result.success(Unit)
        }

        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val userEmail = resolvePrimaryUserEmail(appContext, auth.currentUser).take(160)
            if (!existing.exists()) {
                val safeGreeting = defaultGreetingName.trim().ifBlank { "Ko" }.take(60)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    if (userEmail.isNotBlank()) put("email", userEmail)
                    put("greetingName", safeGreeting)
                    put("preferredMode", StudioMode.CHAT.name)
                    put("preferredModel", ByokSettings.DEFAULT_GEMINI_MODEL)
                    put("preferredVoice", "Burmese Storytelling")
                    put("preferredAspectRatio", "9:16")
                    put("darkThemeMode", "SYSTEM")
                    put("personalPreferences", "")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else if (userEmail.isNotBlank() && existing.getString("email").isNullOrBlank()) {
                runCatching {
                    docRef.update(
                        mapOf(
                            "email" to userEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        greetingName: String? = null,
        preferredMode: String? = null,
        preferredModel: String? = null,
        preferredVoice: String? = null,
        preferredAspectRatio: String? = null,
        darkThemeMode: String? = null,
        personalPreferences: String? = null
    ): Result<Unit> {
        if (isLocalMode()) {
            mutateLocalStore { store ->
                store.copy(
                    profile = store.profile.copy(
                        greetingName = greetingName?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
                            ?: store.profile.greetingName,
                        preferredMode = preferredMode ?: store.profile.preferredMode,
                        preferredModel = preferredModel?.take(80) ?: store.profile.preferredModel,
                        preferredVoice = preferredVoice?.take(80) ?: store.profile.preferredVoice,
                        preferredAspectRatio = preferredAspectRatio ?: store.profile.preferredAspectRatio,
                        darkThemeMode = darkThemeMode ?: store.profile.darkThemeMode,
                        personalPreferences = personalPreferences?.trim()?.take(1500)
                            ?: store.profile.personalPreferences
                    )
                )
            }
            return Result.success(Unit)
        }

        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            greetingName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                updates["greetingName"] = it.take(60)
            }
            preferredMode?.let { updates["preferredMode"] = it }
            preferredModel?.let { updates["preferredModel"] = it.take(80) }
            preferredVoice?.let { updates["preferredVoice"] = it.take(80) }
            preferredAspectRatio?.let { updates["preferredAspectRatio"] = it }
            darkThemeMode?.let { updates["darkThemeMode"] = it }
            personalPreferences?.let { updates["personalPreferences"] = it.trim().take(1500) }

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSharedAdminConfig(): Flow<SharedAdminConfig?> = flow {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            emit(null)
            return@flow
        }
        val docRef = db.collection(SharedAdminConfig.CONFIG_COLLECTION)
            .document(SharedAdminConfig.CONFIG_DOC_ID)
        val isAdminNow = isStrictAdminUser(appContext, currentUser)
        val secretFlow: Flow<String> = if (isAdminNow) {
            db.collection(SharedAdminConfig.CONFIG_COLLECTION)
                .document(SharedAdminConfig.ADMIN_SECRETS_DOC_ID)
                .snapshots()
                .map { snap -> snap.getString("telegramBotToken").orEmpty() }
                .onStart { emit("") }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit("")
                }
        } else {
            flowOf("")
        }
        val configFlow: Flow<SharedAdminConfig?> = docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) return@map null
                val enabledRaw = (snapshot.get("enabledProviders") as? Map<*, *>)
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        val boolVal = v as? Boolean ?: return@mapNotNull null
                        key to boolVal
                    }?.toMap().orEmpty()
                    val allowZeroKey = enabledRaw[SharedAdminConfig.ZERO_KEY_META_FLAG] ?: true
                    val allowProChat = enabledRaw[SharedAdminConfig.GOV_PRO_CHAT_FLAG] ?: true
                    val allowMakeCode = enabledRaw[SharedAdminConfig.GOV_MAKECODE_FLAG] ?: true
                    val allowImageGen = enabledRaw[SharedAdminConfig.GOV_IMAGE_GEN_FLAG] ?: true
                    val allowBurmeseRecap = enabledRaw[SharedAdminConfig.GOV_BURMESE_RECAP_FLAG] ?: true
                    val allowVideoWorkflows = enabledRaw[SharedAdminConfig.GOV_VIDEO_WORKFLOWS_FLAG] ?: true
                    val sharedRuncrateEnabled = enabledRaw[SharedAdminConfig.RUNCRATE_ENABLED_FLAG] ?: true
                    val telegramBotEnabled = enabledRaw[SharedAdminConfig.TELEGRAM_BOT_ENABLED_FLAG] ?: false
                    val telegramAllowVisionEdit = enabledRaw[SharedAdminConfig.TELEGRAM_VISION_FLAG] ?: true
                    val telegramAllowCreativeTools = enabledRaw[SharedAdminConfig.TELEGRAM_CREATIVE_FLAG] ?: true
                    val telegramAllowExtraction = enabledRaw[SharedAdminConfig.TELEGRAM_EXTRACT_FLAG] ?: true
                    val telegramAllowVoiceAudio = enabledRaw[SharedAdminConfig.TELEGRAM_VOICE_FLAG] ?: true
                    val telegramAllowMusic = enabledRaw[SharedAdminConfig.TELEGRAM_MUSIC_FLAG] ?: true
                    val autoModelRoutingEnabled = enabledRaw[SharedAdminConfig.AUTO_MODEL_ROUTING_FLAG] ?: true
                    val cleanEnabled = enabledRaw.filterKeys { !it.startsWith("__") }

                    val modelsRaw = (snapshot.get("defaultModelOverrides") as? Map<*, *>)
                        ?.mapNotNull { (k, v) ->
                            val key = k as? String ?: return@mapNotNull null
                            val strVal = v as? String ?: return@mapNotNull null
                            key to strVal
                        }?.toMap().orEmpty()
                    val makeCodeInstructions = modelsRaw[SharedAdminConfig.MAKECODE_INSTRUCTIONS_META].orEmpty()
                    val sharedRuncrateUrl = modelsRaw[SharedAdminConfig.RUNCRATE_URL_META]
                        ?.takeIf { it.isNotBlank() }
                        ?: com.example.data.model.McpServerConfig.RUNCRATE_URL
                    val sharedRuncrateToken = modelsRaw[SharedAdminConfig.RUNCRATE_TOKEN_META].orEmpty()
                    val providerEndpoints = modelsRaw
                        .filterKeys { it.startsWith(SharedAdminConfig.ENDPOINT_PREFIX) }
                        .mapKeys { (k, _) -> k.removePrefix(SharedAdminConfig.ENDPOINT_PREFIX) }
                        .filterValues { it.isNotBlank() }
                    val customModelsByProvider = modelsRaw
                        .filterKeys { it.startsWith(SharedAdminConfig.CUSTOM_MODELS_PREFIX) }
                        .mapKeys { (k, _) -> k.removePrefix(SharedAdminConfig.CUSTOM_MODELS_PREFIX) }
                        .mapValues { (_, rawList) ->
                            rawList.split('\n', ',')
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .distinct()
                        }
                        .filterValues { it.isNotEmpty() }
                    val preferredImageProvider = modelsRaw[SharedAdminConfig.PREFERRED_IMAGE_PROVIDER_META].orEmpty()
                    val preferredImageKeyId = modelsRaw[SharedAdminConfig.PREFERRED_IMAGE_KEY_ID_META].orEmpty()
                    val preferredImageModel = modelsRaw[SharedAdminConfig.PREFERRED_IMAGE_MODEL_META].orEmpty()
                    val preferredVideoProvider = modelsRaw[SharedAdminConfig.PREFERRED_VIDEO_PROVIDER_META].orEmpty()
                    val preferredVideoKeyId = modelsRaw[SharedAdminConfig.PREFERRED_VIDEO_KEY_ID_META].orEmpty()
                    val preferredVideoModel = modelsRaw[SharedAdminConfig.PREFERRED_VIDEO_MODEL_META].orEmpty()
                    val sharedMcpJson = snapshot.getString("sharedMcpServersJson")
                        ?.takeIf { it.isNotBlank() }
                        ?: modelsRaw[SharedAdminConfig.SHARED_MCP_SERVERS_META].orEmpty()
                    val sharedMcpServers = runCatching {
                        if (sharedMcpJson.isBlank()) emptyList()
                        else json.decodeFromString<List<com.example.data.model.McpServerConfig>>(sharedMcpJson)
                    }.getOrDefault(emptyList())
                    val geminiAgentId = modelsRaw[SharedAdminConfig.GEMINI_AGENT_ID_META]
                        ?.takeIf { it.isNotBlank() } ?: "antigravity-preview-09-2026"
                    val geminiAgentBaseAgent = modelsRaw[SharedAdminConfig.GEMINI_AGENT_BASE_META]
                        ?.takeIf { it.isNotBlank() } ?: "antigravity-preview-09-2026"
                    val geminiAgentSystemInstruction = modelsRaw[SharedAdminConfig.GEMINI_AGENT_SYSTEM_META].orEmpty()
                    val geminiAgentWorkspaceMarkdown = modelsRaw[SharedAdminConfig.GEMINI_AGENT_AGENTS_MD_META].orEmpty()
                    val geminiAgentRepoUrl = modelsRaw[SharedAdminConfig.GEMINI_AGENT_REPO_META].orEmpty()
                    val googleWorkspaceOAuthClientId = modelsRaw[SharedAdminConfig.GOOGLE_WORKSPACE_OAUTH_CLIENT_ID_META].orEmpty()
                    val googleWorkspaceRedirectUri = com.example.data.repository.GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(
                        modelsRaw[SharedAdminConfig.GOOGLE_WORKSPACE_REDIRECT_URI_META].orEmpty()
                    )
                    val loginBackgroundVideoUrl = modelsRaw[SharedAdminConfig.LOGIN_BG_VIDEO_URL_META].orEmpty()
                    val telegramBotToken = ""
                    val telegramBotUsername = modelsRaw[SharedAdminConfig.TELEGRAM_BOT_USERNAME_META].orEmpty()
                    val vipPlansJson = modelsRaw[SharedAdminConfig.VIP_PLANS_CONFIG_META].orEmpty()
                    val vipPlans = runCatching {
                        if (vipPlansJson.isBlank()) VipMembershipPolicy.defaultPlans()
                        else VipMembershipPolicy.sanitizePlans(json.decodeFromString<List<VipPlanConfig>>(vipPlansJson))
                    }.getOrDefault(VipMembershipPolicy.defaultPlans())
                    val myanmarPaymentJson = modelsRaw[SharedAdminConfig.MYANMAR_PAYMENT_CONFIG_META].orEmpty()
                    val myanmarPaymentConfig = runCatching {
                        if (myanmarPaymentJson.isBlank()) MyanmarPaymentConfig()
                        else json.decodeFromString<MyanmarPaymentConfig>(myanmarPaymentJson)
                    }.getOrDefault(MyanmarPaymentConfig()).effectiveWithDefaults()
                    val cleanModels = modelsRaw.filterKeys { !it.startsWith("__") }

                    val poolsJson = snapshot.getString("sharedKeyPoolsJson").orEmpty()
                    val poolsMap = runCatching {
                        if (poolsJson.isBlank()) emptyMap()
                        else json.decodeFromString<Map<String, List<ApiKeyEntry>>>(poolsJson)
                    }.getOrDefault(emptyMap())
                    SharedAdminConfig(
                        allowZeroKeyUserAccess = allowZeroKey,
                        allowProChat = allowProChat,
                        allowMakeCode = allowMakeCode,
                        allowImageGeneration = allowImageGen,
                        allowBurmeseRecap = allowBurmeseRecap,
                        allowVideoWorkflows = allowVideoWorkflows,
                        autoModelRoutingEnabled = autoModelRoutingEnabled,
                        makeCodeInstructions = makeCodeInstructions,
                        sharedRuncrateEnabled = sharedRuncrateEnabled,
                        sharedRuncrateUrl = sharedRuncrateUrl,
                        sharedRuncrateToken = sharedRuncrateToken,
                        providerEndpoints = providerEndpoints,
                        customModelsByProvider = customModelsByProvider,
                        preferredImageProvider = preferredImageProvider,
                        preferredImageKeyId = preferredImageKeyId,
                        preferredImageModel = preferredImageModel,
                        preferredVideoProvider = preferredVideoProvider,
                        preferredVideoKeyId = preferredVideoKeyId,
                        preferredVideoModel = preferredVideoModel,
                        sharedMcpServers = sharedMcpServers,
                        geminiAgentId = geminiAgentId,
                        geminiAgentBaseAgent = geminiAgentBaseAgent,
                        geminiAgentSystemInstruction = geminiAgentSystemInstruction,
                        geminiAgentWorkspaceMarkdown = geminiAgentWorkspaceMarkdown,
                        geminiAgentRepoUrl = geminiAgentRepoUrl,
                        googleWorkspaceOAuthClientId = googleWorkspaceOAuthClientId,
                        googleWorkspaceRedirectUri = googleWorkspaceRedirectUri,
                        loginBackgroundVideoUrl = loginBackgroundVideoUrl,
                        telegramBotToken = telegramBotToken,
                        telegramBotEnabled = telegramBotEnabled,
                        telegramBotUsername = telegramBotUsername,
                        telegramAllowVisionEdit = telegramAllowVisionEdit,
                        telegramAllowCreativeTools = telegramAllowCreativeTools,
                        telegramAllowExtraction = telegramAllowExtraction,
                        telegramAllowVoiceAudio = telegramAllowVoiceAudio,
                        telegramAllowMusic = telegramAllowMusic,
                        vipPlans = vipPlans,
                        myanmarPaymentConfig = myanmarPaymentConfig,
                        enabledProviders = cleanEnabled,
                        sharedKeyPools = poolsMap,
                        defaultModelOverrides = cleanModels,
                        updatedByEmail = snapshot.getString("updatedByEmail").orEmpty(),
                        updatedAtMs = snapshot.getLong("updatedAtMs") ?: 0L
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        emitAll(
            combine(configFlow, secretFlow) { cfg, adminSecretToken ->
                if (cfg == null) null
                else if (isAdminNow && adminSecretToken.isNotBlank()) {
                    cfg.copy(telegramBotToken = adminSecretToken)
                } else cfg
            }
        )
    }

    suspend fun saveSharedAdminConfig(config: SharedAdminConfig): Result<Unit> {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return Result.failure(IllegalStateException("Admin permission strictly requires an authorized Admin Google account."))
        }
        val docPath = "${SharedAdminConfig.CONFIG_COLLECTION}/${SharedAdminConfig.CONFIG_DOC_ID}"
        return try {
            val serializedPools = json.encodeToString(config.sharedKeyPools).take(31500)
            val encodedProviders = config.enabledProviders.filterKeys { !it.startsWith("__") }.toMutableMap().apply {
                put(SharedAdminConfig.ZERO_KEY_META_FLAG, config.allowZeroKeyUserAccess)
                put(SharedAdminConfig.GOV_PRO_CHAT_FLAG, config.allowProChat)
                put(SharedAdminConfig.GOV_MAKECODE_FLAG, config.allowMakeCode)
                put(SharedAdminConfig.GOV_IMAGE_GEN_FLAG, config.allowImageGeneration)
                put(SharedAdminConfig.GOV_BURMESE_RECAP_FLAG, config.allowBurmeseRecap)
                put(SharedAdminConfig.GOV_VIDEO_WORKFLOWS_FLAG, config.allowVideoWorkflows)
                put(SharedAdminConfig.RUNCRATE_ENABLED_FLAG, config.sharedRuncrateEnabled)
                put(SharedAdminConfig.TELEGRAM_BOT_ENABLED_FLAG, config.telegramBotEnabled)
                put(SharedAdminConfig.TELEGRAM_VISION_FLAG, config.telegramAllowVisionEdit)
                put(SharedAdminConfig.TELEGRAM_CREATIVE_FLAG, config.telegramAllowCreativeTools)
                put(SharedAdminConfig.TELEGRAM_EXTRACT_FLAG, config.telegramAllowExtraction)
                put(SharedAdminConfig.TELEGRAM_VOICE_FLAG, config.telegramAllowVoiceAudio)
                put(SharedAdminConfig.TELEGRAM_MUSIC_FLAG, config.telegramAllowMusic)
                put(SharedAdminConfig.AUTO_MODEL_ROUTING_FLAG, config.autoModelRoutingEnabled)
            }
            val encodedModels = config.defaultModelOverrides.filterKeys { !it.startsWith("__") }.toMutableMap().apply {
                val cleanInstructions = config.makeCodeInstructions.trim().take(2500)
                if (cleanInstructions.isNotEmpty()) {
                    put(SharedAdminConfig.MAKECODE_INSTRUCTIONS_META, cleanInstructions)
                }
                put(SharedAdminConfig.RUNCRATE_URL_META, config.sharedRuncrateUrl.trim())
                if (config.sharedRuncrateToken.isNotBlank()) {
                    put(SharedAdminConfig.RUNCRATE_TOKEN_META, config.sharedRuncrateToken.trim())
                }
                config.providerEndpoints.forEach { (provName, endpoint) ->
                    val clean = endpoint.trim()
                    if (clean.isNotEmpty()) {
                        put("${SharedAdminConfig.ENDPOINT_PREFIX}$provName", clean)
                    }
                }
                config.customModelsByProvider.forEach { (provName, customList) ->
                    val cleanList = customList.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    if (cleanList.isNotEmpty()) {
                        put(
                            "${SharedAdminConfig.CUSTOM_MODELS_PREFIX}$provName",
                            cleanList.joinToString("\n").take(2500)
                        )
                    }
                }
                if (config.preferredImageProvider.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_IMAGE_PROVIDER_META, config.preferredImageProvider.trim())
                }
                if (config.preferredImageKeyId.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_IMAGE_KEY_ID_META, config.preferredImageKeyId.trim())
                }
                if (config.preferredImageModel.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_IMAGE_MODEL_META, config.preferredImageModel.trim())
                }
                if (config.preferredVideoProvider.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_VIDEO_PROVIDER_META, config.preferredVideoProvider.trim())
                }
                if (config.preferredVideoKeyId.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_VIDEO_KEY_ID_META, config.preferredVideoKeyId.trim())
                }
                if (config.preferredVideoModel.isNotBlank()) {
                    put(SharedAdminConfig.PREFERRED_VIDEO_MODEL_META, config.preferredVideoModel.trim())
                }
                if (config.geminiAgentId.isNotBlank()) {
                    put(SharedAdminConfig.GEMINI_AGENT_ID_META, config.geminiAgentId.trim())
                }
                if (config.geminiAgentBaseAgent.isNotBlank()) {
                    put(SharedAdminConfig.GEMINI_AGENT_BASE_META, config.geminiAgentBaseAgent.trim())
                }
                if (config.geminiAgentSystemInstruction.isNotBlank()) {
                    put(SharedAdminConfig.GEMINI_AGENT_SYSTEM_META, config.geminiAgentSystemInstruction.trim().take(2000))
                }
                if (config.geminiAgentWorkspaceMarkdown.isNotBlank()) {
                    put(SharedAdminConfig.GEMINI_AGENT_AGENTS_MD_META, config.geminiAgentWorkspaceMarkdown.trim().take(2500))
                }
                if (config.geminiAgentRepoUrl.isNotBlank()) {
                    put(SharedAdminConfig.GEMINI_AGENT_REPO_META, config.geminiAgentRepoUrl.trim().take(500))
                }
                if (config.googleWorkspaceOAuthClientId.isNotBlank()) {
                    put(SharedAdminConfig.GOOGLE_WORKSPACE_OAUTH_CLIENT_ID_META, config.googleWorkspaceOAuthClientId.trim().take(240))
                }
                val canonicalRedirect = com.example.data.repository.GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(
                    config.googleWorkspaceRedirectUri
                )
                put(SharedAdminConfig.GOOGLE_WORKSPACE_REDIRECT_URI_META, canonicalRedirect)
                if (config.loginBackgroundVideoUrl.isNotBlank()) {
                    put(SharedAdminConfig.LOGIN_BG_VIDEO_URL_META, config.loginBackgroundVideoUrl.trim().take(600))
                }
                if (config.telegramBotUsername.isNotBlank()) {
                    put(SharedAdminConfig.TELEGRAM_BOT_USERNAME_META, config.telegramBotUsername.trim().take(120))
                }
                // Never persist telegramBotToken in the user-readable studio_admin doc
                remove(SharedAdminConfig.TELEGRAM_BOT_TOKEN_META)
                val sanitizedVipPlans = VipMembershipPolicy.sanitizePlans(config.vipPlans)
                put(SharedAdminConfig.VIP_PLANS_CONFIG_META, json.encodeToString(sanitizedVipPlans).take(12000))
                put(
                    SharedAdminConfig.MYANMAR_PAYMENT_CONFIG_META,
                    json.encodeToString(config.myanmarPaymentConfig.effectiveWithDefaults()).take(48000)
                )
            }
            val adminEmail = com.example.core.resolveAllUserEmails(appContext, user)
                .firstOrNull { SharedAdminConfig.isAdminEmail(it) }
                ?: resolvePrimaryUserEmail(appContext, user).ifBlank { SharedAdminConfig.ADMIN_EMAIL }
            val serializedMcp = json.encodeToString(config.sharedMcpServers).take(24000)
            val nowMs = System.currentTimeMillis()
            val payload = mapOf(
                "enabledProviders" to encodedProviders,
                "defaultModelOverrides" to encodedModels,
                "sharedKeyPoolsJson" to serializedPools,
                "sharedMcpServersJson" to serializedMcp,
                "updatedByEmail" to adminEmail,
                "updatedAtMs" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val secretPayload = buildMap<String, Any> {
                if (config.telegramBotToken.isNotBlank()) {
                    put("telegramBotToken", config.telegramBotToken.trim().take(256))
                }
                put("updatedByEmail", adminEmail)
                put("updatedAtMs", nowMs)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            // Write both config documents atomically in a single WriteBatch
            val batch = db.batch()
            val configRef = db.collection(SharedAdminConfig.CONFIG_COLLECTION)
                .document(SharedAdminConfig.CONFIG_DOC_ID)
            val secretsRef = db.collection(SharedAdminConfig.CONFIG_COLLECTION)
                .document(SharedAdminConfig.ADMIN_SECRETS_DOC_ID)
            batch.set(configRef, payload)
            batch.set(secretsRef, secretPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    data class AdminDashboardSnapshot(
        val users: List<AdminUserSummary>,
        val activeVipAccounts: List<VipEntitlement>,
        val paymentRequests: List<VipPaymentRequest>,
        val vipKeys: List<VipKeyRecord>
    )

    suspend fun fetchAdminDashboardData(
        usersLimit: Long = 50L,
        entitlementsLimit: Long = 100L,
        paymentRequestsLimit: Long = 40L,
        vipKeysLimit: Long = 80L
    ): Result<AdminDashboardSnapshot> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(
                IllegalStateException("Admin Control is restricted strictly to authorized Admin Google accounts.")
            )
        }
        try {
            // Read each collection exactly ONCE instead of duplicating users/entitlements scans
            val usersSnap = db.collection("users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(usersLimit.coerceIn(1L, 200L))
                .get()
                .await()
            val uidEntDocs = runCatching {
                db.collection("vip_entitlements")
                    .limit(entitlementsLimit.coerceIn(1L, 300L))
                    .get()
                    .await()
                    .documents
            }.getOrDefault(emptyList())
            val emailEntDocs = runCatching {
                db.collection("vip_email_entitlements")
                    .limit(entitlementsLimit.coerceIn(1L, 300L))
                    .get()
                    .await()
                    .documents
            }.getOrDefault(emptyList())
            val paymentReqs = runCatching {
                db.collection("vip_payment_requests")
                    .orderBy("createdAtMs", Query.Direction.DESCENDING)
                    .limit(paymentRequestsLimit.coerceIn(1L, 120L))
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            }.getOrDefault(emptyList())
            val remoteKeys = runCatching {
                db.collection("vip_keys")
                    .orderBy("createdAtMs", Query.Direction.DESCENDING)
                    .limit(vipKeysLimit.coerceIn(1L, 200L))
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipKeyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            }.getOrDefault(emptyList())

            val userEmailByUid = mutableMapOf<String, String>()
            usersSnap.documents.forEach { doc ->
                val uid = doc.getString("userId") ?: doc.id
                val normEmail = VipMembershipPolicy.normalizeEmail(doc.getString("email").orEmpty())
                if (normEmail.isNotBlank()) userEmailByUid[uid] = normEmail
            }

            val remoteUidEnts = uidEntDocs.mapNotNull { doc ->
                doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { ent ->
                        val email = VipMembershipPolicy.normalizeEmail(ent.email.ifBlank { userEmailByUid[doc.id].orEmpty() })
                        ent.copy(id = doc.id, userId = doc.id, email = email)
                    }
            }
            val remoteEmailEnts = emailEntDocs.mapNotNull { doc ->
                doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { ent ->
                        ent.copy(
                            id = doc.id,
                            userId = ent.userId.ifBlank { doc.id },
                            email = VipMembershipPolicy.normalizeEmail(ent.email)
                        )
                    }
            }
            val entMap = remoteUidEnts.associateBy { it.userId }
            val emailEntMap = remoteEmailEnts.filter { it.email.isNotBlank() }.associateBy { it.email }

            val usersList = usersSnap.documents.mapNotNull { doc ->
                val uid = doc.getString("userId") ?: doc.id
                val email = doc.getString("email").orEmpty()
                val normEmail = VipMembershipPolicy.normalizeEmail(email)
                val ent = selectAuthoritativeEntitlement(
                    fallbackUid = uid,
                    fallbackEmail = normEmail,
                    candidates = listOf(entMap[uid], emailEntMap[normEmail])
                )
                AdminUserSummary(
                    uid = uid,
                    email = email,
                    greetingName = doc.getString("greetingName") ?: "User",
                    preferredMode = doc.getString("preferredMode") ?: StudioMode.CHAT.name,
                    preferredModel = doc.getString("preferredModel") ?: ByokSettings.DEFAULT_GEMINI_MODEL,
                    personalPreferences = doc.getString("personalPreferences").orEmpty(),
                    updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                    vipTier = ent.effectiveTier(),
                    vipExpiresAtMs = ent.vipExpiresAtMs,
                    vipActivationSource = ent.vipActivationSource
                )
            }

            val storeSnap = localStoreFlow.value
            val activeAccounts = buildActiveVipAccountsList(
                remoteUidEnts = remoteUidEnts,
                remoteEmailEnts = remoteEmailEnts,
                localUidEnts = storeSnap.vipEntitlementsByUid.values.map { it.toVipEntitlement() },
                localEmailEnts = storeSnap.vipEntitlementsByEmail.values.map { it.toVipEntitlement() }
            )

            val mergedByCode = linkedMapOf<String, VipKeyRecord>()
            storeSnap.vipKeys.values.forEach { local -> mergedByCode[local.code] = local.toVipKeyRecord() }
            remoteKeys.forEach { rem ->
                val code = rem.code.ifBlank { rem.id }
                mergedByCode[code] = rem.copy(id = code, code = code)
            }
            mutateLocalStore { store ->
                store.copy(vipKeys = mergedByCode.mapValues { it.value.toLocalVipKey() })
            }

            Result.success(
                AdminDashboardSnapshot(
                    users = usersList,
                    activeVipAccounts = activeAccounts,
                    paymentRequests = paymentReqs,
                    vipKeys = mergedByCode.values.sortedByDescending { it.createdAtMs }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "admin_dashboard")
            Result.failure(e)
        }
    }

    suspend fun fetchUsersForAdmin(
        pageSize: Long = 50L,
        startAfter: DocumentSnapshot? = null
    ): Result<List<AdminUserSummary>> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(
                IllegalStateException("Admin Control is restricted strictly to authorized Admin Google accounts.")
            )
        }
        try {
            var query = db.collection("users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(pageSize.coerceIn(1L, 100L))
            if (startAfter != null) query = query.startAfter(startAfter)
            val snap = query.get().await()
            val entMap = runCatching {
                db.collection("vip_entitlements").limit(100).get().await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { doc.id to it }
                    }
                    .toMap()
            }.getOrDefault(emptyMap())
            val emailEntMap = runCatching {
                db.collection("vip_email_entitlements").limit(100).get().await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { ent ->
                                val normEmail = VipMembershipPolicy.normalizeEmail(ent.email)
                                if (normEmail.isNotBlank()) normEmail to ent else null
                            }
                    }
                    .toMap()
            }.getOrDefault(emptyMap())
            val list = snap.documents.mapNotNull { doc ->
                val uid = doc.getString("userId") ?: doc.id
                val email = doc.getString("email").orEmpty()
                val normEmail = VipMembershipPolicy.normalizeEmail(email)
                val name = doc.getString("greetingName") ?: "User"
                val mode = doc.getString("preferredMode") ?: StudioMode.CHAT.name
                val model = doc.getString("preferredModel") ?: ByokSettings.DEFAULT_GEMINI_MODEL
                val prefs = doc.getString("personalPreferences").orEmpty()
                val updated = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                val ent = selectAuthoritativeEntitlement(
                    fallbackUid = uid,
                    fallbackEmail = normEmail,
                    candidates = listOf(entMap[uid], emailEntMap[normEmail])
                )
                AdminUserSummary(
                    uid = uid,
                    email = email,
                    greetingName = name,
                    preferredMode = mode,
                    preferredModel = model,
                    personalPreferences = prefs,
                    updatedAtMs = updated,
                    vipTier = ent.effectiveTier(),
                    vipExpiresAtMs = ent.vipExpiresAtMs,
                    vipActivationSource = ent.vipActivationSource
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    private fun selectAuthoritativeEntitlement(
        fallbackUid: String,
        fallbackEmail: String,
        candidates: List<VipEntitlement?>
    ): VipEntitlement {
        val valid = candidates.filterNotNull()
        if (valid.isEmpty()) {
            return VipEntitlement(
                id = fallbackUid,
                userId = fallbackUid,
                email = fallbackEmail,
                vipTier = VipTier.FREE.id
            )
        }
        return valid.maxWith(
            compareBy<VipEntitlement> { it.updatedAtMs }
                .thenBy { if (it.effectiveTier() != VipTier.FREE) 1 else 0 }
                .thenBy { it.effectiveTier().ordinal }
                .thenBy { it.vipExpiresAtMs }
        )
    }

    fun observeVipEntitlement(userId: String): Flow<VipEntitlement> = flow {
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    store.vipEntitlementsByUid[LOCAL_GUEST_UID]?.toVipEntitlement()
                        ?: VipEntitlement(userId = LOCAL_GUEST_UID, vipTier = VipTier.FREE.id)
                }
            )
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for VIP observation." }
        val normalizedEmail = VipMembershipPolicy.normalizeEmail(
            resolvePrimaryUserEmail(appContext, auth.currentUser)
        )
        val emailDocId = VipMembershipPolicy.emailEntitlementDocId(normalizedEmail)
        val docRef = db.collection("vip_entitlements").document(uid)
        val uidFlow: Flow<VipEntitlement?> = docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .onStart { emit(null) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.GET, docRef.path)
                }
                emit(null)
            }

        val emailFlow: Flow<VipEntitlement?> = if (emailDocId.isNotBlank()) {
            val emailRef = db.collection("vip_email_entitlements").document(emailDocId)
            emailRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onStart { emit(null) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        } else {
            flowOf(null)
        }

        emitAll(
            combine(uidFlow, emailFlow, localStoreFlow) { uidEnt, emailEnt, store ->
                val localUid = store.vipEntitlementsByUid[uid]?.toVipEntitlement()
                val localEmail = if (normalizedEmail.isNotBlank()) {
                    store.vipEntitlementsByEmail[normalizedEmail]?.toVipEntitlement()
                } else null
                selectAuthoritativeEntitlement(
                    fallbackUid = uid,
                    fallbackEmail = normalizedEmail,
                    candidates = listOf(uidEnt, emailEnt, localUid, localEmail)
                )
            }
        )
    }

    fun observeUserPaymentRequests(
        userId: String,
        limit: Long = 20L
    ): Flow<List<VipPaymentRequest>> = flow {
        if (isLocalMode(userId)) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for VIP payment requests." }
        emitAll(
            db.collection("vip_payment_requests")
                .whereEqualTo("userId", uid)
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1L, 50L))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onStart { emit(emptyList()) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "vip_payment_requests")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeDailyUsage(userId: String): Flow<DailyUsageRecord> = flow {
        val today = VipMembershipPolicy.todayDateKey()
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    store.dailyUsageByOwnerAndDate["$LOCAL_GUEST_UID|$today"]
                        ?: DailyUsageRecord(dateKey = today)
                }
            )
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for usage quota observation." }
        val docRef = db.collection("users").document(uid).collection("usage_quotas").document(today)
        val remoteFlow = docRef.snapshots()
            .map { snap ->
                if (!snap.exists()) DailyUsageRecord(dateKey = today)
                else DailyUsageRecord(
                    dateKey = snap.getString("dateKey") ?: today,
                    chatCount = (snap.get("chatCount") as? Number)?.toInt() ?: 0,
                    voiceCount = (snap.get("voiceCount") as? Number)?.toInt() ?: 0,
                    videoCount = (snap.get("videoCount") as? Number)?.toInt() ?: 0,
                    recapCount = (snap.get("recapCount") as? Number)?.toInt() ?: 0
                )
            }
            .onStart { emit(DailyUsageRecord(dateKey = today)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(DailyUsageRecord(dateKey = today))
            }
        emitAll(
            combine(remoteFlow, localStoreFlow) { rem, store ->
                val loc = store.dailyUsageByOwnerAndDate["$uid|$today"] ?: DailyUsageRecord(dateKey = today)
                DailyUsageRecord(
                    dateKey = today,
                    chatCount = maxOf(rem.chatCount, loc.chatCount),
                    voiceCount = maxOf(rem.voiceCount, loc.voiceCount),
                    videoCount = maxOf(rem.videoCount, loc.videoCount),
                    recapCount = maxOf(rem.recapCount, loc.recapCount)
                )
            }
        )
    }

    suspend fun incrementDailyUsage(userId: String, category: UsageCategory) {
        if (category == UsageCategory.IMAGE) return
        val owner = if (isLocalMode(userId)) LOCAL_GUEST_UID else userId
        val today = VipMembershipPolicy.todayDateKey()
        val key = "$owner|$today"
        var updatedRec = DailyUsageRecord(dateKey = today)
        mutateLocalStore { store ->
            val current = store.dailyUsageByOwnerAndDate[key] ?: DailyUsageRecord(dateKey = today)
            updatedRec = when (category) {
                UsageCategory.CHAT -> current.copy(chatCount = current.chatCount + 1)
                UsageCategory.VOICE -> current.copy(voiceCount = current.voiceCount + 1)
                UsageCategory.VIDEO -> current.copy(videoCount = current.videoCount + 1)
                UsageCategory.RECAP -> current.copy(recapCount = current.recapCount + 1)
                UsageCategory.IMAGE -> current
            }
            store.copy(dailyUsageByOwnerAndDate = store.dailyUsageByOwnerAndDate + (key to updatedRec))
        }
        if (isLocalMode(userId)) return
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val docRef = db.collection("users").document(uid).collection("usage_quotas").document(today)
            val payload = mapOf(
                "userId" to uid,
                "dateKey" to today,
                "chatCount" to updatedRec.chatCount,
                "voiceCount" to updatedRec.voiceCount,
                "videoCount" to updatedRec.videoCount,
                "recapCount" to updatedRec.recapCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }
    }

    fun encodeReceiptImageToBase64(uri: Uri): String {
        val ctx = appContext ?: return ""
        return runCatching {
            val rawBytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            val maxDim = 720
            var sample = 1
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return ""
            val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
            val resized = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bmp
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 72, baos)
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= 185_000) encoded else ""
        }.getOrDefault("")
    }

    suspend fun submitVipPaymentRequest(
        requestedTier: VipTier,
        amountMmk: Long,
        paymentMethod: String,
        transactionRef: String,
        receiptBase64: String,
        userNote: String,
        userName: String,
        durationDays: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        val rawRef = transactionRef.trim().take(120)
        val hasReceipt = receiptBase64.isNotBlank()
        if (rawRef.length < 2 && !hasReceipt) {
            return@withContext Result.failure(IllegalArgumentException("Enter a payment transaction ID or attach a payment receipt screenshot."))
        }
        val cleanRef = if (rawRef.length >= 2) rawRef else "RCPT-${System.currentTimeMillis().toString().takeLast(6)}"
        if (requestedTier == VipTier.FREE) {
            return@withContext Result.failure(IllegalArgumentException("Select a VIP tier (Vip v1, Vip v2, or Vip v3)."))
        }
        val currentUser = auth.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Sign in with Google before submitting a VIP payment request."))
        val requestId = "pay_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "vip_payment_requests/$requestId"
        return@withContext try {
            val uid = requireUserId()
            val userEmail = resolvePrimaryUserEmail(appContext, currentUser).take(160)
            val cleanMethod = paymentMethod.takeIf { it in setOf("KBZPay", "WavePay", "Bank Transfer") } ?: "KBZPay"
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail,
                "userName" to userName.trim().ifBlank { "Firechat User" }.take(100),
                "requestedTier" to requestedTier.id,
                "amountMmk" to amountMmk.coerceAtLeast(1_000L),
                "paymentMethod" to cleanMethod,
                "transactionRef" to cleanRef,
                "receiptBase64" to receiptBase64.take(190_000),
                "userNote" to userNote.trim().take(500),
                "status" to VipPaymentRequestStatus.PENDING.name,
                "adminNote" to "",
                "reviewedByEmail" to "",
                "reviewedAtMs" to 0L,
                "grantedDurationDays" to durationDays.coerceIn(1, 3650),
                "createdAtMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("vip_payment_requests").document(requestId).set(payload).await()
            Result.success(requestId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchPaymentRequestsForAdmin(
        pageSize: Long = 40L,
        statusFilter: VipPaymentRequestStatus? = null,
        startAfter: DocumentSnapshot? = null
    ): Result<List<VipPaymentRequest>> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        return@withContext try {
            var query: Query = db.collection("vip_payment_requests")
            if (statusFilter != null) {
                query = query.whereEqualTo("status", statusFilter.name)
            }
            query = query.orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(pageSize.coerceIn(1L, 120L))
            if (startAfter != null) query = query.startAfter(startAfter)
            val snap = query.get().await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(VipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "vip_payment_requests")
            Result.failure(e)
        }
    }

    suspend fun reviewPaymentRequestForAdmin(
        requestId: String,
        approve: Boolean,
        adminNote: String,
        durationDaysOverride: Int? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        val adminEmail = com.example.core.resolveAllUserEmails(appContext, user)
            .firstOrNull { SharedAdminConfig.isAdminEmail(it) }
            ?: resolvePrimaryUserEmail(appContext, user).ifBlank { SharedAdminConfig.ADMIN_EMAIL }
        return@withContext try {
            val reqRef = db.collection("vip_payment_requests").document(requestId)
            var activatedUid = ""
            var activatedEmail = ""
            var activatedEnt: VipEntitlement? = null
            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) {
                    throw IllegalStateException("Payment request not found.")
                }
                val reqObj = reqSnap.toObject(VipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invalid payment request.")
                val nowMs = System.currentTimeMillis()
                val grantedDays = (durationDaysOverride ?: reqObj.grantedDurationDays).coerceIn(1, 3650)
                val nextStatus = if (approve) VipPaymentRequestStatus.APPROVED.name else VipPaymentRequestStatus.REJECTED.name
                val normEmail = VipMembershipPolicy.normalizeEmail(reqObj.userEmail).take(160)
                val emailDocId = if (approve && normEmail.isNotBlank()) VipMembershipPolicy.emailEntitlementDocId(normEmail) else ""
                val entRef = if (approve) db.collection("vip_entitlements").document(reqObj.userId) else null
                val emailRef = if (approve && emailDocId.isNotBlank()) db.collection("vip_email_entitlements").document(emailDocId) else null

                // Perform ALL transaction reads before any writes
                val existingEntSnap = entRef?.let { tx.get(it) }
                val existingEmailSnap = emailRef?.let { tx.get(it) }

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to nextStatus,
                        "adminNote" to adminNote.trim().take(500),
                        "reviewedByEmail" to adminEmail,
                        "reviewedAtMs" to nowMs,
                        "grantedDurationDays" to grantedDays,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (approve && entRef != null && existingEntSnap != null) {
                    val existingExpiry = existingEntSnap.getLong("vipExpiresAtMs") ?: 0L
                    val existingTier = VipTier.fromRaw(existingEntSnap.getString("vipTier"))
                    val requestedTier = VipTier.fromRaw(reqObj.requestedTier)
                    val baseMs = if (existingTier == requestedTier && existingExpiry > nowMs) existingExpiry else nowMs
                    val newExpiryMs = baseMs + grantedDays.toLong() * 86_400_000L
                    val planAlloc = VipMembershipPolicy.planFor(requestedTier, VipMembershipPolicy.defaultPlans()).dailyCreditAllocation
                    val todayKey = VipMembershipPolicy.todayDateKey(nowMs)
                    val resolvedNote = adminNote.trim().ifBlank { "Approved MMK ${reqObj.paymentMethod} (${reqObj.transactionRef})" }.take(500)
                    if (existingEntSnap.exists()) {
                        tx.update(
                            entRef,
                            mapOf(
                                "email" to normEmail,
                                "vipTier" to requestedTier.id,
                                "activatedAtMs" to nowMs,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to VipActivationSource.ADMIN_APPROVAL.name,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            entRef,
                            mapOf(
                                "userId" to reqObj.userId,
                                "email" to normEmail,
                                "vipTier" to requestedTier.id,
                                "activatedAtMs" to nowMs,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to VipActivationSource.ADMIN_APPROVAL.name,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    // Mirror email entitlement atomically inside the SAME transaction
                    if (emailRef != null && existingEmailSnap != null) {
                        if (existingEmailSnap.exists()) {
                            tx.update(
                                emailRef,
                                mapOf(
                                    "vipTier" to requestedTier.id,
                                    "activatedAtMs" to nowMs,
                                    "vipExpiresAtMs" to newExpiryMs,
                                    "dailyCreditAllocation" to planAlloc,
                                    "remainingCredits" to planAlloc,
                                    "lastCreditResetDate" to todayKey,
                                    "vipActivationSource" to VipActivationSource.ADMIN_APPROVAL.name,
                                    "vipKeyCode" to "",
                                    "activatedByEmail" to adminEmail,
                                    "note" to resolvedNote,
                                    "updatedAtMs" to nowMs,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.set(
                                emailRef,
                                mapOf(
                                    "userId" to emailDocId,
                                    "email" to normEmail,
                                    "vipTier" to requestedTier.id,
                                    "activatedAtMs" to nowMs,
                                    "vipExpiresAtMs" to newExpiryMs,
                                    "dailyCreditAllocation" to planAlloc,
                                    "remainingCredits" to planAlloc,
                                    "lastCreditResetDate" to todayKey,
                                    "vipActivationSource" to VipActivationSource.ADMIN_APPROVAL.name,
                                    "vipKeyCode" to "",
                                    "activatedByEmail" to adminEmail,
                                    "note" to resolvedNote,
                                    "updatedAtMs" to nowMs,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    activatedUid = reqObj.userId
                    activatedEmail = normEmail
                    activatedEnt = VipEntitlement(
                        id = reqObj.userId,
                        userId = reqObj.userId,
                        email = normEmail,
                        vipTier = requestedTier.id,
                        activatedAtMs = nowMs,
                        vipExpiresAtMs = newExpiryMs,
                        dailyCreditAllocation = planAlloc,
                        remainingCredits = planAlloc,
                        lastCreditResetDate = todayKey,
                        vipActivationSource = VipActivationSource.ADMIN_APPROVAL.name,
                        vipKeyCode = "",
                        activatedByEmail = adminEmail,
                        note = resolvedNote,
                        updatedAtMs = nowMs
                    )
                }
                Unit
            }.await()
            val mirrored = activatedEnt
            if (approve && mirrored != null) {
                mutateLocalStore { store ->
                    val nextUids = if (activatedUid.isNotBlank()) {
                        store.vipEntitlementsByUid + (activatedUid to mirrored.toLocalVipEntitlement())
                    } else store.vipEntitlementsByUid
                    val nextEmails = if (activatedEmail.isNotBlank()) {
                        store.vipEntitlementsByEmail + (activatedEmail to mirrored.copy(id = activatedEmail).toLocalVipEntitlement())
                    } else store.vipEntitlementsByEmail
                    store.copy(vipEntitlementsByUid = nextUids, vipEntitlementsByEmail = nextEmails)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vip_payment_requests/$requestId")
            Result.failure(e)
        }
    }

    suspend fun fetchVipKeysForAdmin(
        pageSize: Long = 80L,
        statusFilter: VipKeyStatus? = null,
        startAfter: DocumentSnapshot? = null
    ): Result<List<VipKeyRecord>> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        return@withContext try {
            var query: Query = db.collection("vip_keys")
            if (statusFilter != null) {
                query = query.whereEqualTo("status", statusFilter.name)
            }
            query = query.orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(pageSize.coerceIn(1L, 200L))
            if (startAfter != null) query = query.startAfter(startAfter)
            val snap = query.get().await()
            val remoteList = snap.documents.mapNotNull { doc ->
                doc.toObject(VipKeyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            val mergedByCode = linkedMapOf<String, VipKeyRecord>()
            localStoreFlow.value.vipKeys.values.forEach { local ->
                mergedByCode[local.code] = local.toVipKeyRecord()
            }
            remoteList.forEach { rem ->
                val code = rem.code.ifBlank { rem.id }
                mergedByCode[code] = rem.copy(id = code, code = code)
            }
            mutateLocalStore { store ->
                store.copy(vipKeys = mergedByCode.mapValues { it.value.toLocalVipKey() })
            }
            Result.success(mergedByCode.values.sortedByDescending { it.createdAtMs })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "vip_keys")
            val cached = localStoreFlow.value.vipKeys.values.map { it.toVipKeyRecord() }.sortedByDescending { it.createdAtMs }
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    suspend fun generateVipKeyForAdmin(
        tier: VipTier,
        durationDays: Int,
        note: String = "",
        keyValidForDays: Int = 0
    ): Result<VipKeyRecord> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        if (tier == VipTier.FREE) {
            return@withContext Result.failure(IllegalArgumentException("Select VIP v1, VIP v2, or VIP v3 to generate a VIP key."))
        }
        val cleanDays = durationDays.coerceIn(1, 3650)
        val nowMs = System.currentTimeMillis()
        val keyExpiresAtMs = if (keyValidForDays > 0) nowMs + keyValidForDays.toLong() * 86_400_000L else 0L
        val rawHex = UUID.randomUUID().toString().replace("-", "").take(8)
        val code = VipMembershipPolicy.generateFormattedKeyCode(tier, rawHex)
        val adminEmail = com.example.core.resolveAllUserEmails(appContext, user)
            .firstOrNull { SharedAdminConfig.isAdminEmail(it) }
            ?: resolvePrimaryUserEmail(appContext, user).ifBlank { SharedAdminConfig.ADMIN_EMAIL }
        return@withContext try {
            val payload = mapOf(
                "code" to code,
                "tier" to tier.id,
                "durationDays" to cleanDays,
                "status" to VipKeyStatus.ACTIVE.name,
                "expiresAtMs" to keyExpiresAtMs,
                "note" to note.trim().take(300),
                "createdByEmail" to adminEmail,
                "createdAtMs" to nowMs,
                "redeemedByUid" to "",
                "redeemedByEmail" to "",
                "redeemedAtMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("vip_keys").document(code).set(payload).await()
            val created = VipKeyRecord(
                id = code,
                code = code,
                tier = tier.id,
                durationDays = cleanDays,
                status = VipKeyStatus.ACTIVE.name,
                expiresAtMs = keyExpiresAtMs,
                note = note.trim().take(300),
                createdByEmail = adminEmail,
                createdAtMs = nowMs
            )
            mutateLocalStore { store ->
                store.copy(vipKeys = store.vipKeys + (code to created.toLocalVipKey()))
            }
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "vip_keys/$code")
            Result.failure(e)
        }
    }

    suspend fun revokeVipKeyForAdmin(keyCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        val cleanCode = VipMembershipPolicy.normalizeKeyCode(keyCode)
        return@withContext try {
            db.collection("vip_keys").document(cleanCode).update(
                mapOf(
                    "status" to VipKeyStatus.REVOKED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            mutateLocalStore { store ->
                val existing = store.vipKeys[cleanCode] ?: return@mutateLocalStore store
                store.copy(vipKeys = store.vipKeys + (cleanCode to existing.copy(status = VipKeyStatus.REVOKED.name)))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "vip_keys/$cleanCode")
            Result.failure(e)
        }
    }

    suspend fun adminDirectActivateVip(
        targetUserId: String,
        tier: VipTier,
        durationDays: Int,
        note: String = "",
        targetEmail: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        val cleanUid = targetUserId.trim()
        if (cleanUid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Target user ID is required."))
        }
        if (cleanUid.startsWith("em_") || targetEmail.isNotBlank() && cleanUid == VipMembershipPolicy.emailEntitlementDocId(targetEmail)) {
            val resolvedEmail = VipMembershipPolicy.normalizeEmail(targetEmail)
            if (resolvedEmail.isNotBlank()) {
                return@withContext adminDirectActivateVipByEmail(resolvedEmail, tier, durationDays, note).map { Unit }
            }
        }
        val adminEmail = com.example.core.resolveAllUserEmails(appContext, user)
            .firstOrNull { SharedAdminConfig.isAdminEmail(it) }
            ?: resolvePrimaryUserEmail(appContext, user).ifBlank { SharedAdminConfig.ADMIN_EMAIL }
        return@withContext try {
            val nowMs = System.currentTimeMillis()
            val cleanDays = durationDays.coerceIn(1, 3650)
            val newExpiryMs = if (tier == VipTier.FREE) 0L else nowMs + cleanDays.toLong() * 86_400_000L
            val planAlloc = if (tier == VipTier.FREE) 0 else VipMembershipPolicy.planFor(tier, VipMembershipPolicy.defaultPlans()).dailyCreditAllocation
            val todayKey = if (tier == VipTier.FREE) "" else VipMembershipPolicy.todayDateKey(nowMs)
            val activatedAt = if (tier == VipTier.FREE) 0L else nowMs
            val source = if (tier == VipTier.FREE) VipActivationSource.NONE.name else VipActivationSource.ADMIN_DIRECT.name
            val userEmail = VipMembershipPolicy.normalizeEmail(
                targetEmail.ifBlank {
                    runCatching { db.collection("users").document(cleanUid).get().await().getString("email").orEmpty() }
                        .getOrDefault("")
                }
            ).take(160)
            val resolvedNote = note.trim().ifBlank {
                if (tier == VipTier.FREE) "Revoked / Reset to Free by Admin" else "Direct Admin Activation (${tier.displayName})"
            }.take(500)

            val uidDocRef = db.collection("vip_entitlements").document(cleanUid)
            val emailDocId = if (userEmail.isNotBlank()) VipMembershipPolicy.emailEntitlementDocId(userEmail) else ""
            val emailDocRef = if (emailDocId.isNotBlank()) db.collection("vip_email_entitlements").document(emailDocId) else null
            // Single atomic transaction updates both UID and email entitlement docs
            db.runTransaction { tx ->
                val uidSnap = tx.get(uidDocRef)
                val emailSnap = emailDocRef?.let { tx.get(it) }
                val effectiveEmail = userEmail.ifBlank { uidSnap.getString("email").orEmpty() }.take(160)
                if (uidSnap.exists()) {
                    tx.update(
                        uidDocRef,
                        mapOf(
                            "email" to effectiveEmail,
                            "vipTier" to tier.id,
                            "activatedAtMs" to activatedAt,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to source,
                            "vipKeyCode" to "",
                            "activatedByEmail" to adminEmail,
                            "note" to resolvedNote,
                            "updatedAtMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        uidDocRef,
                        mapOf(
                            "userId" to cleanUid,
                            "email" to effectiveEmail,
                            "vipTier" to tier.id,
                            "activatedAtMs" to activatedAt,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to source,
                            "vipKeyCode" to "",
                            "activatedByEmail" to adminEmail,
                            "note" to resolvedNote,
                            "updatedAtMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (emailDocRef != null && emailSnap != null) {
                    if (emailSnap.exists()) {
                        tx.update(
                            emailDocRef,
                            mapOf(
                                "vipTier" to tier.id,
                                "activatedAtMs" to activatedAt,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to source,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            emailDocRef,
                            mapOf(
                                "userId" to emailDocId,
                                "email" to userEmail,
                                "vipTier" to tier.id,
                                "activatedAtMs" to activatedAt,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to source,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                Unit
            }.await()
            val ent = VipEntitlement(
                id = cleanUid,
                userId = cleanUid,
                email = userEmail,
                vipTier = tier.id,
                activatedAtMs = activatedAt,
                vipExpiresAtMs = newExpiryMs,
                dailyCreditAllocation = planAlloc,
                remainingCredits = planAlloc,
                lastCreditResetDate = todayKey,
                vipActivationSource = source,
                vipKeyCode = "",
                activatedByEmail = adminEmail,
                note = resolvedNote,
                updatedAtMs = nowMs
            )
            mutateLocalStore { store ->
                val nextUids = store.vipEntitlementsByUid + (cleanUid to ent.toLocalVipEntitlement())
                val nextEmails = if (userEmail.isNotBlank()) {
                    store.vipEntitlementsByEmail + (userEmail to ent.copy(id = userEmail).toLocalVipEntitlement())
                } else store.vipEntitlementsByEmail
                store.copy(vipEntitlementsByUid = nextUids, vipEntitlementsByEmail = nextEmails)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vip_entitlements/$cleanUid")
            Result.failure(e)
        }
    }

    suspend fun adminDirectActivateVipByEmail(
        targetEmail: String,
        tier: VipTier,
        durationDays: Int,
        note: String = ""
    ): Result<VipEntitlement> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        val cleanEmail = VipMembershipPolicy.normalizeEmail(targetEmail)
        if (!cleanEmail.contains('@') || !cleanEmail.substringAfter('@').contains('.') || cleanEmail.length < 5) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid user email address (e.g. user@gmail.com)."))
        }
        val emailDocId = VipMembershipPolicy.emailEntitlementDocId(cleanEmail)
        val adminEmail = com.example.core.resolveAllUserEmails(appContext, user)
            .firstOrNull { SharedAdminConfig.isAdminEmail(it) }
            ?: resolvePrimaryUserEmail(appContext, user).ifBlank { SharedAdminConfig.ADMIN_EMAIL }
        return@withContext try {
            val nowMs = System.currentTimeMillis()
            val cleanDays = durationDays.coerceIn(1, 3650)
            val newExpiryMs = if (tier == VipTier.FREE) 0L else nowMs + cleanDays.toLong() * 86_400_000L
            val planAlloc = if (tier == VipTier.FREE) 0 else VipMembershipPolicy.planFor(tier, VipMembershipPolicy.defaultPlans()).dailyCreditAllocation
            val todayKey = if (tier == VipTier.FREE) "" else VipMembershipPolicy.todayDateKey(nowMs)
            val activatedAt = if (tier == VipTier.FREE) 0L else nowMs
            val source = if (tier == VipTier.FREE) VipActivationSource.NONE.name else VipActivationSource.ADMIN_DIRECT.name
            val resolvedNote = note.trim().ifBlank {
                if (tier == VipTier.FREE) "Revoked / Reset to Free by Admin" else "Activated by Admin for $cleanEmail (${tier.displayName})"
            }.take(500)
            val emailEntitlement = VipEntitlement(
                id = emailDocId,
                userId = emailDocId,
                email = cleanEmail,
                vipTier = tier.id,
                activatedAtMs = activatedAt,
                vipExpiresAtMs = newExpiryMs,
                dailyCreditAllocation = planAlloc,
                remainingCredits = planAlloc,
                lastCreditResetDate = todayKey,
                vipActivationSource = source,
                vipKeyCode = "",
                activatedByEmail = adminEmail,
                note = resolvedNote,
                updatedAtMs = nowMs
            )

            val matchedUids = runCatching {
                db.collection("users")
                    .whereEqualTo("email", cleanEmail)
                    .limit(5)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString("userId")?.takeIf(String::isNotBlank) ?: it.id }
            }.getOrDefault(emptyList())

            // Update email entitlement and all matched UID entitlements atomically in ONE transaction
            val emailDocRef = db.collection("vip_email_entitlements").document(emailDocId)
            val uidRefs = matchedUids.map { it to db.collection("vip_entitlements").document(it) }
            db.runTransaction { tx ->
                val emailSnap = tx.get(emailDocRef)
                val uidSnaps = uidRefs.map { (uid, ref) -> Triple(uid, ref, tx.get(ref)) }
                if (emailSnap.exists()) {
                    tx.update(
                        emailDocRef,
                        mapOf(
                            "vipTier" to tier.id,
                            "activatedAtMs" to activatedAt,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to source,
                            "vipKeyCode" to "",
                            "activatedByEmail" to adminEmail,
                            "note" to resolvedNote,
                            "updatedAtMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        emailDocRef,
                        mapOf(
                            "userId" to emailDocId,
                            "email" to cleanEmail,
                            "vipTier" to tier.id,
                            "activatedAtMs" to activatedAt,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to source,
                            "vipKeyCode" to "",
                            "activatedByEmail" to adminEmail,
                            "note" to resolvedNote,
                            "updatedAtMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                uidSnaps.forEach { (uid, ref, snap) ->
                    if (snap.exists()) {
                        tx.update(
                            ref,
                            mapOf(
                                "email" to cleanEmail,
                                "vipTier" to tier.id,
                                "activatedAtMs" to activatedAt,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to source,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "email" to cleanEmail,
                                "vipTier" to tier.id,
                                "activatedAtMs" to activatedAt,
                                "vipExpiresAtMs" to newExpiryMs,
                                "dailyCreditAllocation" to planAlloc,
                                "remainingCredits" to planAlloc,
                                "lastCreditResetDate" to todayKey,
                                "vipActivationSource" to source,
                                "vipKeyCode" to "",
                                "activatedByEmail" to adminEmail,
                                "note" to resolvedNote,
                                "updatedAtMs" to nowMs,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                Unit
            }.await()

            mutateLocalStore { store ->
                var nextUids = store.vipEntitlementsByUid
                matchedUids.forEach { matchedUid ->
                    nextUids = nextUids + (
                        matchedUid to emailEntitlement.copy(id = matchedUid, userId = matchedUid).toLocalVipEntitlement()
                    )
                }
                val nextEmails = store.vipEntitlementsByEmail + (cleanEmail to emailEntitlement.toLocalVipEntitlement())
                store.copy(vipEntitlementsByUid = nextUids, vipEntitlementsByEmail = nextEmails)
            }
            Result.success(emailEntitlement)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vip_email_entitlements/$emailDocId")
            Result.failure(e)
        }
    }

    private fun buildActiveVipAccountsList(
        remoteUidEnts: List<VipEntitlement>,
        remoteEmailEnts: List<VipEntitlement>,
        localUidEnts: List<VipEntitlement>,
        localEmailEnts: List<VipEntitlement>
    ): List<VipEntitlement> {
        val allCombined = buildList {
            addAll(localUidEnts)
            addAll(localEmailEnts)
            addAll(remoteUidEnts)
            addAll(remoteEmailEnts)
        }
        val dedupedByIdentity = linkedMapOf<String, VipEntitlement>()
        allCombined.forEach { candidate ->
            val normEmail = VipMembershipPolicy.normalizeEmail(candidate.email)
            val key = if (normEmail.isNotBlank()) "email:$normEmail" else "uid:${candidate.userId.ifBlank { candidate.id }}"
            val existing = dedupedByIdentity[key]
            if (existing == null || candidate.updatedAtMs >= existing.updatedAtMs) {
                val preservedUid = when {
                    !candidate.userId.startsWith("em_") && candidate.userId.isNotBlank() -> candidate.userId
                    existing != null && !existing.userId.startsWith("em_") && existing.userId.isNotBlank() -> existing.userId
                    else -> candidate.userId.ifBlank { candidate.id }
                }
                dedupedByIdentity[key] = candidate.copy(
                    userId = preservedUid,
                    email = normEmail.ifBlank { existing?.email.orEmpty() }
                )
            }
        }
        val nowMs = System.currentTimeMillis()
        return dedupedByIdentity.values
            .filter { it.effectiveTier(nowMs) != VipTier.FREE }
            .sortedByDescending { it.updatedAtMs }
    }

    suspend fun fetchActiveVipAccountsForAdmin(): Result<List<VipEntitlement>> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user == null || !isStrictAdminUser(appContext, user)) {
            return@withContext Result.failure(IllegalStateException("Admin permission required."))
        }
        return@withContext try {
            val remoteUidEnts = runCatching {
                db.collection("vip_entitlements").limit(100).get().await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { ent ->
                                ent.copy(
                                    id = doc.id,
                                    userId = doc.id,
                                    email = VipMembershipPolicy.normalizeEmail(ent.email)
                                )
                            }
                    }
            }.getOrDefault(emptyList())

            val remoteEmailEnts = runCatching {
                db.collection("vip_email_entitlements").limit(100).get().await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(VipEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { ent ->
                                ent.copy(
                                    id = doc.id,
                                    userId = ent.userId.ifBlank { doc.id },
                                    email = VipMembershipPolicy.normalizeEmail(ent.email)
                                )
                            }
                    }
            }.getOrDefault(emptyList())

            val storeSnap = localStoreFlow.value
            Result.success(
                buildActiveVipAccountsList(
                    remoteUidEnts = remoteUidEnts,
                    remoteEmailEnts = remoteEmailEnts,
                    localUidEnts = storeSnap.vipEntitlementsByUid.values.map { it.toVipEntitlement() },
                    localEmailEnts = storeSnap.vipEntitlementsByEmail.values.map { it.toVipEntitlement() }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "vip_entitlements")
            Result.failure(e)
        }
    }

    suspend fun redeemVipKey(rawCode: String): Result<VipEntitlement> = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Sign in with Google before redeeming a VIP key."))
        val code = VipMembershipPolicy.normalizeKeyCode(rawCode)
        if (code.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid VIP key code (e.g., FC-V1-XXXX-XXXX)."))
        }
        val uid = requireUserId()
        val userEmail = VipMembershipPolicy.normalizeEmail(resolvePrimaryUserEmail(appContext, currentUser)).take(160)
        return@withContext try {
            val keyRef = db.collection("vip_keys").document(code)
            val entRef = db.collection("vip_entitlements").document(uid)
            val entitlement = db.runTransaction { tx ->
                val keySnap = tx.get(keyRef)
                if (!keySnap.exists()) {
                    throw IllegalStateException("VIP key \"$code\" was not found. Double-check the code or request a valid key from Admin.")
                }
                val keyRecord = keySnap.toObject(VipKeyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val nowMs = System.currentTimeMillis()
                val validationError = VipMembershipPolicy.validateKeyForRedemption(keyRecord, nowMs)
                if (validationError != null || keyRecord == null) {
                    throw IllegalStateException(validationError ?: "Invalid VIP key code.")
                }
                val entSnap = tx.get(entRef)
                val existingExpiry = if (entSnap.exists()) entSnap.getLong("vipExpiresAtMs") ?: 0L else 0L
                val baseMs = if (existingExpiry > nowMs) existingExpiry else nowMs
                val newExpiryMs = baseMs + keyRecord.durationDays.toLong() * 86_400_000L
                val grantedTier = VipTier.fromRaw(keyRecord.tier)
                val planAlloc = VipMembershipPolicy.planFor(grantedTier, VipMembershipPolicy.defaultPlans()).dailyCreditAllocation
                val todayKey = VipMembershipPolicy.todayDateKey(nowMs)

                tx.update(
                    keyRef,
                    mapOf(
                        "status" to VipKeyStatus.REDEEMED.name,
                        "redeemedByUid" to uid,
                        "redeemedByEmail" to userEmail,
                        "redeemedAtMs" to nowMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (entSnap.exists()) {
                    tx.update(
                        entRef,
                        mapOf(
                            "email" to userEmail,
                            "vipTier" to grantedTier.id,
                            "activatedAtMs" to nowMs,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to VipActivationSource.KEY_REDEMPTION.name,
                            "vipKeyCode" to code,
                            "activatedByEmail" to keyRecord.createdByEmail,
                            "note" to "Activated via key $code",
                            "updatedAtMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        entRef,
                        mapOf(
                            "userId" to uid,
                            "email" to userEmail,
                            "vipTier" to grantedTier.id,
                            "activatedAtMs" to nowMs,
                            "vipExpiresAtMs" to newExpiryMs,
                            "dailyCreditAllocation" to planAlloc,
                            "remainingCredits" to planAlloc,
                            "lastCreditResetDate" to todayKey,
                            "vipActivationSource" to VipActivationSource.KEY_REDEMPTION.name,
                            "vipKeyCode" to code,
                            "activatedByEmail" to keyRecord.createdByEmail,
                            "note" to "Activated via key $code",
                            "updatedAtMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                VipEntitlement(
                    id = uid,
                    userId = uid,
                    email = userEmail,
                    vipTier = grantedTier.id,
                    activatedAtMs = nowMs,
                    vipExpiresAtMs = newExpiryMs,
                    dailyCreditAllocation = planAlloc,
                    remainingCredits = planAlloc,
                    lastCreditResetDate = todayKey,
                    vipActivationSource = VipActivationSource.KEY_REDEMPTION.name,
                    vipKeyCode = code,
                    activatedByEmail = keyRecord.createdByEmail,
                    note = "Activated via key $code",
                    updatedAtMs = nowMs
                )
            }.await()
            mutateLocalStore { store ->
                val existingKey = store.vipKeys[code]
                val updatedKeys = if (existingKey != null) {
                    store.vipKeys + (code to existingKey.copy(
                        status = VipKeyStatus.REDEEMED.name,
                        redeemedByUid = uid,
                        redeemedByEmail = userEmail,
                        redeemedAtMs = entitlement.updatedAtMs
                    ))
                } else store.vipKeys
                store.copy(
                    vipKeys = updatedKeys,
                    vipEntitlementsByUid = store.vipEntitlementsByUid + (uid to entitlement.toLocalVipEntitlement())
                )
            }
            Result.success(entitlement)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vip_keys/$code")
            val fsErr = generateSequence(e as Throwable) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            val mappedError = when (fsErr?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    IllegalStateException("Key redemption denied for \"$code\" (already redeemed, revoked, expired, or outdated session). Refresh or contact Admin.")
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    IllegalStateException("Network unavailable while verifying VIP key \"$code\". Check your connection and try again.")
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    IllegalStateException("VIP key \"$code\" was not found.")
                else -> e
            }
            Result.failure(mappedError)
        }
    }

    suspend fun syncAndPersistVipDailyCredits(
        userId: String,
        currentEnt: VipEntitlement,
        plans: List<VipPlanConfig>
    ): VipEntitlement = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val synced = currentEnt.syncDailyCredits(nowMs = nowMs, plans = plans)
        if (synced.remainingCredits == currentEnt.remainingCredits &&
            synced.lastCreditResetDate == currentEnt.lastCreditResetDate &&
            synced.dailyCreditAllocation == currentEnt.dailyCreditAllocation
        ) {
            return@withContext synced
        }
        val uidKey = if (isLocalMode(userId)) LOCAL_GUEST_UID else userId
        mutateLocalStore { store ->
            store.copy(vipEntitlementsByUid = store.vipEntitlementsByUid + (uidKey to synced.toLocalVipEntitlement()))
        }
        if (!isLocalMode(userId) && currentEnt.effectiveTier(nowMs) != VipTier.FREE) {
            val uid = auth.currentUser?.uid
            if (uid == userId && synced.lastCreditResetDate != currentEnt.lastCreditResetDate) {
                runCatching {
                    db.collection("vip_entitlements").document(uid).update(
                        mapOf(
                            "remainingCredits" to synced.remainingCredits,
                            "lastCreditResetDate" to synced.lastCreditResetDate
                        )
                    ).await()
                }
            }
        }
        synced
    }

    suspend fun consumeVipDailyCredits(
        userId: String,
        currentEnt: VipEntitlement,
        cost: Int,
        plans: List<VipPlanConfig>
    ): VipEntitlement = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        if (currentEnt.effectiveTier(nowMs) == VipTier.FREE) {
            return@withContext currentEnt.syncDailyCredits(nowMs = nowMs, plans = plans)
        }
        val afterConsume = currentEnt.consumeDailyCredits(cost = cost, nowMs = nowMs, plans = plans)
        val uidKey = if (isLocalMode(userId)) LOCAL_GUEST_UID else userId
        mutateLocalStore { store ->
            store.copy(vipEntitlementsByUid = store.vipEntitlementsByUid + (uidKey to afterConsume.toLocalVipEntitlement()))
        }
        if (!isLocalMode(userId)) {
            val uid = auth.currentUser?.uid
            if (uid == userId) {
                runCatching {
                    db.collection("vip_entitlements").document(uid).update(
                        mapOf(
                            "remainingCredits" to afterConsume.remainingCredits,
                            "lastCreditResetDate" to afterConsume.lastCreditResetDate
                        )
                    ).await()
                }
            }
        }
        afterConsume
    }

    fun observeSessions(
        userId: String,
        limit: Long = 25L
    ): Flow<List<ChatSession>> = flow {
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    store.sessions
                        .filter { it.ownerUserId == LOCAL_GUEST_UID }
                        .sortedByDescending { it.updatedAtMs }
                        .take(limit.coerceIn(1L, 200L).toInt())
                        .map { s ->
                            ChatSession(
                                id = s.id,
                                userId = LOCAL_GUEST_UID,
                                title = s.title,
                                mode = s.mode,
                                lastMessagePreview = s.lastMessagePreview,
                                sourceUrl = s.sourceUrl,
                                updatedAt = Timestamp(s.updatedAtMs / 1000L, 0)
                            )
                        }
                }
            )
            return@flow
        }

        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for sessions observation." }
        val colPath = "users/$uid/sessions"
        val remoteFlow = db.collection("users").document(uid).collection("sessions")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit.coerceIn(1L, 200L))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatSession::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .onStart { emit(emptyList()) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, colPath)
                }
                emit(emptyList())
            }

        emitAll(
            combine(remoteFlow, localStoreFlow) { remote, store ->
                val localList = store.sessions
                    .filter { it.ownerUserId == uid }
                    .map { s ->
                        ChatSession(
                            id = s.id,
                            userId = uid,
                            title = s.title,
                            mode = s.mode,
                            lastMessagePreview = s.lastMessagePreview,
                            sourceUrl = s.sourceUrl,
                            updatedAt = Timestamp(s.updatedAtMs / 1000L, 0)
                        )
                    }
                val mergedById = LinkedHashMap<String, ChatSession>()
                remote.forEach { mergedById[it.id] = it }
                localList.forEach { localItem ->
                    val existing = mergedById[localItem.id]
                    if (existing == null) {
                        mergedById[localItem.id] = localItem
                    } else {
                        val existingMs = existing.updatedAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L } ?: 0L
                        val localMs = localItem.updatedAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L } ?: 0L
                        if (localMs > existingMs) {
                            mergedById[localItem.id] = localItem
                        }
                    }
                }
                mergedById.values.sortedByDescending { sess ->
                    sess.updatedAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L } ?: 0L
                }
            }
        )
    }

    suspend fun createSession(
        title: String,
        mode: StudioMode,
        preview: String,
        sourceUrl: String? = null
    ): Result<String> {
        if (isLocalMode()) {
            val id = UUID.randomUUID().toString().take(12)
            mutateLocalStore { store ->
                val session = LocalSessionData(
                    id = id,
                    ownerUserId = LOCAL_GUEST_UID,
                    title = title.trim().ifBlank { "Studio Session" }.take(160),
                    mode = mode.name,
                    lastMessagePreview = preview.take(500),
                    sourceUrl = sourceUrl?.take(2048),
                    updatedAtMs = System.currentTimeMillis()
                )
                store.copy(sessions = listOf(session) + store.sessions)
            }
            return Result.success(id)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = docRef.path
            val cleanTitle = title.trim().ifBlank { "Studio Session" }.take(160)
            val cleanPreview = preview.take(500)
            val cleanUrl = sourceUrl?.take(2048)

            // Write-through to durable local cache immediately so new sessions never flicker/vanish
            mutateLocalStore { store ->
                val localSession = LocalSessionData(
                    id = docRef.id,
                    ownerUserId = uid,
                    title = cleanTitle,
                    mode = mode.name,
                    lastMessagePreview = cleanPreview,
                    sourceUrl = cleanUrl,
                    updatedAtMs = System.currentTimeMillis()
                )
                store.copy(sessions = listOf(localSession) + store.sessions.filterNot { it.id == docRef.id })
            }

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "mode" to mode.name,
                "lastMessagePreview" to cleanPreview,
                "sourceUrl" to cleanUrl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            runCatching { docRef.set(payload).await() }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.CREATE, docPath)
                }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSession(
        sessionId: String,
        title: String? = null,
        mode: StudioMode? = null,
        lastMessagePreview: String? = null,
        sourceUrl: String? = null
    ): Result<Unit> {
        val currentUid = auth.currentUser?.uid ?: LOCAL_GUEST_UID
        mutateLocalStore { store ->
            val updated = store.sessions.map { s ->
                if (s.id == sessionId && s.ownerUserId == currentUid) {
                    s.copy(
                        title = title?.trim()?.takeIf { it.isNotEmpty() }?.take(160) ?: s.title,
                        mode = mode?.name ?: s.mode,
                        lastMessagePreview = lastMessagePreview?.take(500) ?: s.lastMessagePreview,
                        sourceUrl = sourceUrl?.take(2048) ?: s.sourceUrl,
                        updatedAtMs = System.currentTimeMillis()
                    )
                } else s
            }
            store.copy(sessions = updated)
        }
        if (isLocalMode()) {
            return Result.success(Unit)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["title"] = it.take(160) }
            mode?.let { updates["mode"] = it.name }
            lastMessagePreview?.let { updates["lastMessagePreview"] = it.take(500) }
            sourceUrl?.let { updates["sourceUrl"] = it.take(2048) }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.success(Unit)
        }
    }

    private suspend fun deleteDocRefsInBatches(refs: List<com.google.firebase.firestore.DocumentReference>) {
        // Chunk at 450 ops (safely below Firestore's 500-op WriteBatch limit)
        refs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid ?: LOCAL_GUEST_UID
        mutateLocalStore { store ->
            store.copy(
                sessions = store.sessions.filterNot { it.id == sessionId && it.ownerUserId == currentUid },
                messages = store.messages.filterNot { it.sessionId == sessionId && it.ownerUserId == currentUid }
            )
        }
        if (isLocalMode()) {
            return Result.success(Unit)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            // Cascade-delete messages subcollection + session in chunked WriteBatches
            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            var lastMsgDoc: DocumentSnapshot? = null
            while (true) {
                var msgQuery = docRef.collection("messages").limit(300)
                if (lastMsgDoc != null) msgQuery = msgQuery.startAfter(lastMsgDoc)
                val msgSnap = msgQuery.get().await()
                if (msgSnap.isEmpty) break
                msgSnap.documents.forEach { refsToDelete.add(it.reference) }
                lastMsgDoc = msgSnap.documents.last()
                if (msgSnap.size() < 300) break
            }
            refsToDelete.add(docRef)
            deleteDocRefsInBatches(refsToDelete)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllUserChatHistory(userId: String): Result<Unit> {
        val targetOwner = if (isLocalMode(userId)) LOCAL_GUEST_UID else userId
        mutateLocalStore { store ->
            store.copy(
                sessions = store.sessions.filterNot { it.ownerUserId == targetOwner },
                messages = store.messages.filterNot { it.ownerUserId == targetOwner }
            )
        }
        if (isLocalMode(userId)) {
            return Result.success(Unit)
        }
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("sessions")
            var lastSessionDoc: DocumentSnapshot? = null
            while (true) {
                var sessQuery = colRef.limit(50)
                if (lastSessionDoc != null) sessQuery = sessQuery.startAfter(lastSessionDoc)
                val snapshot = sessQuery.get().await()
                if (snapshot.isEmpty) break
                val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
                for (doc in snapshot.documents) {
                    var lastMsgDoc: DocumentSnapshot? = null
                    while (true) {
                        var msgQuery = doc.reference.collection("messages").limit(300)
                        if (lastMsgDoc != null) msgQuery = msgQuery.startAfter(lastMsgDoc)
                        val msgSnap = msgQuery.get().await()
                        if (msgSnap.isEmpty) break
                        msgSnap.documents.forEach { refsToDelete.add(it.reference) }
                        lastMsgDoc = msgSnap.documents.last()
                        if (msgSnap.size() < 300) break
                    }
                    refsToDelete.add(doc.reference)
                }
                deleteDocRefsInBatches(refsToDelete)
                lastSessionDoc = snapshot.documents.last()
                if (snapshot.size() < 50) break
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/sessions")
            Result.failure(e)
        }
    }

    fun observeMessages(
        userId: String,
        sessionId: String,
        limit: Long = 60L
    ): Flow<List<ChatMessage>> = flow {
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    store.messages
                        .filter { it.ownerUserId == LOCAL_GUEST_UID && it.sessionId == sessionId }
                        .sortedBy { it.createdAtMs }
                        .takeLast(limit.coerceIn(1L, 300L).toInt())
                        .map { m ->
                            ChatMessage(
                                id = m.id,
                                userId = LOCAL_GUEST_UID,
                                sessionId = m.sessionId,
                                role = m.role,
                                text = m.text,
                                attachmentType = m.attachmentType,
                                attachmentLabel = m.attachmentLabel,
                                localMediaPath = m.localMediaPath,
                                modelUsed = m.modelUsed,
                                artifactJson = m.artifactJson,
                                stepsJson = m.stepsJson,
                                createdAt = Timestamp(m.createdAtMs / 1000L, ((m.createdAtMs % 1000L) * 1_000_000L).toInt())
                            )
                        }
                }
            )
            return@flow
        }

        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for messages observation." }
        require(sessionId.isNotBlank()) { "Session ID must not be blank." }
        val colPath = "users/$uid/sessions/$sessionId/messages"
        val remoteFlow = db.collection("users").document(uid)
            .collection("sessions").document(sessionId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit.coerceIn(1L, 300L))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).asReversed()
            }
            .onStart { emit(emptyList()) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, colPath)
                }
                emit(emptyList())
            }

        emitAll(
            combine(remoteFlow, localStoreFlow) { remote, store ->
                val localForSession = store.messages
                    .filter { it.ownerUserId == uid && it.sessionId == sessionId }
                val localById = localForSession.associateBy { it.id }
                val merged = LinkedHashMap<String, ChatMessage>()

                remote.forEach { rem ->
                    val loc = localById[rem.id]
                    val combinedArtifact = rem.artifactJson ?: loc?.artifactJson
                    val combinedMedia = rem.localMediaPath ?: loc?.localMediaPath
                    val combinedText = rem.text.ifBlank { loc?.text.orEmpty() }
                    merged[rem.id] = rem.copy(
                        text = combinedText,
                        localMediaPath = combinedMedia,
                        artifactJson = combinedArtifact
                    )
                }

                localForSession.forEach { m ->
                    if (!merged.containsKey(m.id)) {
                        merged[m.id] = ChatMessage(
                            id = m.id,
                            userId = uid,
                            sessionId = m.sessionId,
                            role = m.role,
                            text = m.text,
                            attachmentType = m.attachmentType,
                            attachmentLabel = m.attachmentLabel,
                            localMediaPath = m.localMediaPath,
                            modelUsed = m.modelUsed,
                            artifactJson = m.artifactJson,
                            stepsJson = m.stepsJson,
                            createdAt = Timestamp(m.createdAtMs / 1000L, ((m.createdAtMs % 1000L) * 1_000_000L).toInt())
                        )
                    }
                }

                merged.values.sortedBy { msg ->
                    localById[msg.id]?.createdAtMs
                        ?: msg.createdAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L }
                        ?: Long.MAX_VALUE
                }
            }
        )
    }

    suspend fun addMessage(
        sessionId: String,
        role: String,
        text: String,
        attachmentType: String = "NONE",
        attachmentLabel: String? = null,
        localMediaPath: String? = null,
        modelUsed: String? = null,
        artifactJson: String? = null,
        stepsJson: String? = null
    ): Result<String> {
        if (isLocalMode()) {
            val id = UUID.randomUUID().toString().take(12)
            mutateLocalStore { store ->
                val msg = LocalMessageData(
                    id = id,
                    ownerUserId = LOCAL_GUEST_UID,
                    sessionId = sessionId,
                    role = role,
                    text = text.take(32000),
                    attachmentType = attachmentType,
                    attachmentLabel = attachmentLabel?.take(240),
                    localMediaPath = localMediaPath?.take(1024),
                    modelUsed = modelUsed?.take(100),
                    artifactJson = artifactJson?.take(250_000),
                    stepsJson = stepsJson?.take(32_000),
                    createdAtMs = System.currentTimeMillis()
                )
                store.copy(messages = store.messages + msg)
            }
            return Result.success(id)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .collection("messages").document()
            docPath = docRef.path

            val safeText = text.take(32000)
            val safeLabel = attachmentLabel?.take(240)
            val safeMedia = localMediaPath?.take(1024)
            val safeModel = modelUsed?.take(100)
            val safeArtifact = artifactJson?.take(250_000)
            val safeSteps = stepsJson?.take(32_000)

            // Write-through immediately to durable local store so generated images, videos,
            // and inline errors ALWAYS persist across re-renders, follow-ups, and offline hiccups.
            mutateLocalStore { store ->
                val localMsg = LocalMessageData(
                    id = docRef.id,
                    ownerUserId = uid,
                    sessionId = sessionId,
                    role = role,
                    text = safeText,
                    attachmentType = attachmentType,
                    attachmentLabel = safeLabel,
                    localMediaPath = safeMedia,
                    modelUsed = safeModel,
                    artifactJson = safeArtifact,
                    stepsJson = safeSteps,
                    createdAtMs = System.currentTimeMillis()
                )
                store.copy(messages = store.messages + localMsg)
            }

            val payload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "role" to role,
                "text" to safeText,
                "attachmentType" to attachmentType,
                "attachmentLabel" to safeLabel,
                "localMediaPath" to safeMedia,
                "modelUsed" to safeModel,
                "artifactJson" to safeArtifact,
                "stepsJson" to safeSteps,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            runCatching { docRef.set(payload).await() }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.CREATE, docPath)
                }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMessageArtifact(
        sessionId: String,
        messageId: String,
        artifactJson: String,
        localMediaPath: String? = null,
        updatedText: String? = null
    ): Result<Unit> {
        val currentUid = auth.currentUser?.uid ?: LOCAL_GUEST_UID
        mutateLocalStore { store ->
            val updated = store.messages.map { m ->
                if (m.id == messageId && m.sessionId == sessionId && m.ownerUserId == currentUid) {
                    m.copy(
                        artifactJson = artifactJson.take(250_000),
                        localMediaPath = localMediaPath ?: m.localMediaPath,
                        text = updatedText ?: m.text
                    )
                } else m
            }
            store.copy(messages = updated)
        }
        if (isLocalMode()) {
            return Result.success(Unit)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .collection("messages").document(messageId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "artifactJson" to artifactJson.take(250_000)
            )
            if (localMediaPath != null) updates["localMediaPath"] = localMediaPath
            if (updatedText != null) updates["text"] = updatedText
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.success(Unit)
        }
    }

    suspend fun searchAllSessionsMessages(
        userId: String,
        query: String,
        maxResults: Int = 20
    ): List<Pair<ChatSession, ChatMessage>> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        if (isLocalMode(userId)) {
            val store = localStoreFlow.value
            val sessionById = store.sessions.associate { s ->
                s.id to ChatSession(
                    id = s.id,
                    userId = LOCAL_GUEST_UID,
                    title = s.title,
                    mode = s.mode,
                    lastMessagePreview = s.lastMessagePreview,
                    sourceUrl = s.sourceUrl,
                    updatedAt = Timestamp(s.updatedAtMs / 1000L, 0)
                )
            }
            return store.messages
                .asReversed()
                .filter { m ->
                    m.text.contains(q, ignoreCase = true) ||
                        (m.attachmentLabel?.contains(q, ignoreCase = true) == true)
                }
                .mapNotNull { m ->
                    val sess = sessionById[m.sessionId] ?: return@mapNotNull null
                    val msg = ChatMessage(
                        id = m.id,
                        userId = LOCAL_GUEST_UID,
                        sessionId = m.sessionId,
                        role = m.role,
                        text = m.text,
                        attachmentType = m.attachmentType,
                        attachmentLabel = m.attachmentLabel,
                        localMediaPath = m.localMediaPath,
                        modelUsed = m.modelUsed,
                        artifactJson = m.artifactJson,
                        stepsJson = m.stepsJson
                    )
                    sess to msg
                }
                .take(maxResults)
        }

        // Check local cache first so we don't hit Firestore unnecessarily when cache satisfies search
        val localStore = localStoreFlow.value
        val localSessionMap = localStore.sessions.associate { s ->
            s.id to ChatSession(
                id = s.id,
                userId = s.ownerUserId,
                title = s.title,
                mode = s.mode,
                lastMessagePreview = s.lastMessagePreview,
                sourceUrl = s.sourceUrl,
                updatedAt = Timestamp(s.updatedAtMs / 1000L, 0)
            )
        }
        val localHits = localStore.messages
            .asReversed()
            .filter { m ->
                (m.ownerUserId == userId || isLocalMode(userId)) &&
                    (m.text.contains(q, ignoreCase = true) ||
                        (m.attachmentLabel?.contains(q, ignoreCase = true) == true))
            }
            .mapNotNull { m ->
                val sess = localSessionMap[m.sessionId] ?: return@mapNotNull null
                val msg = ChatMessage(
                    id = m.id,
                    userId = m.ownerUserId,
                    sessionId = m.sessionId,
                    role = m.role,
                    text = m.text,
                    attachmentType = m.attachmentType,
                    attachmentLabel = m.attachmentLabel,
                    localMediaPath = m.localMediaPath,
                    modelUsed = m.modelUsed,
                    artifactJson = m.artifactJson,
                    stepsJson = m.stepsJson
                )
                sess to msg
            }
            .take(maxResults)
        if (localHits.size >= maxResults) return localHits

        return try {
            val uid = requireUserId()
            val sessionsSnap = db.collection("users").document(uid)
                .collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(8)
                .get()
                .await()
            val sessions = sessionsSnap.toObjects(
                ChatSession::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val seenIds = localHits.map { it.second.id }.toMutableSet()
            val hits = localHits.toMutableList()
            for (sess in sessions) {
                if (hits.size >= maxResults) break
                val msgsSnap = db.collection("users").document(uid)
                    .collection("sessions").document(sess.id)
                    .collection("messages")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(25)
                    .get()
                    .await()
                val msgs = msgsSnap.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                msgs.filter {
                    it.id !in seenIds &&
                        (it.text.contains(q, ignoreCase = true) ||
                            (it.attachmentLabel?.contains(q, ignoreCase = true) == true))
                }.forEach { msg ->
                    if (hits.size < maxResults) {
                        seenIds.add(msg.id)
                        hits.add(sess to msg)
                    }
                }
            }
            hits
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun observeRecapProjects(
        userId: String,
        limit: Long = 30L
    ): Flow<List<RecapProject>> = flow {
        if (isLocalMode(userId)) {
            emitAll(
                localStoreFlow.map { store ->
                    store.projects
                        .filter { it.ownerUserId == LOCAL_GUEST_UID }
                        .sortedByDescending { it.updatedAtMs }
                        .take(limit.coerceIn(1L, 100L).toInt())
                        .map { p ->
                            RecapProject(
                                id = p.id,
                                userId = LOCAL_GUEST_UID,
                                title = p.title,
                                sourceUrl = p.sourceUrl,
                                localVideoPath = p.localVideoPath,
                                exportedVideoPath = p.exportedVideoPath,
                                localThumbnailPath = p.localThumbnailPath,
                                originalTranscript = p.originalTranscript,
                                burmeseScript = p.burmeseScript,
                                hookHeadline = p.hookHeadline,
                                voiceProfile = p.voiceProfile,
                                aspectRatio = p.aspectRatio,
                                resolution = p.resolution,
                                blurEnabled = p.blurEnabled,
                                blurX = p.blurX,
                                blurY = p.blurY,
                                blurWidth = p.blurWidth,
                                blurHeight = p.blurHeight,
                                blurIntensity = p.blurIntensity,
                                antiCopyrightEnabled = p.antiCopyrightEnabled,
                                watermarkText = p.watermarkText,
                                voiceVolume = p.voiceVolume,
                                bgmVolume = p.bgmVolume,
                                trimStartMs = p.trimStartMs,
                                trimEndMs = p.trimEndMs,
                                subtitleJson = p.subtitleJson,
                                status = p.status
                            )
                        }
                }
            )
            return@flow
        }

        val uid = requireUserId()
        check(uid == userId) { "Mismatched user ID for recap projects observation." }
        val colPath = "users/$uid/recapProjects"
        val remoteFlow = db.collection("users").document(uid).collection("recapProjects")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit.coerceIn(1L, 100L))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RecapProject::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .onStart { emit(emptyList()) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, colPath)
                }
                emit(emptyList())
            }

        emitAll(
            combine(remoteFlow, localStoreFlow) { remote, store ->
                val localList = store.projects
                    .filter { it.ownerUserId == uid }
                    .map { p ->
                        RecapProject(
                            id = p.id,
                            userId = uid,
                            title = p.title,
                            sourceUrl = p.sourceUrl,
                            localVideoPath = p.localVideoPath,
                            exportedVideoPath = p.exportedVideoPath,
                            localThumbnailPath = p.localThumbnailPath,
                            originalTranscript = p.originalTranscript,
                            burmeseScript = p.burmeseScript,
                            hookHeadline = p.hookHeadline,
                            voiceProfile = p.voiceProfile,
                            aspectRatio = p.aspectRatio,
                            resolution = p.resolution,
                            blurEnabled = p.blurEnabled,
                            blurX = p.blurX,
                            blurY = p.blurY,
                            blurWidth = p.blurWidth,
                            blurHeight = p.blurHeight,
                            blurIntensity = p.blurIntensity,
                            antiCopyrightEnabled = p.antiCopyrightEnabled,
                            watermarkText = p.watermarkText,
                            voiceVolume = p.voiceVolume,
                            bgmVolume = p.bgmVolume,
                            trimStartMs = p.trimStartMs,
                            trimEndMs = p.trimEndMs,
                            subtitleJson = p.subtitleJson,
                            status = p.status,
                            updatedAt = Timestamp(p.updatedAtMs / 1000L, 0)
                        )
                    }
                val merged = LinkedHashMap<String, RecapProject>()
                remote.forEach { merged[it.id] = it }
                localList.forEach { loc -> if (!merged.containsKey(loc.id)) merged[loc.id] = loc }
                merged.values.toList()
            }
        )
    }

    suspend fun saveRecapProject(project: RecapProject): Result<String> {
        if (isLocalMode()) {
            val id = project.id.ifBlank { UUID.randomUUID().toString().take(12) }
            mutateLocalStore { store ->
                val data = LocalProjectData(
                    id = id,
                    ownerUserId = LOCAL_GUEST_UID,
                    title = project.title.trim().ifBlank { "Untitled Recap" }.take(160),
                    sourceUrl = project.sourceUrl?.take(2048),
                    localVideoPath = project.localVideoPath?.take(1024),
                    exportedVideoPath = project.exportedVideoPath?.take(1024),
                    localThumbnailPath = project.localThumbnailPath?.take(1024),
                    originalTranscript = project.originalTranscript?.take(32000),
                    burmeseScript = project.burmeseScript?.take(32000),
                    hookHeadline = project.hookHeadline?.take(240),
                    voiceProfile = project.voiceProfile.take(80),
                    aspectRatio = project.aspectRatio,
                    resolution = project.resolution,
                    blurEnabled = project.blurEnabled,
                    blurX = project.blurX,
                    blurY = project.blurY,
                    blurWidth = project.blurWidth,
                    blurHeight = project.blurHeight,
                    blurIntensity = project.blurIntensity,
                    antiCopyrightEnabled = project.antiCopyrightEnabled,
                    watermarkText = project.watermarkText.take(64),
                    voiceVolume = project.voiceVolume,
                    bgmVolume = project.bgmVolume,
                    trimStartMs = project.trimStartMs,
                    trimEndMs = project.trimEndMs,
                    subtitleJson = project.subtitleJson?.take(64000),
                    status = project.status,
                    updatedAtMs = System.currentTimeMillis()
                )
                val without = store.projects.filterNot { it.id == id }
                store.copy(projects = listOf(data) + without)
            }
            return Result.success(id)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/recapProjects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("recapProjects")
            val isNew = project.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(project.id)
            docPath = docRef.path

            mutateLocalStore { store ->
                val data = LocalProjectData(
                    id = docRef.id,
                    ownerUserId = uid,
                    title = project.title.trim().ifBlank { "Untitled Recap" }.take(160),
                    sourceUrl = project.sourceUrl?.take(2048),
                    localVideoPath = project.localVideoPath?.take(1024),
                    exportedVideoPath = project.exportedVideoPath?.take(1024),
                    localThumbnailPath = project.localThumbnailPath?.take(1024),
                    originalTranscript = project.originalTranscript?.take(32000),
                    burmeseScript = project.burmeseScript?.take(32000),
                    hookHeadline = project.hookHeadline?.take(240),
                    voiceProfile = project.voiceProfile.take(80),
                    aspectRatio = project.aspectRatio,
                    resolution = project.resolution,
                    blurEnabled = project.blurEnabled,
                    blurX = project.blurX,
                    blurY = project.blurY,
                    blurWidth = project.blurWidth,
                    blurHeight = project.blurHeight,
                    blurIntensity = project.blurIntensity,
                    antiCopyrightEnabled = project.antiCopyrightEnabled,
                    watermarkText = project.watermarkText.take(64),
                    voiceVolume = project.voiceVolume,
                    bgmVolume = project.bgmVolume,
                    trimStartMs = project.trimStartMs,
                    trimEndMs = project.trimEndMs,
                    subtitleJson = project.subtitleJson?.take(64000),
                    status = project.status,
                    updatedAtMs = System.currentTimeMillis()
                )
                val without = store.projects.filterNot { it.id == docRef.id }
                store.copy(projects = listOf(data) + without)
            }

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to project.title.trim().ifBlank { "Untitled Recap" }.take(160),
                    "sourceUrl" to project.sourceUrl?.take(2048),
                    "localVideoPath" to project.localVideoPath?.take(1024),
                    "exportedVideoPath" to project.exportedVideoPath?.take(1024),
                    "localThumbnailPath" to project.localThumbnailPath?.take(1024),
                    "originalTranscript" to project.originalTranscript?.take(32000),
                    "burmeseScript" to project.burmeseScript?.take(32000),
                    "hookHeadline" to project.hookHeadline?.take(240),
                    "voiceProfile" to project.voiceProfile.take(80),
                    "aspectRatio" to project.aspectRatio,
                    "resolution" to project.resolution,
                    "blurEnabled" to project.blurEnabled,
                    "blurX" to project.blurX.coerceIn(0.0, 1.0),
                    "blurY" to project.blurY.coerceIn(0.0, 1.0),
                    "blurWidth" to project.blurWidth.coerceIn(0.05, 1.0),
                    "blurHeight" to project.blurHeight.coerceIn(0.05, 1.0),
                    "blurIntensity" to project.blurIntensity.coerceIn(0.0, 1.0),
                    "antiCopyrightEnabled" to project.antiCopyrightEnabled,
                    "watermarkText" to project.watermarkText.take(64),
                    "voiceVolume" to project.voiceVolume.coerceIn(0.0, 1.5),
                    "bgmVolume" to project.bgmVolume.coerceIn(0.0, 1.5),
                    "trimStartMs" to project.trimStartMs.coerceAtLeast(0L),
                    "trimEndMs" to project.trimEndMs.coerceAtLeast(0L),
                    "subtitleJson" to project.subtitleJson?.take(64000),
                    "status" to project.status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                runCatching { docRef.set(payload).await() }
                    .onFailure { e ->
                        if (e is CancellationException) throw e
                        handleFirestoreError(e, OperationType.WRITE, docPath)
                    }
            } else {
                val updates = mapOf(
                    "title" to project.title.trim().ifBlank { "Untitled Recap" }.take(160),
                    "sourceUrl" to project.sourceUrl?.take(2048),
                    "localVideoPath" to project.localVideoPath?.take(1024),
                    "exportedVideoPath" to project.exportedVideoPath?.take(1024),
                    "localThumbnailPath" to project.localThumbnailPath?.take(1024),
                    "originalTranscript" to project.originalTranscript?.take(32000),
                    "burmeseScript" to project.burmeseScript?.take(32000),
                    "hookHeadline" to project.hookHeadline?.take(240),
                    "voiceProfile" to project.voiceProfile.take(80),
                    "aspectRatio" to project.aspectRatio,
                    "resolution" to project.resolution,
                    "blurEnabled" to project.blurEnabled,
                    "blurX" to project.blurX.coerceIn(0.0, 1.0),
                    "blurY" to project.blurY.coerceIn(0.0, 1.0),
                    "blurWidth" to project.blurWidth.coerceIn(0.05, 1.0),
                    "blurHeight" to project.blurHeight.coerceIn(0.05, 1.0),
                    "blurIntensity" to project.blurIntensity.coerceIn(0.0, 1.0),
                    "antiCopyrightEnabled" to project.antiCopyrightEnabled,
                    "watermarkText" to project.watermarkText.take(64),
                    "voiceVolume" to project.voiceVolume.coerceIn(0.0, 1.5),
                    "bgmVolume" to project.bgmVolume.coerceIn(0.0, 1.5),
                    "trimStartMs" to project.trimStartMs.coerceAtLeast(0L),
                    "trimEndMs" to project.trimEndMs.coerceAtLeast(0L),
                    "subtitleJson" to project.subtitleJson?.take(64000),
                    "status" to project.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                runCatching { docRef.update(updates).await() }
                    .onFailure { e ->
                        if (e is CancellationException) throw e
                        handleFirestoreError(e, OperationType.WRITE, docPath)
                    }
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRecapProject(projectId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid ?: LOCAL_GUEST_UID
        mutateLocalStore { store ->
            store.copy(projects = store.projects.filterNot { it.id == projectId && it.ownerUserId == currentUid })
        }
        if (isLocalMode()) {
            return Result.success(Unit)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/recapProjects/$projectId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("recapProjects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createSharedMessageLink(
        message: ChatMessage,
        authorName: String,
        promptText: String
    ): Result<SharedMessageLink> = withContext(Dispatchers.IO) {
        val cleanId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val shareUrl = "https://firechat.ai/m/$cleanId"
        val currentUser = auth.currentUser
        val link = SharedMessageLink(
            shareId = cleanId,
            shareUrl = shareUrl,
            sessionId = message.sessionId.take(128),
            messageId = message.id.take(128),
            authorUid = currentUser?.uid ?: LOCAL_GUEST_UID,
            authorName = authorName.trim().ifBlank { "Firechat Ai" }.take(80),
            role = message.role.takeIf { it == "USER" || it == "MODEL" } ?: "MODEL",
            messageText = message.text.take(32000),
            promptText = promptText.trim().take(4000),
            modelUsed = message.modelUsed.orEmpty().take(120),
            attachmentType = message.attachmentType.take(32),
            createdAtMs = System.currentTimeMillis()
        )
        mutateLocalStore { store ->
            val filtered = store.sharedLinks.filterNot { it.shareId == cleanId }
            store.copy(sharedLinks = (listOf(link) + filtered).take(100))
        }
        if (currentUser != null) {
            val payload = mapOf(
                "shareId" to link.shareId,
                "shareUrl" to link.shareUrl,
                "sessionId" to link.sessionId,
                "messageId" to link.messageId,
                "authorUid" to currentUser.uid,
                "authorName" to link.authorName,
                "role" to link.role,
                "messageText" to link.messageText,
                "promptText" to link.promptText,
                "modelUsed" to link.modelUsed,
                "attachmentType" to link.attachmentType,
                "createdAtMs" to link.createdAtMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            runCatching {
                db.collection("shared_links").document(cleanId).set(payload).await()
            }.onFailure { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.CREATE, "shared_links/$cleanId")
            }
        }
        Result.success(link)
    }

    suspend fun fetchSharedMessageLink(rawLinkOrId: String): Result<SharedMessageLink?> = withContext(Dispatchers.IO) {
        val shareId = extractShareId(rawLinkOrId)
        if (shareId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid Firechat message link or ID."))
        }
        val localMatch = localStoreFlow.value.sharedLinks.firstOrNull { it.shareId == shareId }
        if (localMatch != null) {
            return@withContext Result.success(localMatch)
        }
        val localMsg = localStoreFlow.value.messages.firstOrNull { it.id == shareId }
        if (localMsg != null) {
            return@withContext Result.success(
                SharedMessageLink(
                    shareId = shareId,
                    shareUrl = "https://firechat.ai/m/$shareId",
                    sessionId = localMsg.sessionId,
                    messageId = localMsg.id,
                    authorUid = localMsg.ownerUserId,
                    authorName = "Firechat Ai",
                    role = localMsg.role,
                    messageText = localMsg.text,
                    promptText = "",
                    modelUsed = localMsg.modelUsed.orEmpty(),
                    attachmentType = localMsg.attachmentType,
                    createdAtMs = localMsg.createdAtMs
                )
            )
        }
        if (auth.currentUser == null) {
            return@withContext Result.success(null)
        }
        return@withContext try {
            val snap = db.collection("shared_links").document(shareId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val resolved = SharedMessageLink(
                    shareId = snap.getString("shareId") ?: shareId,
                    shareUrl = snap.getString("shareUrl") ?: "https://firechat.ai/m/$shareId",
                    sessionId = snap.getString("sessionId").orEmpty(),
                    messageId = snap.getString("messageId").orEmpty(),
                    authorUid = snap.getString("authorUid").orEmpty(),
                    authorName = snap.getString("authorName").orEmpty().ifBlank { "Firechat Ai" },
                    role = snap.getString("role").orEmpty().ifBlank { "MODEL" },
                    messageText = snap.getString("messageText").orEmpty(),
                    promptText = snap.getString("promptText").orEmpty(),
                    modelUsed = snap.getString("modelUsed").orEmpty(),
                    attachmentType = snap.getString("attachmentType").orEmpty().ifBlank { "NONE" },
                    createdAtMs = snap.getLong("createdAtMs") ?: System.currentTimeMillis()
                )
                mutateLocalStore { store ->
                    val filtered = store.sharedLinks.filterNot { it.shareId == resolved.shareId }
                    store.copy(sharedLinks = (listOf(resolved) + filtered).take(100))
                }
                Result.success(resolved)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "shared_links/$shareId")
            Result.failure(e)
        }
    }

    companion object {
        const val LOCAL_GUEST_UID = "local_guest"

        fun extractShareId(rawLinkOrId: String): String {
            val trimmed = rawLinkOrId.trim()
            if (trimmed.isEmpty()) return ""
            val clean = trimmed
                .substringBefore("?")
                .substringBefore("#")
                .trimEnd('/')
            val candidate = if ("/" in clean) clean.substringAfterLast("/") else clean
            return candidate.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
        }
    }
}
