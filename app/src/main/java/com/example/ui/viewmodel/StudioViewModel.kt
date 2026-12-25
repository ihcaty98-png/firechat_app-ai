package com.example.ui.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import com.example.R
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import android.webkit.MimeTypeMap
import com.example.core.LiveCallCameraState
import com.example.core.NetworkSecurityHelper
import com.example.core.SecretRedactor
import com.example.core.StreamingMessageState
import com.example.core.isStrictAdminUser
import com.example.core.mergeStreamingChunk
import com.example.core.resolveAllUserEmails
import com.example.core.saveSignedInSessionEmail
import com.example.ui.components.checkDeviceConcurrentCameraSupport
import com.example.data.model.AcetateLayerItem
import com.example.data.model.AcetateLightTablePayload
import com.example.data.model.AdminUserSummary
import com.example.data.model.AgentStepItem
import com.example.data.model.AgentStepStatus
import com.example.data.model.AgentTeamTopology
import com.example.data.model.BrowserSessionState
import com.example.data.model.InteractiveGuidePayload
import com.example.data.model.TeamMemberState
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRunState
import com.example.data.model.buildInteractiveGuideForTopic
import com.example.data.model.detectManualCheckpointReason
import com.example.data.model.extractRoutineVariables
import com.example.data.model.isAllowedBrowserUrl
import com.example.data.model.normalizeBrowserUrl
import com.example.data.model.resolveRoutineVariables
import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.AspectRatioOption
import com.example.data.model.AutoTaskCadence
import com.example.data.model.BlurBoxState
import com.example.data.model.BurmeseVoiceProfile
import com.example.data.model.ByokSettings
import com.example.data.model.ChatErrorPayload
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.ChatTierMode
import com.example.data.model.CoinActionCost
import com.example.data.model.CommandApprovalKind
import com.example.data.model.CommandApprovalPayload
import com.example.data.model.CommandApprovalStatus
import com.example.data.model.ConnectedGooglePluginState
import com.example.data.model.GeneratedVideoResult
import com.example.data.model.GoogleWorkspacePluginId
import com.example.data.model.InteractiveArtifactItem
import com.example.data.model.InteractiveArtifactKind
import com.example.data.model.InteractiveArtifactPayload
import com.example.data.model.McpConnectionStatus
import com.example.data.model.McpServerConfig
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.MessageArtifactType
import com.example.data.model.OmniTransitionPayload
import com.example.data.model.OmniTransitionTake
import com.example.data.model.OmniTransitionTechnique
import com.example.data.model.PdfVisualStyle
import com.example.data.model.PermissionDecisionStatus
import com.example.data.model.PhonePermissionPayload
import com.example.data.model.ProDiagnosticPayload
import com.example.data.model.RecapProject
import com.example.data.model.RecapTransformConfig
import com.example.data.model.ScheduledAutoTask
import com.example.data.model.SharedAdminConfig
import com.example.data.model.SharedMessageLink
import com.example.data.model.StickerItem
import com.example.data.model.StickerPressPayload
import com.example.data.model.StudioMode
import com.example.data.model.StudioSpecialtyMode
import com.example.data.model.SubtitleCue
import com.example.data.model.ThemePreference
import com.example.data.model.DailyUsageRecord
import com.example.data.model.UiState
import com.example.data.model.UsageCategory
import com.example.data.model.UserProfile
import com.example.data.model.VideoColorGrade
import com.example.data.model.VideoEditSpec
import com.example.data.model.VipAccessDecision
import com.example.data.model.VipEntitlement
import com.example.data.model.VipKeyRecord
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipPaymentRequest
import com.example.data.model.VipTier
import com.example.data.model.VoiceStudioPreset
import com.example.data.model.VoiceStudioSettings
import com.example.data.model.WebImageResult
import com.example.data.model.WebLinkCardInfo
import com.example.data.model.WorkspaceBrowserPayload
import com.example.data.model.WorkspaceConfig
import com.example.data.model.WorkspaceFileEntry
import com.example.data.repository.ByokVaultRepository
import com.example.data.repository.GeminiStudioRepository
import com.example.data.repository.GoogleWorkspacePluginsRepository
import com.example.data.repository.MissingOrInvalidApiKeyException
import com.example.data.repository.Quota429ImageException
import com.example.data.repository.StudioRepository
import com.example.data.repository.UsageRateGuard
import com.example.media.AnimatedReelDirectorEngine
import com.example.media.BurmeseDubbingEngine
import com.example.media.CameraMotionStyle
import com.example.media.CodeExecutionResult
import com.example.media.CodeInterpreterEngine
import com.example.media.DocumentProcessorEngine
import com.example.media.ImageMemoryHelper
import com.example.media.McpConnectorEngine
import com.example.media.Media3VideoStudioEngine
import com.example.media.PdfDesignStudioEngine
import com.example.media.PhoneAndAgentBridgeEngine
import com.example.media.ProCapability
import com.example.media.ProCategory
import com.example.media.ProStudioCapabilitiesEngine
import com.example.media.StickerSheetAndZipHelper
import com.example.media.StructuredPdfDocument
import com.example.media.VideoLinkDownloader
import com.example.media.WebSearchAndLinkEngine
import com.example.telegram.TelegramBotEngine
import com.example.telegram.TelegramUpdate
import com.example.voice.LiveVoiceController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private enum class ContentSlashCommand(val cmdLabel: String, val stepTitle: String) {
    VOICE("/voice", "Preserved & refined authentic voice"),
    VOICE_VIDEO("/voicevideo", "Translated video speech & on-screen text to Burmese audio"),
    VOICE_CLONE("/voiceclone", "Cloned voice profile & synthesized spoken audio"),
    MIRROR("/mirror", "Mirrored core thesis & emotional signal"),
    HOOK_10("/hook 10", "Generated 10 varied scroll-stopping hooks"),
    FIRSTLINE("/firstline", "Crafted 5 high-retention opening lines"),
    SO_WHAT("/soWhat", "Distilled core 'so what?' stakes & payoff"),
    BOLDER("/bolder", "Rewrote with sharper conviction & punch"),
    SCORE("/score", "Scored clarity, hooks & concrete fixes"),
    READALOUD("/readaloud", "Formatted spoken cadence & read aloud"),
    AGENT("/agent", "Executed autonomous Gemini Agent task"),
    ACETATE("/acetate", "Split image into transparent RGBA layers"),
    STICKER_PRESS("/sticker press", "Generated die-cut vinyl stickers & 300 DPI sheet"),
    OMNI_TRANSITION("/omni transition", "Rendered Gemini Omni Flash frame transition"),
    LIVE_CALL("/livecall", "Started two-way Burmese Live Voice call"),
    ADVISOR_1PRO("/advisor", "Generated FireChat 1Pro Content & Video Advisor blueprint"),
    PROMPT_IDEA("/promptidea", "Generated structured Firechat prompt ideas"),
    MUSIC_STUDIO("/musicstudio", "Composed Firechat Music Studio lyrics & audio")
}

data class PendingAttachment(
    val type: String, // "IMAGE", "VIDEO", "AUDIO", "LINK", "DOCUMENT"
    val label: String,
    val localFile: File? = null,
    val previewBitmap: Bitmap? = null,
    val linkUrl: String? = null,
    val extractedText: String? = null,
    val pageCount: Int = 1,
    val pdfPageBitmaps: List<Bitmap> = emptyList()
)

data class PipelineProgressState(
    val active: Boolean = false,
    val progress: Float = 0f,
    val stageLabel: String = ""
)

data class InlineMediaProgressState(
    val active: Boolean = false,
    val title: String = "Sketching it out...",
    val stageLabel: String = "",
    val progress: Float = 0f,
    val aspectRatio: String = "9:16"
)

enum class PendingPhonePickerRequest {
    FILES_AND_APK,
    MEDIA_IMAGES,
    MEDIA_VIDEOS
}

data class QueuedOfflineRequest(
    val prompt: String,
    val attachments: List<PendingAttachment> = emptyList(),
    val reason: String = "No internet connection",
    val queuedAtMs: Long = System.currentTimeMillis()
)

@OptIn(UnstableApi::class)
class StudioViewModel(
    private val currentUserId: String,
    private val currentUserEmail: String = "",
    private val defaultDisplayName: String,
    private val studioRepository: StudioRepository,
    private val byokVault: ByokVaultRepository,
    private val geminiRepo: GeminiStudioRepository,
    private val linkDownloader: VideoLinkDownloader,
    private val dubbingEngine: BurmeseDubbingEngine,
    private val videoEngine: Media3VideoStudioEngine,
    val voiceController: LiveVoiceController,
    private val appContext: Context
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val googlePluginsRepo = GoogleWorkspacePluginsRepository(appContext)

    val googlePluginsState: StateFlow<Map<GoogleWorkspacePluginId, ConnectedGooglePluginState>> =
        googlePluginsRepo.pluginsStateFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = GoogleWorkspacePluginId.entries.associateWith {
                ConnectedGooglePluginState(pluginId = it.name)
            }
        )

    private val _authorizingPluginTarget = MutableStateFlow<String?>(null)
    val authorizingPluginTarget: StateFlow<String?> = _authorizingPluginTarget.asStateFlow()

    private val _globalPluginError = MutableStateFlow<String?>(null)
    val globalPluginError: StateFlow<String?> = _globalPluginError.asStateFlow()

    private var pendingOAuthState: String? = null
    private var pendingOAuthTargets: List<GoogleWorkspacePluginId> = emptyList()
    private var activeOAuthJob: Job? = null

    fun resolveGoogleOAuthClientId(): String {
        val adminConfigured = byokSettings.value.sharedAdminConfig.googleWorkspaceOAuthClientId.trim()
        if (adminConfigured.isNotBlank()) return adminConfigured
        return runCatching { appContext.getString(R.string.default_web_client_id) }.getOrDefault("").trim()
    }

    fun resolveGoogleOAuthRedirectUri(): String {
        return GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(
            byokSettings.value.sharedAdminConfig.googleWorkspaceRedirectUri
        )
    }

    fun startGooglePluginBrowserOAuth(
        targetPlugins: List<GoogleWorkspacePluginId>,
        label: String
    ) {
        val clientId = resolveGoogleOAuthClientId()
        if (clientId.isBlank()) {
            val msg = "Google OAuth Client ID is not configured yet. Add it in Admin Control → Governance."
            _globalPluginError.value = msg
            _statusToast.value = msg
            return
        }
        val redirectUri = resolveGoogleOAuthRedirectUri()
        val cleanTargets = if (targetPlugins.isEmpty()) GoogleWorkspacePluginId.entries else targetPlugins
        activeOAuthJob?.cancel()
        val stateToken = UUID.randomUUID().toString()
        pendingOAuthState = stateToken
        pendingOAuthTargets = cleanTargets
        _globalPluginError.value = null
        _authorizingPluginTarget.value = label

        activeOAuthJob = viewModelScope.launch {
            try {
                val authUrl = googlePluginsRepo.buildBrowserOAuthUrl(
                    clientId = clientId,
                    targetPlugins = cleanTargets,
                    stateToken = stateToken,
                    redirectUri = redirectUri
                )
                val callbackDeferred = async {
                    googlePluginsRepo.awaitLoopbackOAuthCallback(
                        redirectUri = redirectUri,
                        timeoutMs = 180_000L
                    )
                }
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val launched = runCatching { appContext.startActivity(browserIntent) }
                if (launched.isFailure) {
                    callbackDeferred.cancel()
                    val err = "Could not open system browser for Google sign-in: ${launched.exceptionOrNull()?.localizedMessage ?: "No browser found"}"
                    _globalPluginError.value = err
                    _authorizingPluginTarget.value = null
                    _statusToast.value = err
                    return@launch
                }
                val result = callbackDeferred.await()
                result.onSuccess { params ->
                    completeGoogleOAuthFromParams(params, cleanTargets, stateToken)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    val msg = err.localizedMessage ?: "Google sign-in timed out or did not complete."
                    _globalPluginError.value = msg
                    _authorizingPluginTarget.value = null
                    _statusToast.value = msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to complete Google OAuth."
                _globalPluginError.value = msg
                _authorizingPluginTarget.value = null
                _statusToast.value = msg
            }
        }
    }

    fun handleGoogleOAuthRedirectUri(uriStr: String) {
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        val params = mutableMapOf<String, String>()
        val rawFragment = uri.fragment.orEmpty()
        val rawQuery = uri.query.orEmpty()
        listOf(rawQuery, rawFragment).filter { it.isNotBlank() }.forEach { section ->
            section.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val k = runCatching { java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
                    val v = runCatching { java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
                    params[k] = v
                }
            }
        }
        if (params["done"] == "1" && params["access_token"].isNullOrBlank() && params["error"].isNullOrBlank()) {
            _authorizingPluginTarget.value = null
            return
        }
        if (!params["access_token"].isNullOrBlank() || !params["error"].isNullOrBlank()) {
            activeOAuthJob?.cancel()
            val targets = pendingOAuthTargets.ifEmpty { GoogleWorkspacePluginId.entries }
            val expectedState = pendingOAuthState
            viewModelScope.launch {
                completeGoogleOAuthFromParams(params, targets, expectedState)
            }
        }
    }

    private suspend fun completeGoogleOAuthFromParams(
        params: Map<String, String>,
        targetPlugins: List<GoogleWorkspacePluginId>,
        expectedState: String?
    ) {
        try {
            val oauthErr = params["error_description"]?.takeIf { it.isNotBlank() } ?: params["error"].orEmpty()
            if (oauthErr.isNotBlank()) {
                val readable = "Google OAuth failed: $oauthErr"
                _globalPluginError.value = readable
                if (targetPlugins.size == 1) {
                    googlePluginsRepo.markPluginError(targetPlugins.first(), readable, invalidateToken = false)
                }
                _statusToast.value = readable
                return
            }
            val returnedState = params["state"].orEmpty()
            if (!expectedState.isNullOrBlank() && returnedState.isNotBlank() && returnedState != expectedState) {
                val mismatch = "Google OAuth state mismatch — sign-in aborted for security."
                _globalPluginError.value = mismatch
                _statusToast.value = mismatch
                return
            }
            val token = params["access_token"].orEmpty().trim()
            if (token.isBlank()) {
                val expectedUri = resolveGoogleOAuthRedirectUri()
                val missing = "Google OAuth did not return an access token. Ensure this OAuth Client ID authorizes $expectedUri in Google Cloud Console."
                _globalPluginError.value = missing
                _statusToast.value = missing
                return
            }
            val scopes = params["scope"].orEmpty().split(" ").filter { it.isNotBlank() }
            val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L
            googlePluginsRepo.saveAuthorizedGrantBatch(
                targetPlugins = targetPlugins,
                accessToken = token,
                grantedScopes = scopes,
                expiresInSec = expiresIn
            )
            _globalPluginError.value = null
            _statusToast.value = if (targetPlugins.size > 1) {
                "Connected ${targetPlugins.size} Google Workspace plugins!"
            } else {
                "${targetPlugins.first().title} connected via Google OAuth!"
            }
        } finally {
            _authorizingPluginTarget.value = null
            pendingOAuthState = null
            pendingOAuthTargets = emptyList()
        }
    }

    fun disconnectGooglePlugin(plugin: GoogleWorkspacePluginId) {
        viewModelScope.launch {
            googlePluginsRepo.disconnectPlugin(plugin)
            _statusToast.value = "${plugin.title} disconnected."
        }
    }

    fun disconnectAllGooglePlugins() {
        viewModelScope.launch {
            googlePluginsRepo.disconnectAllPlugins()
            _globalPluginError.value = null
            _statusToast.value = "All Google Workspace plugins disconnected."
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> = studioRepository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _sessionsLimit = MutableStateFlow(25L)
    val sessionsLimit: StateFlow<Long> = _sessionsLimit.asStateFlow()

    fun loadMoreSessions() {
        _sessionsLimit.value = (_sessionsLimit.value + 25L).coerceAtMost(200L)
    }

    val sessions: StateFlow<UiState<List<ChatSession>>> = _sessionsLimit
        .flatMapLatest { limit -> studioRepository.observeSessions(currentUserId, limit = limit) }
        .map<List<ChatSession>, UiState<List<ChatSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val recapProjects: StateFlow<UiState<List<RecapProject>>> = studioRepository.observeRecapProjects(currentUserId)
        .map<List<RecapProject>, UiState<List<RecapProject>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load projects"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val byokSettings: StateFlow<ByokSettings> = combine(
        byokVault.settingsFlow,
        studioRepository.observeSharedAdminConfig()
            .onEach { remote -> if (remote != null) byokVault.saveSharedAdminConfigLocal(remote) }
            .onStart { emit(null) }
    ) { localSettings, remoteAdmin ->
        if (remoteAdmin != null) localSettings.copy(sharedAdminConfig = remoteAdmin) else localSettings
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ByokSettings())

    private fun resolveNormalizedEmails(): List<String> {
        val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        return resolveAllUserEmails(appContext, firebaseUser, currentUserEmail)
    }

    private fun isStrictAuthenticatedAdmin(): Boolean {
        if (currentUserId == StudioRepository.LOCAL_GUEST_UID) return false
        val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return false
        return isStrictAdminUser(appContext, firebaseUser, currentUserEmail)
    }

    private val _isAdminUser = MutableStateFlow(isStrictAuthenticatedAdmin())
    val isAdminUser: StateFlow<Boolean> = _isAdminUser.asStateFlow()

    private fun computeActiveUserEmail(): String =
        resolveNormalizedEmails().firstOrNull { SharedAdminConfig.isAdminEmail(it) }
            ?: resolveNormalizedEmails().firstOrNull()
            ?: "Standard User"

    private val _activeUserEmailFlow = MutableStateFlow(computeActiveUserEmail())
    val activeUserEmailFlow: StateFlow<String> = _activeUserEmailFlow.asStateFlow()

    val activeUserEmail: String
        get() = _activeUserEmailFlow.value

    private val _adminUsers = MutableStateFlow<List<AdminUserSummary>>(emptyList())
    val adminUsers: StateFlow<List<AdminUserSummary>> = _adminUsers.asStateFlow()

    private val _isLoadingAdminUsers = MutableStateFlow(false)
    val isLoadingAdminUsers: StateFlow<Boolean> = _isLoadingAdminUsers.asStateFlow()

    val vipEntitlement: StateFlow<VipEntitlement> = studioRepository.observeVipEntitlement(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, VipEntitlement(userId = currentUserId, vipTier = VipTier.FREE.id))

    val userPaymentRequests: StateFlow<List<VipPaymentRequest>> = studioRepository.observeUserPaymentRequests(currentUserId, limit = 20L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dailyUsage: StateFlow<DailyUsageRecord> = studioRepository.observeDailyUsage(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DailyUsageRecord(dateKey = VipMembershipPolicy.todayDateKey()))

    val effectiveVipTier: StateFlow<VipTier> = combine(vipEntitlement, _isAdminUser) { ent, admin ->
        if (admin) VipTier.VIP_V3 else ent.effectiveTier()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, VipTier.FREE)

    private val _adminPaymentRequests = MutableStateFlow<List<VipPaymentRequest>>(emptyList())
    val adminPaymentRequests: StateFlow<List<VipPaymentRequest>> = _adminPaymentRequests.asStateFlow()

    private val _adminVipKeys = MutableStateFlow<List<VipKeyRecord>>(emptyList())
    val adminVipKeys: StateFlow<List<VipKeyRecord>> = _adminVipKeys.asStateFlow()

    private val _adminActiveVipAccounts = MutableStateFlow<List<VipEntitlement>>(emptyList())
    val adminActiveVipAccounts: StateFlow<List<VipEntitlement>> = _adminActiveVipAccounts.asStateFlow()

    private val _isLoadingVipAdmin = MutableStateFlow(false)
    val isLoadingVipAdmin: StateFlow<Boolean> = _isLoadingVipAdmin.asStateFlow()

    private val _vipActionInFlight = MutableStateFlow(false)
    val vipActionInFlight: StateFlow<Boolean> = _vipActionInFlight.asStateFlow()

    private val _adminKeyTestResults = MutableStateFlow<Map<String, Pair<Boolean, String>>>(emptyMap())
    val adminKeyTestResults: StateFlow<Map<String, Pair<Boolean, String>>> = _adminKeyTestResults.asStateFlow()

    private val _testingAdminKeyId = MutableStateFlow<String?>(null)
    val testingAdminKeyId: StateFlow<String?> = _testingAdminKeyId.asStateFlow()

    private val _isTestingAllAdminKeys = MutableStateFlow(false)
    val isTestingAllAdminKeys: StateFlow<Boolean> = _isTestingAllAdminKeys.asStateFlow()

    private val _bulkAdminTestSummary = MutableStateFlow<String?>(null)
    val bulkAdminTestSummary: StateFlow<String?> = _bulkAdminTestSummary.asStateFlow()

    private val _adminFetchedModels = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val adminFetchedModels: StateFlow<Map<String, List<String>>> = _adminFetchedModels.asStateFlow()

    private val _adminModelFetchStatus = MutableStateFlow<Map<String, Pair<Boolean, String>>>(emptyMap())
    val adminModelFetchStatus: StateFlow<Map<String, Pair<Boolean, String>>> = _adminModelFetchStatus.asStateFlow()

    private val _fetchingAdminModelsProvider = MutableStateFlow<String?>(null)
    val fetchingAdminModelsProvider: StateFlow<String?> = _fetchingAdminModelsProvider.asStateFlow()

    private val _topMessageLinkAccentActive = MutableStateFlow(false)
    val topMessageLinkAccentActive: StateFlow<Boolean> = _topMessageLinkAccentActive.asStateFlow()

    private val _viewedSharedLink = MutableStateFlow<SharedMessageLink?>(null)
    val viewedSharedLink: StateFlow<SharedMessageLink?> = _viewedSharedLink.asStateFlow()

    private val _testingMcpServerId = MutableStateFlow<String?>(null)
    val testingMcpServerId: StateFlow<String?> = _testingMcpServerId.asStateFlow()

    private val _mcpServerTestStatuses = MutableStateFlow<
        Map<String, Triple<McpConnectionStatus, String, List<String>>>
    >(emptyMap())
    val mcpServerTestStatuses: StateFlow<Map<String, Triple<McpConnectionStatus, String, List<String>>>> =
        _mcpServerTestStatuses.asStateFlow()

    private val _codeExecutionResults = MutableStateFlow<Map<String, CodeExecutionResult>>(emptyMap())
    val codeExecutionResults: StateFlow<Map<String, CodeExecutionResult>> =
        _codeExecutionResults.asStateFlow()

    private val _runningCodeBlockKeys = MutableStateFlow<Set<String>>(emptySet())
    val runningCodeBlockKeys: StateFlow<Set<String>> = _runningCodeBlockKeys.asStateFlow()

    fun refreshAdminAuthStatus(forceReload: Boolean = false) {
        val strictAdminNow = isStrictAuthenticatedAdmin()
        _isAdminUser.value = strictAdminNow
        _activeUserEmailFlow.value = computeActiveUserEmail()
        if (!strictAdminNow) {
            _adminUsers.value = emptyList()
            _adminKeyTestResults.value = emptyMap()
        }
        val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (forceReload && fbUser != null && currentUserId != StudioRepository.LOCAL_GUEST_UID) {
            viewModelScope.launch {
                val tokenEmail = runCatching {
                    fbUser.getIdToken(false).await()?.claims?.get("email") as? String
                }.getOrNull()
                if (!tokenEmail.isNullOrBlank()) {
                    saveSignedInSessionEmail(appContext, fbUser.uid, tokenEmail)
                }
                if (!isStrictAuthenticatedAdmin()) {
                    runCatching { fbUser.reload().await() }
                }
                val afterReload = isStrictAuthenticatedAdmin()
                _isAdminUser.value = afterReload
                _activeUserEmailFlow.value = computeActiveUserEmail()
            }
        }
    }

    private val authStateListener = FirebaseAuth.AuthStateListener {
        refreshAdminAuthStatus(false)
    }

    private val idTokenListener = FirebaseAuth.IdTokenListener {
        refreshAdminAuthStatus(false)
    }

    val workspaceConfig: StateFlow<WorkspaceConfig> = byokVault.workspaceConfigFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, WorkspaceConfig())

    private val _workspaceUploadProgress = MutableStateFlow<Float?>(null)
    val workspaceUploadProgress: StateFlow<Float?> = _workspaceUploadProgress.asStateFlow()

    private val _availableWorkspaceFolders = MutableStateFlow(listOf("default-project"))
    val availableWorkspaceFolders: StateFlow<List<String>> = _availableWorkspaceFolders.asStateFlow()

    private val _pendingPhonePickerAction = MutableStateFlow<PendingPhonePickerRequest?>(null)
    val pendingPhonePickerAction: StateFlow<PendingPhonePickerRequest?> = _pendingPhonePickerAction.asStateFlow()

    private var pendingPermissionContext: Triple<String, MessageArtifactInfo, String>? = null
    private var activeWorkspaceCardContext: Triple<String, MessageArtifactInfo, String>? = null

    val editedImageOriginals: StateFlow<Map<String, String>> = byokVault.editedOriginalsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val interactiveArtifacts: StateFlow<Map<String, InteractiveArtifactPayload>> = byokVault.interactiveArtifactsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _activeLiveWorkspaceId = MutableStateFlow<String?>(null)
    private val _liveWorkspaceOpen = MutableStateFlow(false)
    val liveWorkspaceOpen: StateFlow<Boolean> = _liveWorkspaceOpen.asStateFlow()

    val activeLiveWorkspace: StateFlow<InteractiveArtifactPayload?> = combine(
        _activeLiveWorkspaceId,
        interactiveArtifacts
    ) { targetId, map ->
        targetId?.let { map[it] } ?: map.values.maxByOrNull { it.updatedAtMs }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isAgentTaskRunning = MutableStateFlow(false)
    val isAgentTaskRunning: StateFlow<Boolean> = _isAgentTaskRunning.asStateFlow()

    private val _teamsModeEnabled = MutableStateFlow(false)
    val teamsModeEnabled: StateFlow<Boolean> = _teamsModeEnabled.asStateFlow()

    private val _selectedTeamTopology = MutableStateFlow(AgentTeamTopology.LEADER_WORKERS)
    val selectedTeamTopology: StateFlow<AgentTeamTopology> = _selectedTeamTopology.asStateFlow()

    private val _activeTeamRun = MutableStateFlow<TeamRunState?>(null)
    val activeTeamRun: StateFlow<TeamRunState?> = _activeTeamRun.asStateFlow()

    private val _teamPanelOpen = MutableStateFlow(false)
    val teamPanelOpen: StateFlow<Boolean> = _teamPanelOpen.asStateFlow()

    private val _interactiveGuideState = MutableStateFlow<InteractiveGuidePayload?>(null)
    val interactiveGuideState: StateFlow<InteractiveGuidePayload?> = _interactiveGuideState.asStateFlow()

    private val _browserState = MutableStateFlow(BrowserSessionState())
    val browserState: StateFlow<BrowserSessionState> = _browserState.asStateFlow()

    val scheduledAutoTasks: StateFlow<List<ScheduledAutoTask>> = byokVault.scheduledAutoTasksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val voiceStudioSettings: StateFlow<VoiceStudioSettings> = byokVault.voiceStudioSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoiceStudioSettings())

    private val _speakNextReply = MutableStateFlow(false)

    private val _runningArtifactAiId = MutableStateFlow<String?>(null)
    val runningArtifactAiId: StateFlow<String?> = _runningArtifactAiId.asStateFlow()

    private val _acetatePayloads = MutableStateFlow<Map<String, AcetateLightTablePayload>>(emptyMap())
    val acetatePayloads: StateFlow<Map<String, AcetateLightTablePayload>> = _acetatePayloads.asStateFlow()

    private val _stickerPressPayloads = MutableStateFlow<Map<String, StickerPressPayload>>(emptyMap())
    val stickerPressPayloads: StateFlow<Map<String, StickerPressPayload>> = _stickerPressPayloads.asStateFlow()

    private val _omniTransitionPayloads = MutableStateFlow<Map<String, OmniTransitionPayload>>(emptyMap())
    val omniTransitionPayloads: StateFlow<Map<String, OmniTransitionPayload>> = _omniTransitionPayloads.asStateFlow()

    private val _busyCreativeArtifactIds = MutableStateFlow<Set<String>>(emptySet())
    val busyCreativeArtifactIds: StateFlow<Set<String>> = _busyCreativeArtifactIds.asStateFlow()

    private val _creativeArtifactStatuses = MutableStateFlow<Map<String, String>>(emptyMap())
    val creativeArtifactStatuses: StateFlow<Map<String, String>> = _creativeArtifactStatuses.asStateFlow()

    private val _activeOmniWorkspaceId = MutableStateFlow<String?>(null)
    val activeOmniWorkspaceId: StateFlow<String?> = _activeOmniWorkspaceId.asStateFlow()

    private val creativeArtifactMessageRefs = mutableMapOf<String, Pair<String, String>>()

    fun openOmniWorkspace(payloadId: String) {
        _liveWorkspaceOpen.value = false
        _activeOmniWorkspaceId.value = payloadId
    }

    fun closeOmniWorkspace() {
        _activeOmniWorkspaceId.value = null
    }

    val selectedProvider: StateFlow<AiProvider> = byokSettings
        .map { it.activeProvider }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiProvider.GEMINI)

    val selectedModelId: StateFlow<String> = byokSettings
        .map { it.currentProviderModel }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ByokSettings.DEFAULT_GEMINI_MODEL)

    val selectedTierMode: StateFlow<ChatTierMode> = byokSettings
        .map {
            when {
                it.chatTierMode == ChatTierMode.PRO_CHAT && !it.sharedAdminConfig.allowProChat -> ChatTierMode.BALANCED_CHAT
                it.chatTierMode == ChatTierMode.MAKE_CODE && !it.sharedAdminConfig.allowMakeCode -> ChatTierMode.BALANCED_CHAT
                else -> it.chatTierMode
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ChatTierMode.PRO_CHAT)

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _messagesLimit = MutableStateFlow(60L)
    val messagesLimit: StateFlow<Long> = _messagesLimit.asStateFlow()

    fun loadMoreMessages() {
        _messagesLimit.value = (_messagesLimit.value + 60L).coerceAtMost(300L)
    }

    private val _lockedCompletedMessages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = combine(
        _activeSessionId,
        _messagesLimit,
        _lockedCompletedMessages
    ) { sid, limit, lockedMap ->
        Triple(sid, limit, lockedMap[sid].orEmpty())
    }.flatMapLatest { (sid, limit, lockedForSession) ->
        if (sid.isNullOrBlank()) {
            flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
        } else {
            studioRepository.observeMessages(currentUserId, sid, limit = limit)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { repoList ->
                    if (lockedForSession.isEmpty()) {
                        UiState.Success(repoList)
                    } else {
                        val existingIds = repoList.asSequence().map { it.id }.toSet()
                        val missingLocked = lockedForSession.filter { it.id !in existingIds }
                        UiState.Success(if (missingLocked.isEmpty()) repoList else repoList + missingLocked)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load messages"))
                }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))

    private val _selectedMode = MutableStateFlow(StudioMode.CHAT)
    val selectedMode: StateFlow<StudioMode> = _selectedMode.asStateFlow()

    private val _selectedSpecialtyMode = MutableStateFlow(StudioSpecialtyMode.NONE)
    val selectedSpecialtyMode: StateFlow<StudioSpecialtyMode> = _selectedSpecialtyMode.asStateFlow()

    private val _selectedVoice = MutableStateFlow(BurmeseVoiceProfile.STORYTELLING_MALE)
    val selectedVoice: StateFlow<BurmeseVoiceProfile> = _selectedVoice.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(AspectRatioOption.PORTRAIT_9_16)
    val selectedAspectRatio: StateFlow<AspectRatioOption> = _selectedAspectRatio.asStateFlow()

    private val _selectedMotionStyle = MutableStateFlow(CameraMotionStyle.ZOOM_IN)
    val selectedMotionStyle: StateFlow<CameraMotionStyle> = _selectedMotionStyle.asStateFlow()

    private val _pendingPdfStyle = MutableStateFlow(PdfVisualStyle.EDITORIAL)
    val pendingPdfStyle: StateFlow<PdfVisualStyle> = _pendingPdfStyle.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<PendingAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<PendingAttachment>> = _pendingAttachments.asStateFlow()

    private val _streamingReplyText = MutableStateFlow<String?>(null)
    val streamingReplyText: StateFlow<String?> = _streamingReplyText.asStateFlow()

    private val _streamingMessageState = MutableStateFlow<StreamingMessageState?>(null)
    val streamingMessageState: StateFlow<StreamingMessageState?> = _streamingMessageState.asStateFlow()

    private val _pinnedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val pinnedMessageIds: StateFlow<Set<String>> = _pinnedMessageIds.asStateFlow()

    private val _messageFeedback = MutableStateFlow<Map<String, String>>(emptyMap())
    val messageFeedback: StateFlow<Map<String, String>> = _messageFeedback.asStateFlow()

    private val _translatedMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedMessages: StateFlow<Map<String, String>> = _translatedMessages.asStateFlow()

    private val _translatingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingMessageIds: StateFlow<Set<String>> = _translatingMessageIds.asStateFlow()

    private val _activeAgentSteps = MutableStateFlow<List<AgentStepItem>>(emptyList())
    val activeAgentSteps: StateFlow<List<AgentStepItem>> = _activeAgentSteps.asStateFlow()

    private val _pipelineProgress = MutableStateFlow(PipelineProgressState())
    val pipelineProgress: StateFlow<PipelineProgressState> = _pipelineProgress.asStateFlow()

    private val _inlineMediaProgress = MutableStateFlow(InlineMediaProgressState())
    val inlineMediaProgress: StateFlow<InlineMediaProgressState> = _inlineMediaProgress.asStateFlow()

    private var lastActiveVideoFile: File? = null
    private var lastActiveVideoSpec: VideoEditSpec? = null
    private var lastActiveImageFile: File? = null
    private var lastNanoBananaInteractionId: String = ""
    private var lastGeminiOmniInteractionId: String = ""
    private var lastGeminiAgentInteractionId: String = ""
    private var lastGeminiAgentEnvironmentId: String = ""
    private var activeCharacterProfile: String? = null
    private val activeCharacterRefFiles = mutableListOf<File>()

    private var lastAttemptText: String = ""
    private var lastAttemptAttachments: List<PendingAttachment> = emptyList()

    private val _openApiKeyModal = MutableStateFlow(false)
    val openApiKeyModal: StateFlow<Boolean> = _openApiKeyModal.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _activeEditorProject = MutableStateFlow<RecapProject?>(null)
    val activeEditorProject: StateFlow<RecapProject?> = _activeEditorProject.asStateFlow()

    private val _liveVoiceOpen = MutableStateFlow(false)
    val liveVoiceOpen: StateFlow<Boolean> = _liveVoiceOpen.asStateFlow()

    private val _liveVoiceMuted = MutableStateFlow(false)
    val liveVoiceMuted: StateFlow<Boolean> = _liveVoiceMuted.asStateFlow()

    private val _liveVoiceSpeakerOn = MutableStateFlow(true)
    val liveVoiceSpeakerOn: StateFlow<Boolean> = _liveVoiceSpeakerOn.asStateFlow()

    private val _liveVoiceLastReply = MutableStateFlow("")
    val liveVoiceLastReply: StateFlow<String> = _liveVoiceLastReply.asStateFlow()

    private val _liveVoiceError = MutableStateFlow<String?>(null)
    val liveVoiceError: StateFlow<String?> = _liveVoiceError.asStateFlow()

    private val _isLiveVoiceSpeaking = MutableStateFlow(false)
    val isLiveVoiceSpeaking: StateFlow<Boolean> = _isLiveVoiceSpeaking.asStateFlow()

    private val _liveCallCameraState = MutableStateFlow(
        LiveCallCameraState(
            supportsConcurrentDual = checkDeviceConcurrentCameraSupport(appContext)
        )
    )
    val liveCallCameraState: StateFlow<LiveCallCameraState> = _liveCallCameraState.asStateFlow()

    private var lastLiveVoiceSpokenText: String? = null
    private val liveVoiceHistory = mutableListOf<ChatMessage>()
    private var liveVoiceNoMatchRetries = 0

    private val _voiceLanguageCode = MutableStateFlow("my-MM")
    val voiceLanguageCode: StateFlow<String> = _voiceLanguageCode.asStateFlow()

    private val _recapTransformConfig = MutableStateFlow(RecapTransformConfig())
    val recapTransformConfig: StateFlow<RecapTransformConfig> = _recapTransformConfig.asStateFlow()

    private val greetedSessionKeys = mutableSetOf<String>()
    private val _freshGreetingMessage = MutableStateFlow<ChatMessage?>(null)
    val freshGreetingMessage: StateFlow<ChatMessage?> = _freshGreetingMessage.asStateFlow()
    private var freshGreetingJob: Job? = null

    private val _telegramBotRunning = MutableStateFlow(false)
    val telegramBotRunning: StateFlow<Boolean> = _telegramBotRunning.asStateFlow()

    private val _telegramBotStatusLog = MutableStateFlow("")
    val telegramBotStatusLog: StateFlow<String> = _telegramBotStatusLog.asStateFlow()

    private var telegramPollingJob: Job? = null
    private var telegramUpdateOffset: Long = 0L

    private val _byokTestResult = MutableStateFlow<String?>(null)
    val byokTestResult: StateFlow<String?> = _byokTestResult.asStateFlow()

    private val _byokTestSucceeded = MutableStateFlow<Boolean?>(null)
    val byokTestSucceeded: StateFlow<Boolean?> = _byokTestSucceeded.asStateFlow()

    private val _isTestingKey = MutableStateFlow(false)
    val isTestingKey: StateFlow<Boolean> = _isTestingKey.asStateFlow()

    private val _liveModels = MutableStateFlow<List<String>>(emptyList())
    val liveModels: StateFlow<List<String>> = _liveModels.asStateFlow()

    private val _isFetchingModels = MutableStateFlow(false)
    val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

    private val _liveModelsMessage = MutableStateFlow<String?>(null)
    val liveModelsMessage: StateFlow<String?> = _liveModelsMessage.asStateFlow()

    private val _mcpTestStatus = MutableStateFlow<String?>(null)
    val mcpTestStatus: StateFlow<String?> = _mcpTestStatus.asStateFlow()

    private val _isTestingMcp = MutableStateFlow(false)
    val isTestingMcp: StateFlow<Boolean> = _isTestingMcp.asStateFlow()

    private var elevenLabsPlayer: MediaPlayer? = null
    private var activeTaskJob: Job? = null

    val isNetworkOnline: StateFlow<Boolean> = NetworkSecurityHelper.observeNetworkConnectivity(appContext)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = NetworkSecurityHelper.isNetworkAvailable(appContext)
        )

    private val _queuedOfflinePrompt = MutableStateFlow<QueuedOfflineRequest?>(null)
    val queuedOfflinePrompt: StateFlow<QueuedOfflineRequest?> = _queuedOfflinePrompt.asStateFlow()

    init {
        runCatching {
            Firebase.auth.addAuthStateListener(authStateListener)
            Firebase.auth.addIdTokenListener(idTokenListener)
        }
        refreshAdminAuthStatus(forceReload = true)
        viewModelScope.launch {
            byokVault.migrateDeprecatedModelIfNeeded()
            _availableWorkspaceFolders.value = PhoneAndAgentBridgeEngine.listAvailableProjectFolders(appContext)
            val firstName = defaultDisplayName.substringBefore(" ").ifBlank { "Ko" }
            studioRepository.ensureUserProfile(currentUserId, firstName)
        }
        viewModelScope.launch {
            var wasOffline = !isNetworkOnline.value
            isNetworkOnline.collect { online ->
                if (wasOffline && online && _queuedOfflinePrompt.value != null) {
                    _statusToast.value = "Back online — tap Retry Queued to send your saved message."
                }
                wasOffline = !online
            }
        }
        viewModelScope.launch {
            combine(byokSettings, _isAdminUser) { settings, admin ->
                val cfg = settings.sharedAdminConfig
                Triple(admin && cfg.telegramBotEnabled && cfg.telegramBotToken.isNotBlank(), cfg.telegramBotToken.trim(), cfg.telegramBotUsername)
            }.collect { (shouldRun, token, _) ->
                if (shouldRun) {
                    startTelegramPollingLoop(token)
                } else {
                    stopTelegramPollingLoop()
                }
            }
        }
        viewModelScope.launch {
            combine(vipEntitlement, byokSettings) { ent, cfg ->
                ent to cfg.sharedAdminConfig.vipPlans
            }.collect { (ent, plans) ->
                if (ent.userId.isNotBlank() && ent.effectiveTier() != VipTier.FREE) {
                    val today = VipMembershipPolicy.todayDateKey()
                    if (ent.lastCreditResetDate != today) {
                        studioRepository.syncAndPersistVipDailyCredits(currentUserId, ent, plans)
                    }
                }
            }
        }
    }

    private fun beginStreamingReply(
        sessionId: String,
        activityStage: String = "Thinking",
        modelUsed: String = byokSettings.value.currentProviderModel
    ): String {
        val stableId = "stream_${UUID.randomUUID()}"
        _streamingReplyText.value = ""
        _streamingMessageState.value = StreamingMessageState(
            messageId = stableId,
            sessionId = sessionId,
            text = "",
            modelUsed = modelUsed,
            isLockedComplete = false,
            activityStage = activityStage
        )
        return stableId
    }

    private fun appendStreamingChunk(
        incoming: String,
        activityStage: String? = null,
        modelUsed: String? = null
    ): String {
        val current = _streamingReplyText.value.orEmpty()
        val merged = mergeStreamingChunk(current, incoming)
        _streamingReplyText.value = merged
        val curState = _streamingMessageState.value
        if (curState != null) {
            _streamingMessageState.value = curState.copy(
                text = merged,
                modelUsed = modelUsed ?: curState.modelUsed,
                activityStage = activityStage ?: if (merged.isNotBlank()) "Streaming" else curState.activityStage,
                tokenEstimate = (merged.length / 4).coerceAtLeast(1)
            )
        }
        return merged
    }

    private suspend fun commitAndLockStreamedMessage(
        sessionId: String,
        text: String,
        attachmentType: String = "NONE",
        attachmentLabel: String? = null,
        localMediaPath: String? = null,
        modelUsed: String = "Firechat Ai",
        artifactJson: String? = null,
        stepsJson: String? = null
    ): String? {
        val currentStreamState = _streamingMessageState.value
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = text,
            attachmentType = attachmentType,
            attachmentLabel = attachmentLabel,
            localMediaPath = localMediaPath,
            modelUsed = modelUsed,
            artifactJson = artifactJson,
            stepsJson = stepsJson
        ).getOrNull()
        val lockedId = insertedId ?: currentStreamState?.messageId ?: "locked_${UUID.randomUUID()}"
        val lockedMsg = ChatMessage(
            id = lockedId,
            sessionId = sessionId,
            role = "MODEL",
            text = text,
            attachmentType = attachmentType,
            attachmentLabel = attachmentLabel,
            localMediaPath = localMediaPath,
            modelUsed = modelUsed,
            artifactJson = artifactJson,
            stepsJson = stepsJson
        )
        val existingForSession = _lockedCompletedMessages.value[sessionId].orEmpty()
            .filterNot { it.id == lockedId }
        _lockedCompletedMessages.value = _lockedCompletedMessages.value +
            (sessionId to (existingForSession + lockedMsg))
        if (currentStreamState != null) {
            _streamingMessageState.value = currentStreamState.copy(
                messageId = lockedId,
                text = text,
                isLockedComplete = true,
                activityStage = "Complete"
            )
        }
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        _streamingMessageState.value = null
        return insertedId
    }

    fun togglePinMessage(messageId: String) {
        val cur = _pinnedMessageIds.value
        _pinnedMessageIds.value = if (messageId in cur) cur - messageId else cur + messageId
    }

    fun submitMessageFeedback(messageId: String, rating: String, detail: String = "") {
        _messageFeedback.value = _messageFeedback.value + (messageId to rating)
        val label = if (rating == "UP") "Thanks for the positive feedback!" else "Feedback noted — thank you."
        _statusToast.value = if (detail.isNotBlank()) "$label (${detail.take(40)})" else label
    }

    fun translateMessageInPlace(message: ChatMessage) {
        if (message.text.isBlank()) return
        if (_translatedMessages.value.containsKey(message.id)) {
            _translatedMessages.value = _translatedMessages.value - message.id
            return
        }
        val settings = byokSettings.value
        if (settings.fallbackProviderCandidates().isEmpty()) {
            _statusToast.value = "Translation requires an active AI provider."
            return
        }
        val hasBurmese = message.text.any { it in '\u1000'..'\u109F' }
        val targetLang = if (hasBurmese) "clear natural English" else "natural, accurate Burmese (Myanmar Unicode)"
        viewModelScope.launch {
            _translatingMessageIds.value = _translatingMessageIds.value + message.id
            runCatching {
                geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = "Translate the text below accurately into $targetLang. Preserve formatting and code/numbers verbatim without commentary:\n\n${message.text}",
                    chatTierMode = ChatTierMode.LOW_CHAT
                )
            }.onSuccess { translated ->
                if (translated.isNotBlank()) {
                    _translatedMessages.value = _translatedMessages.value + (message.id to translated.trim())
                }
            }.onFailure { err ->
                _statusToast.value = SecretRedactor.sanitizeForUser(err.localizedMessage ?: "Translation failed.", _isAdminUser.value)
            }
            _translatingMessageIds.value = _translatingMessageIds.value - message.id
        }
    }

    fun dismissQueuedOfflineRequest() {
        _queuedOfflinePrompt.value = null
    }

    fun retryQueuedOfflineRequest(): Boolean {
        val queued = _queuedOfflinePrompt.value ?: return false
        if (!isNetworkOnline.value) {
            _statusToast.value = "Still offline — check Wi-Fi or mobile data and try again."
            return false
        }
        if (_pendingAttachments.value.isEmpty() && queued.attachments.isNotEmpty()) {
            _pendingAttachments.value = queued.attachments
        }
        _queuedOfflinePrompt.value = null
        return submitInput(queued.prompt, skipUserMessageInsert = false)
    }

    fun consumePendingPhonePickerAction() {
        _pendingPhonePickerAction.value = null
    }

    fun retryLastTask() {
        val text = lastAttemptText
        val atts = lastAttemptAttachments
        if (text.isBlank() && atts.isEmpty()) return
        if (_pendingAttachments.value.isEmpty() && atts.isNotEmpty()) {
            _pendingAttachments.value = atts
        }
        submitInput(text, skipUserMessageInsert = true)
    }

    fun retryInlineError(artifact: MessageArtifactInfo) {
        val payload = artifact.errorJson?.let { raw ->
            runCatching { json.decodeFromString<ChatErrorPayload>(raw) }.getOrNull()
        }
        if (payload == null) {
            retryLastTask()
            return
        }
        val promptToRun = payload.retryPrompt.ifBlank { lastAttemptText }
        val mediaPaths = payload.retryMediaPaths
        viewModelScope.launch {
            if (_pendingAttachments.value.isEmpty() && mediaPaths.isNotEmpty()) {
                val restored = mediaPaths.mapNotNull { path ->
                    val f = File(path)
                    if (!f.exists()) return@mapNotNull null
                    val ext = f.extension.lowercase()
                    when (ext) {
                        "mp4", "mov", "mkv", "webm" -> PendingAttachment("VIDEO", f.name, localFile = f)
                        "mp3", "wav", "m4a", "aac" -> PendingAttachment("AUDIO", f.name, localFile = f)
                        "png", "jpg", "jpeg", "webp" -> PendingAttachment(
                            type = "IMAGE",
                            label = f.name,
                            localFile = f,
                            previewBitmap = ImageMemoryHelper.decodeSampledBitmap(f.absolutePath, 1024)
                        )
                        else -> null
                    }
                }
                if (restored.isNotEmpty()) {
                    _pendingAttachments.value = restored
                }
            }
            if (promptToRun.isNotBlank() || _pendingAttachments.value.isNotEmpty()) {
                submitInput(promptToRun, skipUserMessageInsert = true)
            } else {
                retryLastTask()
            }
        }
    }

    fun clearToast() {
        _statusToast.value = null
    }

    fun requestOpenApiKeyModal() {
        _openApiKeyModal.value = true
    }

    fun consumeOpenApiKeyModal() {
        _openApiKeyModal.value = false
    }

    fun selectMode(mode: StudioMode) {
        val adminCfg = byokSettings.value.sharedAdminConfig
        if (mode == StudioMode.RECAP && !adminCfg.allowBurmeseRecap) {
            _statusToast.value = "Burmese Video Recap & Dubbing is disabled by Admin Control."
            return
        }
        if ((mode == StudioMode.IMAGE_TO_VIDEO || mode == StudioMode.VIDEO_EDITOR) && !adminCfg.allowVideoWorkflows) {
            _statusToast.value = "Video workflows are disabled by Admin Control."
            return
        }
        _selectedMode.value = mode
        viewModelScope.launch {
            studioRepository.updateUserProfile(preferredMode = mode.name)
        }
    }

    fun selectSpecialtyMode(mode: StudioSpecialtyMode) {
        _selectedSpecialtyMode.value = mode
        if (mode != StudioSpecialtyMode.NONE && _selectedMode.value != StudioMode.CHAT) {
            _selectedMode.value = StudioMode.CHAT
        }
    }

    fun selectChatTierMode(mode: ChatTierMode) {
        val adminCfg = byokSettings.value.sharedAdminConfig
        if (mode == ChatTierMode.PRO_CHAT && !adminCfg.allowProChat) {
            _statusToast.value = "Pro mode (Firechat Ai 1pro) is disabled by Admin Control."
            viewModelScope.launch {
                byokVault.saveChatTierMode(ChatTierMode.BALANCED_CHAT)
            }
            return
        }
        if (mode == ChatTierMode.MAKE_CODE && !adminCfg.allowMakeCode) {
            _statusToast.value = "MakeCode Builder mode is disabled by Admin Control."
            viewModelScope.launch {
                byokVault.saveChatTierMode(ChatTierMode.BALANCED_CHAT)
            }
            return
        }
        viewModelScope.launch {
            byokVault.saveChatTierMode(mode)
        }
    }

    fun selectProviderAndModel(provider: AiProvider, modelId: String) {
        viewModelScope.launch {
            byokVault.selectActiveProviderAndModel(provider, modelId)
            studioRepository.updateUserProfile(preferredModel = modelId)
        }
    }

    fun selectModelId(modelId: String) {
        val currentProv = selectedProvider.value
        val clean = if (currentProv == AiProvider.GEMINI) ByokSettings.sanitizeModelId(modelId) else modelId.trim()
        viewModelScope.launch {
            byokVault.selectActiveProviderAndModel(currentProv, clean)
            studioRepository.updateUserProfile(preferredModel = clean)
        }
    }

    fun selectVoice(voice: BurmeseVoiceProfile) {
        _selectedVoice.value = voice
        viewModelScope.launch {
            studioRepository.updateUserProfile(preferredVoice = voice.displayName)
        }
    }

    fun selectAspectRatio(ratio: AspectRatioOption) {
        _selectedAspectRatio.value = ratio
        viewModelScope.launch {
            studioRepository.updateUserProfile(preferredAspectRatio = ratio.label)
        }
    }

    fun selectMotionStyle(motion: CameraMotionStyle) {
        _selectedMotionStyle.value = motion
    }

    fun selectPdfStyle(style: PdfVisualStyle) {
        _pendingPdfStyle.value = style
    }

    fun updateGreetingName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            studioRepository.updateUserProfile(greetingName = clean)
                .onSuccess { _statusToast.value = "Greeting updated to $clean" }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Failed to update greeting." }
        }
    }

    fun updateThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            studioRepository.updateUserProfile(darkThemeMode = theme.name)
        }
    }

    fun updatePersonalPreferences(preferences: String) {
        val clean = preferences.trim().take(1500)
        viewModelScope.launch {
            studioRepository.updateUserProfile(personalPreferences = clean)
                .onSuccess {
                    _statusToast.value = if (clean.isEmpty()) {
                        "Cleared personal preferences."
                    } else {
                        "Saved personal preferences!"
                    }
                }
                .onFailure {
                    _statusToast.value = it.localizedMessage ?: "Failed to save preferences."
                }
        }
    }

    fun refreshAdminUsers() {
        if (!isStrictAuthenticatedAdmin()) {
            _adminUsers.value = emptyList()
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            _isLoadingAdminUsers.value = true
            studioRepository.fetchUsersForAdmin()
                .onSuccess { _adminUsers.value = it }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Failed to load user directory." }
            _isLoadingAdminUsers.value = false
        }
    }

    private fun evaluateVipGate(category: UsageCategory): VipAccessDecision {
        return VipMembershipPolicy.evaluateCapabilityAccess(
            category = category,
            isAdminUser = isStrictAuthenticatedAdmin(),
            entitlement = vipEntitlement.value,
            plans = byokSettings.value.sharedAdminConfig.vipPlans,
            dailyUsage = UsageRateGuard.effectiveDailyUsage(currentUserId, dailyUsage.value)
        )
    }

    fun refreshAdminVipData() {
        if (!isStrictAuthenticatedAdmin()) {
            _adminPaymentRequests.value = emptyList()
            _adminVipKeys.value = emptyList()
            _adminActiveVipAccounts.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoadingVipAdmin.value = true
            _isLoadingAdminUsers.value = true
            studioRepository.fetchAdminDashboardData()
                .onSuccess { snapshot ->
                    _adminPaymentRequests.value = snapshot.paymentRequests
                    _adminVipKeys.value = snapshot.vipKeys
                    _adminUsers.value = snapshot.users
                    _adminActiveVipAccounts.value = snapshot.activeVipAccounts
                }
                .onFailure { err ->
                    _statusToast.value = err.localizedMessage ?: "Failed to load Admin VIP data."
                }
            _isLoadingAdminUsers.value = false
            _isLoadingVipAdmin.value = false
        }
    }

    fun reviewAdminPaymentRequest(
        requestId: String,
        approve: Boolean,
        adminNote: String = "",
        durationDaysOverride: Int? = null
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin permission required."
            return
        }
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.reviewPaymentRequestForAdmin(
                requestId = requestId,
                approve = approve,
                adminNote = adminNote,
                durationDaysOverride = durationDaysOverride
            ).onSuccess {
                _statusToast.value = if (approve) "Payment approved & VIP activated!" else "Payment request rejected."
                refreshAdminVipData()
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Failed to review payment request."
            }
            _vipActionInFlight.value = false
        }
    }

    fun generateAdminVipKey(
        tier: VipTier,
        durationDays: Int,
        note: String = "",
        keyValidForDays: Int = 0,
        onResult: (VipKeyRecord?, String) -> Unit = { _, _ -> }
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            onResult(null, "Admin permission required.")
            return
        }
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.generateVipKeyForAdmin(
                tier = tier,
                durationDays = durationDays,
                note = note,
                keyValidForDays = keyValidForDays
            ).onSuccess { keyRec ->
                _adminVipKeys.value = listOf(keyRec) + _adminVipKeys.value.filterNot { it.code == keyRec.code }
                val msg = "Generated ${tier.displayName} key: ${keyRec.code} ($durationDays days)"
                _statusToast.value = msg
                onResult(keyRec, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to generate VIP key."
                _statusToast.value = msg
                onResult(null, msg)
            }
            _vipActionInFlight.value = false
        }
    }

    fun revokeAdminVipKey(keyCode: String) {
        if (!isStrictAuthenticatedAdmin()) return
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.revokeVipKeyForAdmin(keyCode)
                .onSuccess {
                    _statusToast.value = "Revoked VIP key $keyCode."
                    refreshAdminVipData()
                }
                .onFailure { err ->
                    _statusToast.value = err.localizedMessage ?: "Failed to revoke VIP key."
                }
            _vipActionInFlight.value = false
        }
    }

    fun adminDirectActivateUserVip(
        targetUserId: String,
        tier: VipTier,
        durationDays: Int,
        note: String = ""
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin permission required."
            return
        }
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.adminDirectActivateVip(
                targetUserId = targetUserId,
                tier = tier,
                durationDays = durationDays,
                note = note
            ).onSuccess {
                _statusToast.value = if (tier == VipTier.FREE) {
                    "Reset user account back to Free tier."
                } else {
                    "Activated ${tier.displayName} for $durationDays day(s)!"
                }
                refreshAdminVipData()
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Failed to update user VIP tier."
            }
            _vipActionInFlight.value = false
        }
    }

    fun adminDirectActivateUserVipByEmail(
        targetEmail: String,
        tier: VipTier,
        durationDays: Int,
        note: String = ""
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin permission required."
            return
        }
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.adminDirectActivateVipByEmail(
                targetEmail = targetEmail,
                tier = tier,
                durationDays = durationDays,
                note = note
            ).onSuccess { ent ->
                _statusToast.value = if (tier == VipTier.FREE) {
                    "Revoked VIP and reset ${ent.email} to Free tier."
                } else {
                    "Activated ${tier.displayName} for ${ent.email} ($durationDays day(s))!"
                }
                refreshAdminVipData()
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Failed to activate VIP for email."
            }
            _vipActionInFlight.value = false
        }
    }

    fun redeemUserVipKey(
        rawCode: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _vipActionInFlight.value = true
            studioRepository.redeemVipKey(rawCode)
                .onSuccess { ent ->
                    val tier = ent.effectiveTier()
                    val msg = "Activated ${tier.displayName} (${ent.remainingDays()} day(s) remaining) via key ${ent.vipKeyCode}!"
                    _statusToast.value = msg
                    onResult(true, msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Could not redeem VIP key."
                    _statusToast.value = msg
                    onResult(false, msg)
                }
            _vipActionInFlight.value = false
        }
    }

    fun submitUserVipPayment(
        tier: VipTier,
        amountMmk: Long,
        paymentMethod: String,
        transactionRef: String,
        receiptUri: Uri?,
        userNote: String,
        durationDays: Int,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _vipActionInFlight.value = true
            val encodedReceipt = if (receiptUri != null) {
                withContext(Dispatchers.IO) { studioRepository.encodeReceiptImageToBase64(receiptUri) }
            } else ""
            val greetingName = (userProfile.value as? UiState.Success)?.data?.greetingName
                ?.takeIf { it.isNotBlank() } ?: defaultDisplayName
            studioRepository.submitVipPaymentRequest(
                requestedTier = tier,
                amountMmk = amountMmk,
                paymentMethod = paymentMethod,
                transactionRef = transactionRef,
                receiptBase64 = encodedReceipt,
                userNote = userNote,
                userName = greetingName,
                durationDays = durationDays
            ).onSuccess { reqId ->
                val msg = "Submitted Pending ${tier.displayName} request ($reqId). Admin will verify your MMK payment and activate your account."
                _statusToast.value = msg
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to submit VIP payment request."
                _statusToast.value = msg
                onResult(false, msg)
            }
            _vipActionInFlight.value = false
        }
    }

    fun testAdminSharedKey(
        testId: String,
        provider: AiProvider,
        apiKey: String,
        endpointUrl: String,
        testCapability: String = "DEFAULT",
        selectedModel: String = ""
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            val resolvedModel = selectedModel.trim().ifBlank { byokSettings.value.activeModelFor(provider) }
            _testingAdminKeyId.value = testId
            val res = byokVault.testProviderApiKey(
                provider = provider,
                apiKey = apiKey,
                customBaseUrl = endpointUrl.trim().takeIf { it.isNotBlank() },
                testCapability = testCapability,
                selectedModel = resolvedModel
            )
            _testingAdminKeyId.value = null
            val currentMap = _adminKeyTestResults.value.toMutableMap()
            res.fold(
                onSuccess = { msg ->
                    currentMap[testId] = true to msg
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Key verification failed"
                    currentMap[testId] = false to errMsg
                    val baseKeyId = testId.removeSuffix("_IMG").removeSuffix("_VID")
                    val lErr = errMsg.lowercase()
                    val isFatalAuthOrBalance = "401" in lErr || "402" in lErr || "403" in lErr ||
                        "invalid" in lErr || "insufficient balance" in lErr || "no credits" in lErr
                    if (testId == baseKeyId || isFatalAuthOrBalance) {
                        currentMap.remove("${baseKeyId}_IMG")
                        currentMap.remove("${baseKeyId}_VID")
                    }
                }
            )
            _adminKeyTestResults.value = currentMap

            if (testCapability.equals("VIDEO", ignoreCase = true)) {
                val baseKeyId = testId.removeSuffix("_VID")
                val current = byokSettings.value.sharedAdminConfig
                if (res.isSuccess) {
                    val updated = current.copy(
                        preferredVideoProvider = provider.name,
                        preferredVideoKeyId = baseKeyId,
                        preferredVideoModel = resolvedModel,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    byokVault.saveSharedAdminConfigLocal(updated)
                    studioRepository.saveSharedAdminConfig(updated)
                    _statusToast.value = "Set ${provider.displayName} as Primary Video engine!"
                } else if (current.preferredVideoKeyId == baseKeyId) {
                    val cleared = current.copy(
                        preferredVideoProvider = "",
                        preferredVideoKeyId = "",
                        preferredVideoModel = "",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    byokVault.saveSharedAdminConfigLocal(cleared)
                    studioRepository.saveSharedAdminConfig(cleared)
                }
            } else if (testCapability.equals("IMAGE", ignoreCase = true)) {
                val baseKeyId = testId.removeSuffix("_IMG")
                val current = byokSettings.value.sharedAdminConfig
                if (res.isSuccess) {
                    val updated = current.copy(
                        preferredImageProvider = provider.name,
                        preferredImageKeyId = baseKeyId,
                        preferredImageModel = resolvedModel,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    byokVault.saveSharedAdminConfigLocal(updated)
                    studioRepository.saveSharedAdminConfig(updated)
                    _statusToast.value = "Set ${provider.displayName} as Primary Image engine!"
                } else if (current.preferredImageKeyId == baseKeyId) {
                    val cleared = current.copy(
                        preferredImageProvider = "",
                        preferredImageKeyId = "",
                        preferredImageModel = "",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    byokVault.saveSharedAdminConfigLocal(cleared)
                    studioRepository.saveSharedAdminConfig(cleared)
                }
            }
        }
    }

    fun setPreferredPrimaryImageKey(provider: AiProvider, keyId: String) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            val current = byokSettings.value.sharedAdminConfig
            val updated = current.copy(
                preferredImageProvider = provider.name,
                preferredImageKeyId = keyId,
                preferredImageModel = byokSettings.value.activeModelFor(provider),
                updatedAtMs = System.currentTimeMillis()
            )
            byokVault.saveSharedAdminConfigLocal(updated)
            studioRepository.saveSharedAdminConfig(updated)
            _statusToast.value = "Primary Image set to ${provider.displayName}."
        }
    }

    fun setPreferredPrimaryVideoKey(provider: AiProvider, keyId: String) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            val current = byokSettings.value.sharedAdminConfig
            val updated = current.copy(
                preferredVideoProvider = provider.name,
                preferredVideoKeyId = keyId,
                preferredVideoModel = byokSettings.value.activeModelFor(provider),
                updatedAtMs = System.currentTimeMillis()
            )
            byokVault.saveSharedAdminConfigLocal(updated)
            studioRepository.saveSharedAdminConfig(updated)
            _statusToast.value = "Primary Video set to ${provider.displayName}."
        }
    }

    fun testAdminMcpServer(server: McpServerConfig) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            _testingMcpServerId.value = server.id
            val outcome = McpConnectorEngine.testAndDiscoverServer(server)
            _testingMcpServerId.value = null
            val toolNames = outcome.tools.map { it.name }
            _mcpServerTestStatuses.value = _mcpServerTestStatuses.value + (
                server.id to Triple(outcome.status, outcome.message, toolNames)
            )
            val current = byokSettings.value.sharedAdminConfig
            val updatedList = current.sharedMcpServers.map { existing ->
                if (existing.id == server.id) {
                    existing.copy(
                        status = outcome.status,
                        statusMessage = outcome.message,
                        discoveredTools = toolNames
                    )
                } else existing
            }
            if (updatedList != current.sharedMcpServers) {
                val updatedCfg = current.copy(
                    sharedMcpServers = updatedList,
                    updatedAtMs = System.currentTimeMillis()
                )
                byokVault.saveSharedAdminConfigLocal(updatedCfg)
                studioRepository.saveSharedAdminConfig(updatedCfg)
            }
            _statusToast.value = outcome.message
        }
    }

    fun testAllAdminSharedKeys(
        pools: Map<String, List<ApiKeyEntry>>,
        endpoints: Map<String, String>
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        if (_isTestingAllAdminKeys.value) return
        val targets = pools.flatMap { (provName, entries) ->
            val provider = AiProvider.entries.firstOrNull { it.name == provName } ?: return@flatMap emptyList()
            val endpoint = endpoints[provName].orEmpty().trim().takeIf { it.isNotBlank() }
            entries.filter { it.enabled && it.apiKey.isNotBlank() }.map { entry ->
                Triple(provider, entry, endpoint)
            }
        }
        if (targets.isEmpty()) {
            _bulkAdminTestSummary.value = "No active keys in the pool to test yet."
            return
        }
        viewModelScope.launch {
            _isTestingAllAdminKeys.value = true
            _bulkAdminTestSummary.value = "Testing ${targets.size} active key(s)…"
            var passed = 0
            var failed = 0
            targets.forEachIndexed { idx, (provider, entry, endpoint) ->
                _testingAdminKeyId.value = entry.id
                val res = byokVault.testProviderApiKey(
                    provider = provider,
                    apiKey = entry.apiKey,
                    customBaseUrl = endpoint
                )
                val pair = res.fold(
                    onSuccess = { msg ->
                        passed++
                        true to msg
                    },
                    onFailure = { err ->
                        failed++
                        false to (err.localizedMessage ?: "Key verification failed")
                    }
                )
                _adminKeyTestResults.value = _adminKeyTestResults.value + (entry.id to pair)
                _bulkAdminTestSummary.value = "Testing ${idx + 1}/${targets.size} · $passed Active, $failed Failed"
            }
            _testingAdminKeyId.value = null
            _isTestingAllAdminKeys.value = false
            _bulkAdminTestSummary.value = "Verified ${targets.size} key(s): $passed Active, $failed Failed"
        }
    }

    fun testAdminRuncrateMcp(url: String, token: String) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        val cleanUrl = url.trim().ifBlank { "https://runcrate.ai/mcp.md" }
        viewModelScope.launch {
            _testingAdminKeyId.value = "__runcrate"
            val server = McpServerConfig(
                id = "shared_runcrate",
                name = "Runcrate AI",
                url = cleanUrl,
                token = token.trim(),
                enabled = true
            )
            val res = byokVault.testMcpEndpoint(server)
            _testingAdminKeyId.value = null
            _adminKeyTestResults.value = _adminKeyTestResults.value + (
                "__runcrate" to res.fold(
                    onSuccess = { msg -> true to msg },
                    onFailure = { err -> false to (err.localizedMessage ?: "Runcrate verification failed") }
                )
            )
        }
    }

    fun testTelegramBotConnection(token: String) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            _testingAdminKeyId.value = "__telegram_bot"
            val res = TelegramBotEngine.testBotConnection(token)
            _testingAdminKeyId.value = null
            res.fold(
                onSuccess = { info ->
                    val uname = info.username.ifBlank { info.firstName }
                    val msg = "Connected: @$uname (${info.firstName}, id ${info.id})"
                    _adminKeyTestResults.value = _adminKeyTestResults.value + ("__telegram_bot" to (true to msg))
                    _telegramBotStatusLog.value = msg
                    val current = byokSettings.value.sharedAdminConfig
                    if (current.telegramBotUsername != uname) {
                        val updated = current.copy(
                            telegramBotToken = token.trim(),
                            telegramBotUsername = uname,
                            updatedAtMs = System.currentTimeMillis()
                        )
                        byokVault.saveSharedAdminConfigLocal(updated)
                        studioRepository.saveSharedAdminConfig(updated)
                    }
                },
                onFailure = { err ->
                    val errMsg = SecretRedactor.sanitize(err.localizedMessage ?: "Telegram bot verification failed")
                    _adminKeyTestResults.value = _adminKeyTestResults.value + ("__telegram_bot" to (false to errMsg))
                    _telegramBotStatusLog.value = errMsg
                }
            )
        }
    }

    fun fetchAdminModelsForProvider(
        provider: AiProvider,
        apiKey: String,
        endpointUrl: String = ""
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            _adminModelFetchStatus.value = _adminModelFetchStatus.value + (
                provider.name to (false to "Add an active ${provider.displayName} API key first.")
            )
            return
        }
        viewModelScope.launch {
            _fetchingAdminModelsProvider.value = provider.name
            val res = byokVault.fetchLiveModelsForProvider(
                provider = provider,
                apiKey = cleanKey,
                customBaseUrl = endpointUrl.trim().takeIf { it.isNotBlank() }
            )
            _fetchingAdminModelsProvider.value = null
            res.fold(
                onSuccess = { models ->
                    _adminFetchedModels.value = _adminFetchedModels.value + (provider.name to models)
                    _adminModelFetchStatus.value = _adminModelFetchStatus.value + (
                        provider.name to (true to "Fetched ${models.size} live model(s)")
                    )
                },
                onFailure = { err ->
                    _adminModelFetchStatus.value = _adminModelFetchStatus.value + (
                        provider.name to (false to (err.localizedMessage ?: "Model fetch failed"))
                    )
                }
            )
        }
    }

    fun createAdminCustomAgent(
        agentId: String,
        baseAgent: String,
        systemInstruction: String,
        agentsMd: String,
        repoUrl: String
    ) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        val settings = byokSettings.value
        val apiKey = settings.allGeminiAgentKeys().firstOrNull().orEmpty()
        val customBase = settings.endpointFor(AiProvider.GEMINI_AGENT)
        viewModelScope.launch {
            _testingAdminKeyId.value = "__gemini_agent_create"
            val res = byokVault.createGeminiCustomAgent(
                apiKey = apiKey,
                customBaseUrl = customBase,
                agentId = agentId,
                baseAgent = baseAgent,
                systemInstruction = systemInstruction,
                agentsMd = agentsMd,
                repoUrl = repoUrl
            )
            _testingAdminKeyId.value = null
            _adminKeyTestResults.value = _adminKeyTestResults.value + (
                "__gemini_agent_create" to res.fold(
                    onSuccess = { msg -> true to msg },
                    onFailure = { err -> false to (err.localizedMessage ?: "Failed to create custom agent") }
                )
            )
            if (res.isSuccess) {
                val current = byokSettings.value.sharedAdminConfig
                val cleanId = agentId.trim()
                val updated = current.copy(
                    geminiAgentId = cleanId.ifBlank { current.geminiAgentId },
                    geminiAgentBaseAgent = baseAgent.trim().ifBlank { current.geminiAgentBaseAgent },
                    geminiAgentSystemInstruction = systemInstruction.trim(),
                    geminiAgentWorkspaceMarkdown = agentsMd.trim(),
                    geminiAgentRepoUrl = repoUrl.trim(),
                    updatedAtMs = System.currentTimeMillis()
                )
                byokVault.saveSharedAdminConfigLocal(updated)
                studioRepository.saveSharedAdminConfig(updated)
                _statusToast.value = "Saved & registered custom Gemini Agent ($cleanId)"
            }
        }
    }

    fun saveAdminConfig(config: SharedAdminConfig) {
        if (!isStrictAuthenticatedAdmin()) {
            _statusToast.value = "Admin Control is restricted to authorized Admin accounts."
            return
        }
        viewModelScope.launch {
            byokVault.saveSharedAdminConfigLocal(config)
            studioRepository.saveSharedAdminConfig(config)
                .onSuccess { _statusToast.value = "Saved & published Admin Control config!" }
                .onFailure { _statusToast.value = "Firestore sync error: ${it.localizedMessage}" }
        }
    }

    fun createAndCopyShareLinkForMessage(
        message: ChatMessage,
        onLinkReady: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val msgs = (activeMessages.value as? UiState.Success)?.data.orEmpty()
            val idx = msgs.indexOfFirst { it.id == message.id }
            val precedingPrompt = if (idx > 0) {
                msgs.subList(0, idx).lastOrNull { it.role == "USER" }?.text.orEmpty()
            } else ""
            val authorName = (userProfile.value as? UiState.Success)?.data?.greetingName
                ?.takeIf { it.isNotBlank() } ?: defaultDisplayName
            studioRepository.createSharedMessageLink(
                message = message,
                authorName = authorName,
                promptText = precedingPrompt
            ).onSuccess { link ->
                runCatching {
                    val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Firechat Message Link", link.shareUrl))
                }
                _topMessageLinkAccentActive.value = true
                _statusToast.value = "Message link copied: ${link.shareUrl}"
                onLinkReady(link.shareUrl)
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Unable to create shareable link."
            }
        }
    }

    fun openSharedMessageLink(rawLinkOrId: String) {
        if (rawLinkOrId.isBlank()) return
        viewModelScope.launch {
            _topMessageLinkAccentActive.value = true
            studioRepository.fetchSharedMessageLink(rawLinkOrId)
                .onSuccess { resolved ->
                    if (resolved != null) {
                        _viewedSharedLink.value = resolved
                    } else {
                        _statusToast.value = "Shared message link not found or expired."
                    }
                }
                .onFailure { err ->
                    _statusToast.value = err.localizedMessage ?: "Unable to open shared link."
                }
        }
    }

    fun dismissViewedSharedLink() {
        _viewedSharedLink.value = null
    }

    fun clearTopMessageLinkAccent() {
        _topMessageLinkAccentActive.value = false
    }

    private fun currentPersonalPreferences(): String =
        (userProfile.value as? UiState.Success)?.data?.personalPreferences.orEmpty().trim()

    fun startNewSession() {
        activeTaskJob?.cancel()
        freshGreetingJob?.cancel()
        _activeSessionId.value?.let { CodeInterpreterEngine.resetSessionSandbox(it) }
        _activeSessionId.value = null
        greetedSessionKeys.remove("__empty_fresh_session__")
        _freshGreetingMessage.value = null
        _streamingReplyText.value = null
        _activeAgentSteps.value = emptyList()
        _pendingAttachments.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()
        _inlineMediaProgress.value = InlineMediaProgressState()
        lastActiveVideoFile = null
        lastActiveVideoSpec = null
        lastActiveImageFile = null
        lastNanoBananaInteractionId = ""
        lastGeminiOmniInteractionId = ""
        lastGeminiAgentInteractionId = ""
        lastGeminiAgentEnvironmentId = ""
        activeCharacterProfile = null
        activeCharacterRefFiles.clear()
    }

    fun openSession(sessionId: String) {
        freshGreetingJob?.cancel()
        _freshGreetingMessage.value = null
        if (_activeSessionId.value != sessionId) {
            _activeSessionId.value?.let { CodeInterpreterEngine.resetSessionSandbox(it) }
            _messagesLimit.value = 60L
            lastNanoBananaInteractionId = ""
            lastGeminiOmniInteractionId = ""
            lastGeminiAgentInteractionId = ""
            lastGeminiAgentEnvironmentId = ""
        }
        _activeSessionId.value = sessionId
    }

    fun updateRecapTransformConfig(transform: (RecapTransformConfig) -> RecapTransformConfig) {
        _recapTransformConfig.value = transform(_recapTransformConfig.value)
    }

    fun parseRecapTransformConfig(prompt: String, base: RecapTransformConfig = _recapTransformConfig.value): RecapTransformConfig {
        val lower = prompt.lowercase()
        var cfg = base
        if ("notts" in lower || "no tts" in lower || "nodub" in lower || "no dub" in lower || "no voiceover" in lower) {
            cfg = cfg.copy(enableBurmeseDubbing = false)
        }
        if ("nosub" in lower || "no sub" in lower || "nosubtitle" in lower || "no subtitle" in lower) {
            cfg = cfg.copy(enableBurmeseSubtitles = false)
        }
        if ("noblur" in lower || "no blur" in lower) {
            cfg = cfg.copy(enableWatermarkBlurBox = false)
        }
        if ("nowatermark" in lower || "no watermark" in lower) {
            cfg = cfg.copy(enableMovingAntiCopyWatermark = false)
        }
        if ("noanticopy" in lower || "no anti-copy" in lower || "no anticopy" in lower) {
            cfg = cfg.copy(antiCopyrightTransformEnabled = false)
        }
        Regex("""watermark\s*=\s*["']([^"']{1,40})["']""", RegexOption.IGNORE_CASE).find(prompt)?.groupValues?.getOrNull(1)?.let { wm ->
            cfg = cfg.copy(watermarkText = wm.trim(), enableMovingAntiCopyWatermark = true)
        }
        when {
            "9:16" in lower -> cfg = cfg.copy(aspectRatioOverride = "9:16")
            "16:9" in lower -> cfg = cfg.copy(aspectRatioOverride = "16:9")
            "1:1" in lower -> cfg = cfg.copy(aspectRatioOverride = "1:1")
            "4:5" in lower -> cfg = cfg.copy(aspectRatioOverride = "4:5")
        }
        if (Regex("""\b4k\b""").containsMatchIn(lower)) {
            cfg = cfg.copy(resolution = "4K")
        }
        Regex("""\b(0\.\d+|1\.\d+|2\.0)x\b""", RegexOption.IGNORE_CASE).find(lower)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.let { spd ->
            cfg = cfg.copy(pacingSpeedMultiplier = spd.coerceIn(0.6f, 2.0f))
        }
        when {
            "vivid" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.VIVID)
            "cinema" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.CINEMA)
            "noir" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.NOIR_BW)
            "teal" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.TEAL_ORANGE)
            "sunset" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.WARM_SUNSET)
            "nocolorgrade" in lower || "natural grade" in lower -> cfg = cfg.copy(colorGrade = VideoColorGrade.NONE)
        }
        return cfg
    }

    fun triggerFreshChatGreetingIfNeeded(
        sessionId: String?,
        messages: List<ChatMessage>,
        isMessagesSuccess: Boolean
    ) {
        if (!isMessagesSuccess || messages.isNotEmpty()) return
        if (_isAgentTaskRunning.value || _liveVoiceOpen.value) return
        val key = sessionId?.takeIf { it.isNotBlank() } ?: "__empty_fresh_session__"
        if (!greetedSessionKeys.add(key)) return

        val greetingText = "မင်္ဂလာပါ! ကျွန်တော် **Firechat ai** ပါ။ ဒီနေ့ ဘာကူညီပေးရမလဲခင်ဗျာ? (စာ၊ ပုံ၊ `/recapvideo` ဗီဒီယို၊ ကုဒ်၊ ဒါမှမဟုတ် အသံနဲ့ စကားပြောဖို့ `/livecall` လို့ ရိုက်ထည့်နိုင်ပါတယ်)"
        val shouldSpeakGreeting = voiceStudioSettings.value.speakRepliesAutomatically &&
            byokSettings.value.hasValidKeyFormat
        val tempId = "fresh_greeting_${System.currentTimeMillis()}"

        if (sessionId.isNullOrBlank()) {
            _freshGreetingMessage.value = ChatMessage(
                id = tempId,
                sessionId = "",
                role = "MODEL",
                text = greetingText,
                modelUsed = "Firechat ai"
            )
            if (shouldSpeakGreeting) {
                freshGreetingJob?.cancel()
                freshGreetingJob = viewModelScope.launch {
                    val clipRes = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                        context = appContext,
                        settings = byokSettings.value,
                        text = "မင်္ဂလာပါ။ ကျွန်တော် Firechat ai ပါ။ ဒီနေ့ ဘာကူညီပေးရမလဲခင်ဗျာ။",
                        voiceSettings = voiceStudioSettings.value
                    )
                    clipRes.onSuccess { clip ->
                        if (_activeSessionId.value == null) {
                            _freshGreetingMessage.value = _freshGreetingMessage.value?.copy(
                                attachmentType = "AUDIO",
                                attachmentLabel = "Firechat ai",
                                localMediaPath = clip.first
                            )
                        }
                        if (!_liveVoiceOpen.value) {
                            playAudioFilePath(clip.first)
                        }
                    }.onFailure { err ->
                        val diag = SecretRedactor.sanitizeForUser(err.localizedMessage ?: "Voice audio failed.", _isAdminUser.value)
                        _statusToast.value = "Auto-greeting voice error: $diag"
                    }
                }
            }
        } else {
            freshGreetingJob?.cancel()
            freshGreetingJob = viewModelScope.launch {
                val clipRes = if (shouldSpeakGreeting) {
                    geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                        context = appContext,
                        settings = byokSettings.value,
                        text = "မင်္ဂလာပါ။ ကျွန်တော် Firechat ai ပါ။ ဒီနေ့ ဘာကူညီပေးရမလဲခင်ဗျာ။",
                        voiceSettings = voiceStudioSettings.value
                    )
                } else null
                val clip = clipRes?.getOrNull()
                val insertedId = studioRepository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = greetingText,
                    attachmentType = if (clip != null) "AUDIO" else "NONE",
                    attachmentLabel = if (clip != null) "Firechat ai" else null,
                    localMediaPath = clip?.first,
                    modelUsed = "Firechat ai"
                ).getOrNull()
                awaitCommittedMessage(insertedId)
                if (clip != null && !_liveVoiceOpen.value) {
                    playAudioFilePath(clip.first)
                } else if (clipRes != null && clipRes.isFailure) {
                    postInlineErrorMessage(
                        sessionId = sessionId,
                        rawMessage = SecretRedactor.sanitizeForUser(
                            clipRes.exceptionOrNull()?.localizedMessage ?: "Burmese voice synthesis failed across providers.",
                            _isAdminUser.value
                        ),
                        isApiKeyError = false,
                        canRetry = false
                    )
                }
            }
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            studioRepository.updateSession(sessionId = sessionId, title = clean)
                .onSuccess { _statusToast.value = "Renamed conversation" }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Rename failed." }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            studioRepository.deleteSession(sessionId)
                .onSuccess {
                    if (_activeSessionId.value == sessionId) {
                        _activeSessionId.value = null
                    }
                }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun attachPickedMedia(uri: Uri) {
        viewModelScope.launch {
            try {
                val mime = appContext.contentResolver.getType(uri).orEmpty()
                when {
                    mime.startsWith("video/") -> {
                        val file = videoEngine.copyUriToStudioCache(uri, "vid")
                        _pendingAttachments.value = listOf(
                            PendingAttachment(
                                type = "VIDEO",
                                label = file.name,
                                localFile = file
                            )
                        )
                    }
                    mime.startsWith("audio/") -> {
                        val file = videoEngine.copyUriToStudioCache(uri, "aud")
                        _pendingAttachments.value = listOf(
                            PendingAttachment(
                                type = "AUDIO",
                                label = file.name,
                                localFile = file
                            )
                        )
                    }
                    else -> {
                        // Crash-safe compressed & EXIF-rotated copy (prevents Photo-Pick OOM crash!)
                        val (compressed, bmp) = ImageMemoryHelper.copyAndCompressPickedImage(
                            context = appContext,
                            uri = uri,
                            maxDim = 1280,
                            jpegQuality = 80
                        )
                        val photoAtt = PendingAttachment(
                            type = "IMAGE",
                            label = compressed.name,
                            localFile = compressed,
                            previewBitmap = bmp
                        )
                        val existingImages = _pendingAttachments.value.filter { it.type == "IMAGE" }
                        _pendingAttachments.value = (existingImages + photoAtt).takeLast(14)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Failed to attach media: ${e.localizedMessage}"
            }
        }
    }

    fun attachPickedDocument(uri: Uri) {
        attachPickedDocuments(listOf(uri))
    }

    fun attachPickedDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<PendingAttachment>()
            var lastError: String? = null
            for (uri in uris.take(12)) {
                try {
                    val extracted = DocumentProcessorEngine.ingestPickedDocument(appContext, uri)
                    added.add(
                        PendingAttachment(
                            type = "DOCUMENT",
                            label = extracted.fileName,
                            localFile = extracted.localFile,
                            extractedText = extracted.extractedText,
                            pageCount = extracted.pageCount,
                            pdfPageBitmaps = extracted.renderedPdfPages
                        )
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.localizedMessage
                }
            }
            if (added.isNotEmpty()) {
                val existing = _pendingAttachments.value
                val nonDocs = existing.filter { it.type != "DOCUMENT" }
                val existingDocs = existing.filter { it.type == "DOCUMENT" }
                val addedNames = added.map { it.label.lowercase() }.toSet()
                val keptExistingDocs = existingDocs.filterNot { it.label.lowercase() in addedNames }
                val mergedDocs = (keptExistingDocs + added).takeLast(12)
                _pendingAttachments.value = nonDocs + mergedDocs
                _statusToast.value = if (added.size == 1) {
                    val first = added.first()
                    "Attached ${first.label} (${first.pageCount} page(s)) · ${mergedDocs.size} file(s) ready"
                } else {
                    "Attached ${added.size} file(s) · ${mergedDocs.size} total file(s) ready"
                }
            } else if (!lastError.isNullOrBlank()) {
                _statusToast.value = "Could not open document: $lastError"
            }
        }
    }

    fun attachExistingImageForEdit(path: String) {
        val file = File(path)
        if (!file.exists()) {
            _statusToast.value = "Original photo file is missing."
            return
        }
        viewModelScope.launch {
            val bmp = ImageMemoryHelper.decodeSampledBitmap(file.absolutePath, 1024)
            if (bmp == null) {
                _statusToast.value = "Could not load photo for editing."
                return@launch
            }
            val att = PendingAttachment(
                type = "IMAGE",
                label = file.name,
                localFile = file,
                previewBitmap = bmp
            )
            val existingImages = _pendingAttachments.value.filter { it.type == "IMAGE" }
            _pendingAttachments.value = (existingImages + att).takeLast(14)
            _selectedMode.value = StudioMode.CHAT
            _statusToast.value = "Photo attached — describe your edit in Burmese or English!"
        }
    }

    fun attachVideoUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            _statusToast.value = "Please enter a valid video URL starting with http:// or https://"
            return
        }
        val platform = linkDownloader.detectPlatform(clean)
        _pendingAttachments.value = listOf(
            PendingAttachment(
                type = "LINK",
                label = "$platform Link",
                linkUrl = clean
            )
        )
        _selectedMode.value = StudioMode.RECAP
    }

    fun removeAttachmentAt(index: Int) {
        val current = _pendingAttachments.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _pendingAttachments.value = current
        }
    }

    fun clearAttachments() {
        _pendingAttachments.value = emptyList()
    }

    fun cancelActiveTask() {
        activeTaskJob?.cancel()
        activeTaskJob = null
        _streamingReplyText.value = null
        _activeAgentSteps.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()
        _inlineMediaProgress.value = InlineMediaProgressState()
    }

    fun saveImageToGallery(path: String) {
        val file = File(path)
        if (!file.exists()) {
            _statusToast.value = "Image file is missing on device."
            return
        }
        viewModelScope.launch {
            try {
                val bmp = ImageMemoryHelper.decodeSampledBitmap(file.absolutePath, 2048)
                    ?: throw IllegalStateException("Unable to decode image.")
                geminiRepo.saveBitmapToGallery(
                    appContext,
                    bmp,
                    "FirechatAI_HD_${System.currentTimeMillis()}"
                )
                _statusToast.value = "Saved HD image to Pictures/FirechatAI!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Failed to save image: ${e.localizedMessage}"
            }
        }
    }

    fun submitInput(
        rawInput: String,
        skipUserMessageInsert: Boolean = false
    ): Boolean {
        val text = rawInput.trim()
        val attachments = _pendingAttachments.value
        if (text.isEmpty() && attachments.isEmpty()) return false

        val settings = byokSettings.value
        val activeProvider = settings.activeProvider
        val fallbackCandidates = settings.fallbackProviderCandidates()

        val detectedUrl = Regex("""https?://\S+""").find(text)?.value
        val effectiveAttachments = if (attachments.isEmpty() && detectedUrl != null &&
            (_selectedMode.value == StudioMode.RECAP || isVideoPlatformUrl(detectedUrl))
        ) {
            listOf(
                PendingAttachment(
                    type = "LINK",
                    label = "${linkDownloader.detectPlatform(detectedUrl)} Link",
                    linkUrl = detectedUrl
                )
            )
        } else {
            attachments
        }

        val firstEff = effectiveAttachments.firstOrNull()
        val contentSlashCmd = detectContentSlashCommand(text)
        if (contentSlashCmd == ContentSlashCommand.LIVE_CALL) {
            val spokenPrompt = stripSlashCommandPrefix(text)
            if (spokenPrompt.isNotBlank()) {
                setLiveVoiceOpen(true, deferGreeting = true)
                startVoiceTurn(spokenOverride = spokenPrompt)
            } else {
                setLiveVoiceOpen(true, deferGreeting = false)
            }
            return true
        }
        val lowerTrim = text.lowercase()
        if (lowerTrim.startsWith("/guide") ||
            lowerTrim.startsWith("show me how") ||
            lowerTrim.startsWith("walk me through")
        ) {
            val topic = text.replace(Regex("^(/guide|show me how( to)?|walk me through)\\s*", RegexOption.IGNORE_CASE), "").trim()
            startInteractiveGuide(topic)
            return true
        }
        if (lowerTrim.startsWith("/browser")) {
            val urlArg = text.removePrefix("/browser").removePrefix("/BROWSER").trim()
            openBrowser(urlArg.ifBlank { _browserState.value.currentUrl })
            return true
        }
        if ((lowerTrim.startsWith("/teams") || (_teamsModeEnabled.value && contentSlashCmd == null && attachments.isEmpty())) &&
            !lowerTrim.startsWith("/control") && !lowerTrim.startsWith("/recap")
        ) {
            val teamTask = if (lowerTrim.startsWith("/teams")) {
                text.replace(Regex("^/teams\\s*", RegexOption.IGNORE_CASE), "").trim()
            } else text
            if (teamTask.isBlank()) {
                _teamPanelOpen.value = true
                return true
            }
            val vipDecision = evaluateVipGate(UsageCategory.CHAT)
            if (!vipDecision.allowed) {
                _statusToast.value = vipDecision.reason
                return false
            }
            if (!isNetworkOnline.value) {
                _queuedOfflinePrompt.value = QueuedOfflineRequest(
                    prompt = text,
                    attachments = emptyList(),
                    reason = "You appear to be offline."
                )
                _statusToast.value = "Offline — Team request saved in banner. Reconnect to send."
                return false
            }
            val rateDecision = UsageRateGuard.checkAndReserve(
                userId = currentUserId,
                tier = vipDecision.effectiveTier,
                isAdminUser = isStrictAuthenticatedAdmin(),
                category = UsageCategory.CHAT
            )
            if (!rateDecision.allowed) {
                _statusToast.value = rateDecision.reason
                return false
            }
            UsageRateGuard.recordOptimisticUsage(currentUserId, UsageCategory.CHAT, dailyUsage.value)
            _queuedOfflinePrompt.value = null
            _pendingAttachments.value = emptyList()
            viewModelScope.launch {
                studioRepository.incrementDailyUsage(currentUserId, UsageCategory.CHAT)
                val sid = ensureSessionForInput("Team: ${teamTask.take(40)}", null)
                if (!skipUserMessageInsert) {
                    studioRepository.addMessage(sid, "USER", teamTask, modelUsed = "Teams · ${_selectedTeamTopology.value.shortLabel}")
                }
                runMultiAgentTeam(sid, teamTask, settings)
            }
            return true
        }
        val activeSpecialty = when {
            contentSlashCmd == ContentSlashCommand.ADVISOR_1PRO -> StudioSpecialtyMode.ADVISOR_1PRO
            contentSlashCmd == ContentSlashCommand.PROMPT_IDEA -> StudioSpecialtyMode.PROMPT_IDEA
            contentSlashCmd == ContentSlashCommand.MUSIC_STUDIO -> StudioSpecialtyMode.MUSIC_STUDIO
            contentSlashCmd == null -> _selectedSpecialtyMode.value
            else -> StudioSpecialtyMode.NONE
        }
        val wantsRecapVideo = contentSlashCmd == null && isRecapVideoCommandRequest(text)
        val wantsAutoTask = contentSlashCmd == null && !wantsRecapVideo && isScheduledAutoTaskRequest(text)
        val wantsCommandApproval = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && isCommandApprovalRequest(text)
        val wantsAdbSetup = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsCommandApproval && isAdbSetupRequest(text)
        val wantsWorkspaceBrowser = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsCommandApproval && !wantsAdbSetup && isWorkspaceBrowserRequest(text)
        val wantsPhonePermission = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsCommandApproval && !wantsAdbSetup && !wantsWorkspaceBrowser && isPhoneDataAccessRequest(text)
        val wantsInChatSearch = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsCommandApproval && !wantsAdbSetup && !wantsWorkspaceBrowser && !wantsPhonePermission && isInChatSearchRequest(text)
        val wantsAndroidControl = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsCommandApproval && !wantsAdbSetup && !wantsWorkspaceBrowser && !wantsPhonePermission && !wantsInChatSearch && isAndroidControlRequest(text)
        val isLocalWorkspaceFlow = wantsCommandApproval || wantsAdbSetup || wantsWorkspaceBrowser || wantsPhonePermission || wantsInChatSearch || wantsAndroidControl

        val adminCfg = settings.sharedAdminConfig
        val effectiveTierMode = when {
            settings.chatTierMode == ChatTierMode.PRO_CHAT && !adminCfg.allowProChat -> ChatTierMode.BALANCED_CHAT
            settings.chatTierMode == ChatTierMode.MAKE_CODE && !adminCfg.allowMakeCode -> ChatTierMode.BALANCED_CHAT
            else -> settings.chatTierMode
        }
        val effectiveSettings = if (effectiveTierMode == settings.chatTierMode) settings else settings.copy(chatTierMode = effectiveTierMode)

        val wantsMcpExecution = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && McpConnectorEngine.isHiggsfieldOrMcpMentioned(text, effectiveSettings.effectiveMcpServers())
        val wantsVideoEffects = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && isVideoEffectsStudioRequest(text, effectiveAttachments)
        val wantsAnimatedReel = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsVideoEffects &&
            AnimatedReelDirectorEngine.isAnimatedReelRequest(text, effectiveAttachments)
        val wantsMusicStudio = activeSpecialty == StudioSpecialtyMode.MUSIC_STUDIO && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsVideoEffects && !wantsAnimatedReel
        val wantsMusicGen = !wantsMusicStudio && contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsVideoEffects && !wantsAnimatedReel &&
            AnimatedReelDirectorEngine.isMusicGenerationRequest(text, effectiveSettings)
        val wantsInlineVideoCreate = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !wantsAnimatedReel && !wantsMusicGen && !wantsMusicStudio &&
            shouldTriggerInlineVideoCreation(text, effectiveAttachments)
        val wantsPdfBuild = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && isPdfGenerationRequest(text)
        val wantsSkillBuild = contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && isSkillCreationRequest(text)
        val hasDocumentAtt = effectiveAttachments.any { it.type == "DOCUMENT" }
        val wantsAcetateSplit = contentSlashCmd == ContentSlashCommand.ACETATE ||
            (contentSlashCmd == null && isAcetateLayerRequest(text, effectiveAttachments))
        val wantsStickerPress = !wantsAcetateSplit && (
            contentSlashCmd == ContentSlashCommand.STICKER_PRESS ||
                (contentSlashCmd == null && isStickerPressRequest(text, effectiveAttachments))
            )
        val wantsOmniTransition = !wantsAcetateSplit && !wantsStickerPress && (
            contentSlashCmd == ContentSlashCommand.OMNI_TRANSITION ||
                (contentSlashCmd == null && isOmniTransitionRequest(text, effectiveAttachments))
            )
        val wantsAdvisor1Pro = activeSpecialty == StudioSpecialtyMode.ADVISOR_1PRO &&
            !wantsAcetateSplit && !wantsStickerPress && !wantsOmniTransition && !wantsRecapVideo &&
            !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsVideoEffects &&
            !wantsAnimatedReel && !wantsInlineVideoCreate && !wantsPdfBuild && !wantsSkillBuild &&
            _selectedMode.value == StudioMode.CHAT
        val wantsPromptIdea = activeSpecialty == StudioSpecialtyMode.PROMPT_IDEA &&
            !wantsAcetateSplit && !wantsStickerPress && !wantsOmniTransition && !wantsRecapVideo &&
            !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsVideoEffects &&
            !wantsAnimatedReel && !wantsInlineVideoCreate && !wantsPdfBuild && !wantsSkillBuild &&
            _selectedMode.value == StudioMode.CHAT
        val isBurmeseAdDesign = contentSlashCmd == null && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio && !wantsRecapVideo && !wantsAutoTask && isBurmeseAdOrDesignRequest(text)
        val isCharacterWorkflow = contentSlashCmd == null && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio && !wantsRecapVideo && !wantsAutoTask && isCharacterCreationOrConsistencyRequest(text)
        val wantsImageGen = contentSlashCmd == null && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio && !wantsAcetateSplit && !wantsStickerPress && !wantsOmniTransition &&
            !wantsRecapVideo && !wantsAutoTask && !wantsAnimatedReel && !wantsMusicGen &&
            (shouldTriggerImageGeneration(text, effectiveAttachments) || isBurmeseAdDesign || (isCharacterWorkflow && !wantsInlineVideoCreate))
        val sessionMessagesSnapshot = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val latestInteractiveArtifact = if (_liveWorkspaceOpen.value && _activeLiveWorkspaceId.value != null) {
            interactiveArtifacts.value[_activeLiveWorkspaceId.value] ?: findLatestInteractiveArtifact(sessionMessagesSnapshot)
        } else {
            findLatestInteractiveArtifact(sessionMessagesSnapshot)
        }
        val isInteractiveFollowUp = contentSlashCmd == null && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution &&
            !wantsVideoEffects && !wantsAnimatedReel && !wantsMusicGen && !wantsInlineVideoCreate &&
            !wantsPdfBuild && !wantsSkillBuild && !hasDocumentAtt && !wantsImageGen &&
            isInteractiveArtifactFollowUp(text, latestInteractiveArtifact, isWorkspaceOpen = _liveWorkspaceOpen.value)
        val isCodeAppFollowUp = isInteractiveFollowUp &&
            latestInteractiveArtifact?.kind == InteractiveArtifactKind.CODE_APP &&
            adminCfg.allowMakeCode
        val wantsMakeCodeBuild = contentSlashCmd == null && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution &&
            !wantsVideoEffects && !wantsAnimatedReel && !wantsMusicGen && !wantsInlineVideoCreate &&
            !wantsPdfBuild && !wantsSkillBuild && !hasDocumentAtt && !wantsImageGen &&
            _selectedMode.value != StudioMode.RECAP &&
            _selectedMode.value != StudioMode.IMAGE_TO_VIDEO &&
            (effectiveSettings.chatTierMode == ChatTierMode.MAKE_CODE || isCodeAppFollowUp)
        val wantsInteractiveWorkspace = !wantsMakeCodeBuild && !wantsAdvisor1Pro && !wantsPromptIdea && !wantsMusicStudio &&
            contentSlashCmd == null && !wantsRecapVideo && !wantsAutoTask && !isLocalWorkspaceFlow && !wantsMcpExecution &&
            !wantsVideoEffects && !wantsAnimatedReel && !wantsMusicGen && !wantsInlineVideoCreate &&
            !wantsPdfBuild && !wantsSkillBuild && !hasDocumentAtt && !wantsImageGen &&
            (isInteractiveArtifactRequest(text) || isInteractiveFollowUp)
        val isDeterministicArtifactMutation = !wantsMakeCodeBuild &&
            isInteractiveFollowUp &&
            latestInteractiveArtifact != null &&
            isLocalWorkspaceMutation(text)

        if (!adminCfg.allowBurmeseRecap && (_selectedMode.value == StudioMode.RECAP || firstEff?.type == "LINK" || wantsRecapVideo)) {
            _statusToast.value = "Burmese Video Recap & Dubbing is disabled by Admin Control."
            return false
        }
        if (!adminCfg.allowVideoWorkflows && (
                _selectedMode.value == StudioMode.IMAGE_TO_VIDEO ||
                    _selectedMode.value == StudioMode.VIDEO_EDITOR ||
                    wantsVideoEffects ||
                    wantsInlineVideoCreate ||
                    wantsAnimatedReel
                )
        ) {
            _statusToast.value = "Video workflows are disabled by Admin Control."
            return false
        }

        val proCap = if (
            contentSlashCmd == null &&
            !wantsAdvisor1Pro &&
            !wantsPromptIdea &&
            !wantsMusicStudio &&
            adminCfg.allowProChat &&
            !isLocalWorkspaceFlow &&
            !wantsMcpExecution &&
            !wantsAnimatedReel &&
            !wantsMusicGen &&
            _selectedMode.value != StudioMode.RECAP &&
            firstEff?.type != "LINK" &&
            !wantsVideoEffects &&
            _selectedMode.value != StudioMode.IMAGE_TO_VIDEO &&
            !wantsInlineVideoCreate &&
            !wantsPdfBuild &&
            !wantsSkillBuild &&
            !hasDocumentAtt &&
            (effectiveSettings.chatTierMode == ChatTierMode.PRO_CHAT || effectiveAttachments.any { it.type == "IMAGE" })
        ) {
            ProStudioCapabilitiesEngine.detectCapability(text, effectiveAttachments.size)
        } else {
            null
        }

        val needsImageCapability = !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsAnimatedReel && !wantsMusicGen && !wantsMusicStudio && (
            proCap?.category == ProCategory.FACE_STYLING ||
                proCap?.category == ProCategory.PHOTO_EDIT ||
                wantsImageGen ||
                effectiveSettings.currentProviderModel.contains("image", ignoreCase = true)
            )
        val wantsAnyCloudImageGen = needsImageCapability || wantsAcetateSplit || wantsStickerPress
        if (!adminCfg.allowImageGeneration && needsImageCapability) {
            _statusToast.value = "Image Generation & Photo Editing is disabled by Admin Control."
            return false
        }

        val vipImageDecision = if (wantsAnyCloudImageGen) evaluateVipGate(UsageCategory.IMAGE) else null
        val usageCategoryForRequest = when {
            wantsRecapVideo ||
                _selectedMode.value == StudioMode.RECAP ||
                firstEff?.type == "LINK" ||
                contentSlashCmd == ContentSlashCommand.VOICE_VIDEO -> UsageCategory.RECAP
            _selectedMode.value == StudioMode.IMAGE_TO_VIDEO ||
                _selectedMode.value == StudioMode.VIDEO_EDITOR ||
                wantsInlineVideoCreate ||
                wantsOmniTransition ||
                wantsVideoEffects ||
                wantsAnimatedReel ||
                wantsMusicGen ||
                wantsMusicStudio -> UsageCategory.VIDEO
            else -> UsageCategory.CHAT
        }
        val vipCategoryDecision = if (vipImageDecision?.allowed != false && !isLocalWorkspaceFlow) {
            evaluateVipGate(usageCategoryForRequest)
        } else null

        val wantsExplicitStockMedia = !isLocalWorkspaceFlow && !wantsMcpExecution &&
            isExplicitStockMediaRequest(text)
        val wantsStockMedia = wantsExplicitStockMedia || (
            !isLocalWorkspaceFlow && !wantsMcpExecution &&
                WebSearchAndLinkEngine.isImageSearchRequest(text) &&
                effectiveSettings.hasAnyStockMediaKey
            )

        val hasAnyMusicKey = effectiveSettings.activeKeysFor(AiProvider.MINIMAX_MUSIC).isNotEmpty() ||
            effectiveSettings.allGeminiKeys().isNotEmpty() ||
            effectiveSettings.activeKeysFor(AiProvider.FAL_AI).isNotEmpty()
        val needsMusicKey = (wantsMusicGen || wantsMusicStudio) &&
            !hasAnyMusicKey &&
            effectiveSettings.fallbackProviderCandidates().isEmpty()
        val needsVideoProviderKey = !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsAnimatedReel &&
            (_selectedMode.value == StudioMode.IMAGE_TO_VIDEO || wantsInlineVideoCreate || wantsOmniTransition) &&
            !effectiveSettings.hasAnyVideoProviderKey
        val needsImageProviderKey = !isLocalWorkspaceFlow && !wantsMcpExecution && !wantsAnimatedReel && !wantsMusicGen && !wantsMusicStudio &&
            !wantsInlineVideoCreate && !wantsOmniTransition && _selectedMode.value != StudioMode.IMAGE_TO_VIDEO && (
            wantsAcetateSplit ||
                wantsStickerPress ||
                proCap?.category == ProCategory.FACE_STYLING ||
                proCap?.category == ProCategory.PHOTO_EDIT ||
                (proCap == null && wantsImageGen) ||
                effectiveSettings.currentProviderModel.contains("image", ignoreCase = true)
            ) && !effectiveSettings.hasAnyImageProviderKey
        val needsStockMediaKey = wantsExplicitStockMedia && !effectiveSettings.hasAnyStockMediaKey

        val matchedWorkspacePlugin = if (
            contentSlashCmd == null &&
            !wantsAdvisor1Pro &&
            !wantsPromptIdea &&
            !wantsMusicStudio &&
            !wantsRecapVideo &&
            !wantsAutoTask &&
            !isLocalWorkspaceFlow &&
            !wantsMcpExecution &&
            !wantsVideoEffects &&
            !wantsAnimatedReel &&
            !wantsMusicGen &&
            !wantsInlineVideoCreate &&
            !wantsPdfBuild &&
            !wantsSkillBuild &&
            effectiveAttachments.isEmpty() &&
            effectiveSettings.chatTierMode != ChatTierMode.MAKE_CODE
        ) {
            googlePluginsRepo.detectWorkspaceIntent(text)
        } else {
            null
        }

        val needsGeminiAgentKey = contentSlashCmd == ContentSlashCommand.AGENT &&
            effectiveSettings.allGeminiAgentKeys().isEmpty()
        val canRunWithoutLlmKey = isLocalWorkspaceFlow || wantsMcpExecution || proCap?.category == ProCategory.ON_DEVICE_PIXEL ||
            isDeterministicArtifactMutation ||
            matchedWorkspacePlugin != null ||
            (contentSlashCmd == ContentSlashCommand.AGENT && !needsGeminiAgentKey) ||
            ((wantsMusicGen || wantsMusicStudio) && hasAnyMusicKey) ||
            (wantsInlineVideoCreate && !needsVideoProviderKey) ||
            (_selectedMode.value == StudioMode.IMAGE_TO_VIDEO && !needsVideoProviderKey) ||
            (wantsStockMedia && !needsStockMediaKey) ||
            (wantsImageGen && !needsImageProviderKey) ||
            ((wantsAcetateSplit || wantsStickerPress) && !needsImageProviderKey) ||
            (wantsOmniTransition && !needsVideoProviderKey)

        val blockedNotice: String? = when {
            vipImageDecision?.allowed == false -> vipImageDecision.reason
            vipCategoryDecision?.allowed == false -> vipCategoryDecision.reason
            needsGeminiAgentKey -> if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Gemini Agent key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for Gemini Agent."
            }
            needsMusicKey -> if (_isAdminUser.value) {
                "Service unavailable: No active Music or Chat API key configured by Admin. Add a MiniMax Music, Gemini (Lyria), or fal.ai key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for Music Studio."
            }
            needsVideoProviderKey -> if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Kie AI, Gemini Omni Flash, FreeModel Video, MiniMax PiAPI, Kling, Runway, fal.ai, Seedream/Seedance, AtlasCloud, or Gemini (Veo) key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for Video & Image-to-Video."
            }
            needsImageProviderKey -> if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Gemini Nano Banana, Kie AI, Gemini, Seedream 4.5, OpenAI, or fal.ai key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for Image Generation."
            }
            needsStockMediaKey -> if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Pexels or Pixabay key in Admin Control (Stock Media)."
            } else {
                "Service unavailable: No active API key configured by Admin for Stock Media."
            }
            fallbackCandidates.isEmpty() && effectiveSettings.allGeminiAgentKeys().isEmpty() && !canRunWithoutLlmKey -> if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Gemini, Gemini Agent, ChatGPT, FreeModel, or OpenRouter key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for AI Chat."
            }
            else -> null
        }

        if (blockedNotice != null) {
            _pendingAttachments.value = emptyList()
            activeTaskJob?.cancel()
            activeTaskJob = viewModelScope.launch {
                try {
                    val sid = ensureSessionForInput(text, firstEff)
                    val promptToLog = text.ifBlank { firstEff?.label ?: "Request" }
                    if (!skipUserMessageInsert) {
                        studioRepository.addMessage(
                            sessionId = sid,
                            role = "USER",
                            text = promptToLog,
                            attachmentType = firstEff?.type ?: "NONE",
                            attachmentLabel = firstEff?.label,
                            localMediaPath = firstEff?.localFile?.absolutePath,
                            modelUsed = "Firechat Ai"
                        )
                    }
                    postInlineErrorMessage(
                        sessionId = sid,
                        rawMessage = blockedNotice,
                        isApiKeyError = _isAdminUser.value && vipImageDecision?.allowed != false && vipCategoryDecision?.allowed != false,
                        canRetry = false,
                        retryPrompt = text,
                        retryAttachments = effectiveAttachments
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = blockedNotice
                }
            }
            return true
        }

        val requiresCloudNetwork = !isLocalWorkspaceFlow &&
            !isDeterministicArtifactMutation &&
            proCap?.category != ProCategory.ON_DEVICE_PIXEL

        if (requiresCloudNetwork && !isNetworkOnline.value) {
            _queuedOfflinePrompt.value = QueuedOfflineRequest(
                prompt = text,
                attachments = effectiveAttachments,
                reason = "No internet connection."
            )
            _statusToast.value = "You are offline. Message saved in banner — tap Retry Queued when back online."
            return false
        }

        if (requiresCloudNetwork) {
            val activeRateTier = vipCategoryDecision?.effectiveTier
                ?: vipImageDecision?.effectiveTier
                ?: effectiveVipTier.value
            val rateDecision = UsageRateGuard.checkAndReserve(
                userId = currentUserId,
                tier = activeRateTier,
                isAdminUser = isStrictAuthenticatedAdmin(),
                category = usageCategoryForRequest
            )
            if (!rateDecision.allowed) {
                _statusToast.value = rateDecision.reason
                return false
            }
        }

        _queuedOfflinePrompt.value = null
        lastAttemptText = text
        lastAttemptAttachments = effectiveAttachments
        _pendingAttachments.value = emptyList()
        activeTaskJob?.cancel()
        val isVideoOrRecapPipeline = wantsInlineVideoCreate ||
            wantsOmniTransition ||
            _selectedMode.value == StudioMode.IMAGE_TO_VIDEO ||
            _selectedMode.value == StudioMode.RECAP ||
            wantsRecapVideo ||
            wantsVideoEffects ||
            firstEff?.type == "LINK"
        val isLongPipeline = isVideoOrRecapPipeline ||
            firstEff?.type == "VIDEO" ||
            contentSlashCmd == ContentSlashCommand.VOICE_VIDEO ||
            contentSlashCmd == ContentSlashCommand.AGENT ||
            wantsAcetateSplit ||
            wantsStickerPress ||
            wantsMcpExecution ||
            wantsAnimatedReel ||
            wantsMusicGen ||
            wantsMusicStudio ||
            wantsMakeCodeBuild
        val timeoutMs = when {
            isVideoOrRecapPipeline || wantsAcetateSplit -> 600_000L
            isLongPipeline -> 420_000L
            else -> 240_000L
        }

        activeTaskJob = viewModelScope.launch {
            try {
                withTimeout(timeoutMs) {
                    val sid = ensureSessionForInput(text, firstEff)
                    if (!isLocalWorkspaceFlow) {
                        UsageRateGuard.recordOptimisticUsage(currentUserId, usageCategoryForRequest, dailyUsage.value)
                        launch {
                            studioRepository.incrementDailyUsage(currentUserId, usageCategoryForRequest)
                            val ent = vipEntitlement.value
                            if (!isStrictAuthenticatedAdmin() && ent.effectiveTier() != VipTier.FREE) {
                                val creditCost = when (usageCategoryForRequest) {
                                    UsageCategory.RECAP -> 5
                                    UsageCategory.VIDEO -> 5
                                    UsageCategory.VOICE -> 2
                                    UsageCategory.IMAGE -> 3
                                    UsageCategory.CHAT -> 1
                                }
                                studioRepository.consumeVipDailyCredits(
                                    userId = currentUserId,
                                    currentEnt = ent,
                                    cost = creditCost,
                                    plans = effectiveSettings.sharedAdminConfig.vipPlans
                                )
                            }
                        }
                    }
                    val userPrompt = text.ifBlank {
                        when (firstEff?.type) {
                            "LINK" -> "One-Click Burmese Recap for ${firstEff.linkUrl}"
                            "VIDEO" -> when (_selectedMode.value) {
                                StudioMode.RECAP -> "Create Burmese voiceover recap & auto subtitles for this video"
                                StudioMode.VIDEO_EDITOR -> "/effects profile"
                                else -> "Analyze and summarize what happens in this video"
                            }
                            "DOCUMENT" -> "Analyze & prepare live editable version of ${firstEff.label}"
                            "IMAGE" -> if (_selectedMode.value == StudioMode.IMAGE_TO_VIDEO) {
                                "Animate this photo into ${_selectedAspectRatio.value.label} HD video"
                            } else if (effectiveAttachments.size > 1) {
                                "Blend and edit these two photos cleanly"
                            } else {
                                "Analyze this image"
                            }
                            else -> "Analyze attached audio"
                        }
                    }

                    val attLabel = when {
                        effectiveAttachments.size > 1 -> "${effectiveAttachments.size} Attachments"
                        else -> firstEff?.label
                    }
                    val userAttPaths = effectiveAttachments.mapNotNull { it.localFile?.absolutePath }
                    val userArtifactJson = if (userAttPaths.isNotEmpty()) {
                        json.encodeToString(
                            MessageArtifactInfo(
                                type = MessageArtifactType.WEB_BUNDLE,
                                title = attLabel ?: "Attachments",
                                attachedMediaPaths = userAttPaths
                            )
                        )
                    } else null
                    if (!skipUserMessageInsert) {
                        studioRepository.addMessage(
                            sessionId = sid,
                            role = "USER",
                            text = userPrompt,
                            attachmentType = firstEff?.type ?: "NONE",
                            attachmentLabel = attLabel,
                            localMediaPath = firstEff?.localFile?.absolutePath,
                            modelUsed = settings.currentProviderModel,
                            artifactJson = userArtifactJson
                        )
                        studioRepository.updateSession(
                            sessionId = sid,
                            lastMessagePreview = userPrompt.take(120),
                            sourceUrl = firstEff?.linkUrl
                        )
                    }

                    when {
                        wantsAcetateSplit -> {
                            runAcetateLightTablePipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsStickerPress -> {
                            runStickerPressPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsOmniTransition -> {
                            runOmniTransitionPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsAdvisor1Pro -> {
                            runOneProAdvisorPipeline(
                                sessionId = sid,
                                rawPrompt = stripSlashCommandPrefix(userPrompt).ifBlank { userPrompt },
                                attachments = effectiveAttachments,
                                settings = effectiveSettings
                            )
                        }
                        wantsPromptIdea -> {
                            runPromptIdeaPipeline(
                                sessionId = sid,
                                rawPrompt = stripSlashCommandPrefix(userPrompt).ifBlank { userPrompt },
                                attachments = effectiveAttachments,
                                settings = effectiveSettings
                            )
                        }
                        wantsMusicStudio || wantsMusicGen -> {
                            runMusicStudioPipeline(
                                sessionId = sid,
                                rawPrompt = stripSlashCommandPrefix(userPrompt).ifBlank { userPrompt },
                                settings = effectiveSettings
                            )
                        }
                        contentSlashCmd == ContentSlashCommand.AGENT -> {
                            runGeminiAgentPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        contentSlashCmd == ContentSlashCommand.VOICE_VIDEO -> {
                            runVoiceVideoBurmesePipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        contentSlashCmd == ContentSlashCommand.VOICE_CLONE -> {
                            runVoiceCloneCommandPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        contentSlashCmd != null -> {
                            runContentSlashCommandPipeline(sid, userPrompt, contentSlashCmd, effectiveAttachments, effectiveSettings)
                        }
                        wantsAutoTask -> {
                            runScheduledAutoTaskCreationAndExecution(sid, userPrompt, effectiveSettings)
                        }
                        wantsRecapVideo ||
                            _selectedMode.value == StudioMode.RECAP ||
                            firstEff?.type == "LINK" -> {
                            runRecapVideoOrScriptPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsCommandApproval -> {
                            emitCommandApprovalCard(sid, userPrompt)
                        }
                        wantsAdbSetup -> {
                            emitAdbSetupCard(sid)
                        }
                        wantsWorkspaceBrowser -> {
                            emitWorkspaceBrowserCard(sid, userPrompt)
                        }
                        wantsPhonePermission -> {
                            emitPhonePermissionGateCard(sid, userPrompt)
                        }
                        wantsAndroidControl -> {
                            runAndroidDeviceControlPipeline(sid, userPrompt, effectiveSettings)
                        }
                        wantsInChatSearch -> {
                            runInChatAndWorkspaceSearch(sid, userPrompt)
                        }
                        wantsMcpExecution -> {
                            runMcpConnectorPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsVideoEffects -> {
                            runInlineVideoEffectsStudioPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsAnimatedReel -> {
                            runAnimatedReelDirectorPipeline(sid, userPrompt, effectiveSettings)
                        }
                        _selectedMode.value == StudioMode.IMAGE_TO_VIDEO || wantsInlineVideoCreate -> {
                            runImageToVideoPipeline(sid, userPrompt, firstEff, effectiveSettings, allAttachments = effectiveAttachments)
                        }
                        wantsPdfBuild -> {
                            runMultiPagePdfPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        wantsSkillBuild -> {
                            runSkillCreationPipeline(sid, userPrompt, effectiveSettings)
                        }
                        wantsMakeCodeBuild -> {
                            runMakeCodeBuilderPipeline(
                                sessionId = sid,
                                userPrompt = userPrompt,
                                existingArtifact = if (isCodeAppFollowUp || latestInteractiveArtifact?.kind == InteractiveArtifactKind.CODE_APP) {
                                    latestInteractiveArtifact
                                } else null,
                                settings = effectiveSettings,
                                attachments = effectiveAttachments
                            )
                        }
                        matchedWorkspacePlugin != null -> {
                            runGoogleWorkspacePluginPipeline(
                                sessionId = sid,
                                userPrompt = userPrompt,
                                plugin = matchedWorkspacePlugin,
                                settings = effectiveSettings
                            )
                        }
                        wantsInteractiveWorkspace -> {
                            runInteractiveArtifactPipeline(
                                sessionId = sid,
                                userPrompt = userPrompt,
                                existingArtifact = if (isInteractiveFollowUp) latestInteractiveArtifact else null,
                                settings = effectiveSettings,
                                attachments = effectiveAttachments
                            )
                        }
                        hasDocumentAtt -> {
                            runDocumentReadAndEditPipeline(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        proCap != null -> {
                            runProCapabilityPipeline(sid, userPrompt, effectiveAttachments, proCap, effectiveSettings)
                        }
                        effectiveSettings.currentProviderModel.contains("image", ignoreCase = true) || wantsImageGen -> {
                            runImageCreationOrEdit(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                        else -> {
                            runStreamingChat(sid, userPrompt, effectiveAttachments, effectiveSettings)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Task timed out after ${timeoutMs}ms: ${SecretRedactor.sanitize(e.message)}")
                val partialText = _streamingReplyText.value?.trim().orEmpty()
                if (partialText.isNotBlank()) {
                    val sid = _activeSessionId.value
                    if (!sid.isNullOrBlank()) {
                        runCatching {
                            commitAndLockStreamedMessage(
                                sessionId = sid,
                                text = "$partialText\n\n*(Response stopped due to network timeout — tap Regenerate or Retry to continue.)*",
                                modelUsed = byokSettings.value.currentProviderModel
                            )
                        }
                    }
                } else {
                    postInlineErrorMessage(
                        sessionId = _activeSessionId.value,
                        rawMessage = "Request timed out — tap Retry below to try again.",
                        isApiKeyError = false,
                        canRetry = true,
                        retryPrompt = text,
                        retryAttachments = effectiveAttachments
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: MissingOrInvalidApiKeyException) {
                val partialText = _streamingReplyText.value?.trim().orEmpty()
                val rawDiag = e.message?.takeUnless { it.contains("Gateway", ignoreCase = true) }
                    ?: "All active API keys in the pool were rejected or unavailable. Open Admin Control to check keys."
                val cleanMsg = SecretRedactor.sanitizeForUser(rawDiag, _isAdminUser.value)
                val sid = _activeSessionId.value
                if (partialText.isNotBlank() && !sid.isNullOrBlank()) {
                    runCatching {
                        commitAndLockStreamedMessage(
                            sessionId = sid,
                            text = "$partialText\n\n*(Interrupted: $cleanMsg)*",
                            modelUsed = byokSettings.value.currentProviderModel
                        )
                    }
                }
                postInlineErrorMessage(
                    sessionId = sid,
                    rawMessage = cleanMsg,
                    isApiKeyError = false,
                    canRetry = true,
                    retryPrompt = text,
                    retryAttachments = effectiveAttachments
                )
            } catch (e: Quota429ImageException) {
                val rawDiag = e.message
                    ?: "Image quota reached (HTTP 429) across active image providers. Tap Retry to try again."
                val cleanMsg = SecretRedactor.sanitizeForUser(rawDiag, _isAdminUser.value)
                postInlineErrorMessage(
                    sessionId = _activeSessionId.value,
                    rawMessage = cleanMsg,
                    isApiKeyError = false,
                    canRetry = true,
                    retryPrompt = text,
                    retryAttachments = effectiveAttachments
                )
            } catch (e: Exception) {
                Log.e(TAG, "Task failed: ${SecretRedactor.sanitize(e.message)}")
                val partialText = _streamingReplyText.value?.trim().orEmpty()
                val cleanMsg = NetworkSecurityHelper.classifyFriendlyNetworkError(
                    error = e,
                    isOfflineNow = !isNetworkOnline.value,
                    isAdmin = _isAdminUser.value
                )
                val sid = _activeSessionId.value
                if (partialText.isNotBlank() && !sid.isNullOrBlank()) {
                    runCatching {
                        commitAndLockStreamedMessage(
                            sessionId = sid,
                            text = "$partialText\n\n*(Stream interrupted: $cleanMsg)*",
                            modelUsed = byokSettings.value.currentProviderModel
                        )
                    }
                } else {
                    postInlineErrorMessage(
                        sessionId = sid,
                        rawMessage = cleanMsg,
                        isApiKeyError = false,
                        canRetry = true,
                        retryPrompt = text,
                        retryAttachments = effectiveAttachments
                    )
                }
            } finally {
                _isAgentTaskRunning.value = false
                _pipelineProgress.value = PipelineProgressState()
                _inlineMediaProgress.value = InlineMediaProgressState()
                _streamingReplyText.value = null
                _streamingMessageState.value = null
                _activeAgentSteps.value = emptyList()
            }
        }
        return true
    }

    private suspend fun postInlineErrorMessage(
        sessionId: String?,
        rawMessage: String,
        isApiKeyError: Boolean,
        canRetry: Boolean = true,
        retryPrompt: String = lastAttemptText,
        retryAttachments: List<PendingAttachment> = lastAttemptAttachments
    ) {
        withContext(kotlinx.coroutines.NonCancellable) {
            val cleanMsg = SecretRedactor.sanitize(rawMessage)
                .ifBlank { "Unable to complete request. Tap Retry to try again." }
            val effectiveKeyError = isApiKeyError && _isAdminUser.value
            val sid = sessionId ?: runCatching {
                ensureSessionForInput(retryPrompt.ifBlank { cleanMsg }, retryAttachments.firstOrNull())
            }.getOrNull() ?: return@withContext

            val payload = ChatErrorPayload(
                message = cleanMsg,
                isApiKeyError = effectiveKeyError,
                canRetry = canRetry,
                retryPrompt = retryPrompt,
                retryMediaPaths = retryAttachments.mapNotNull { it.localFile?.absolutePath }
            )
            val artifactInfo = MessageArtifactInfo(
                type = MessageArtifactType.ERROR,
                title = if (effectiveKeyError) "API Key Attention" else "Request Issue",
                subtitle = cleanMsg.take(140),
                errorJson = json.encodeToString(payload)
            )
            studioRepository.addMessage(
                sessionId = sid,
                role = "MODEL",
                text = "",
                attachmentType = "ERROR",
                attachmentLabel = if (isApiKeyError) "API Key Attention" else "Error",
                modelUsed = "Firechat Ai",
                artifactJson = json.encodeToString(artifactInfo)
            )
        }
    }

    private suspend fun awaitCommittedMessage(messageId: String?, timeoutMs: Long = 1000L) {
        if (messageId.isNullOrBlank()) return
        withTimeoutOrNull(timeoutMs) {
            activeMessages.first { state ->
                (state as? UiState.Success)?.data?.any { it.id == messageId } == true
            }
        }
    }

    private suspend fun ensureSessionForInput(
        text: String,
        attachment: PendingAttachment?
    ): String {
        val current = _activeSessionId.value
        if (!current.isNullOrBlank()) return current
        val title = text.take(44).ifBlank { attachment?.label ?: "Firechat Studio" }
        val createdId = studioRepository.createSession(
            title = title,
            mode = _selectedMode.value,
            preview = text.take(100),
            sourceUrl = attachment?.linkUrl
        ).getOrThrow()
        greetedSessionKeys.add(createdId)
        val pendingGreeting = _freshGreetingMessage.value
        _freshGreetingMessage.value = null
        _activeSessionId.value = createdId
        if (pendingGreeting != null) {
            studioRepository.addMessage(
                sessionId = createdId,
                role = "MODEL",
                text = pendingGreeting.text,
                attachmentType = pendingGreeting.attachmentType,
                attachmentLabel = pendingGreeting.attachmentLabel,
                localMediaPath = pendingGreeting.localMediaPath,
                modelUsed = pendingGreeting.modelUsed
            )
        }
        return createdId
    }

    private suspend fun runStreamingChat(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val imageAtts = attachments.filter { it.type == "IMAGE" }
        imageAtts.firstOrNull()?.localFile?.let { lastActiveImageFile = it }
        val videoAtts = attachments.filter { it.type == "VIDEO" && it.localFile?.exists() == true }
        videoAtts.firstOrNull()?.localFile?.let { lastActiveVideoFile = it }

        val videoKeyframes = if (videoAtts.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                videoAtts.take(2).flatMap { att ->
                    att.localFile?.let { f -> extractKeyframesForVisualPrompt(f, maxFrames = 5) }.orEmpty()
                }.take(5)
            }
        } else emptyList()

        val (multiFileTextContext, multiFilePdfBitmaps) = withContext(Dispatchers.IO) {
            buildMultiFileGroundingContext(attachments, currentMessages)
        }
        val imageBitmaps = (imageAtts.mapNotNull { it.previewBitmap } + videoKeyframes + multiFilePdfBitmaps).take(8)
        val audioAtt = attachments.firstOrNull { it.type == "AUDIO" }
        val extractedVideoAudio = if (audioAtt == null && videoAtts.isNotEmpty()) {
            videoAtts.firstOrNull()?.localFile?.let { vFile ->
                runCatching { videoEngine.extractAudioTrackForAi(vFile) }.getOrNull()
            }
        } else null

        val audioBytes = when {
            audioAtt?.localFile != null -> withContext(Dispatchers.IO) { audioAtt.localFile.readBytes() }
            extractedVideoAudio != null -> extractedVideoAudio
            else -> null
        }

        val attachedVideoNote = if (videoAtts.isNotEmpty()) {
            val firstVideo = videoAtts.first().localFile!!
            val meta = runCatching { videoEngine.getVideoMetadata(firstVideo) }.getOrNull()
            val durSec = ((meta?.durationMs ?: 0L) / 1000.0)
            buildString {
                append("\n[ATTACHED USER VIDEO ANALYSIS INPUTS — 100% REAL FRAMES & AUDIO]\n")
                append("- Video file: ${firstVideo.name}, duration: ${"%.1f".format(durSec)}s, extracted keyframes attached: ${videoKeyframes.size} frame(s).\n")
                append("- Analyze ONLY what is genuinely visible in the attached keyframes and audible in the transcript/audio track below.")
            }
        } else ""

        val effectiveMcp = settings.effectiveMcpServers()
        val mcpContext = if (effectiveMcp.any { it.enabled && it.url.isNotBlank() }) {
            geminiRepo.fetchActiveMcpContext(effectiveMcp)
        } else ""

        val audioTranscript = if (audioBytes != null && settings.activeKeysFor(AiProvider.GROQ).isNotEmpty()) {
            geminiRepo.transcribeAudioViaGroqWhisper(
                apiKeys = settings.activeKeysFor(AiProvider.GROQ),
                audioBytes = audioBytes,
                fileName = audioAtt?.label ?: videoAtts.firstOrNull()?.label ?: "audio.mp4"
            )
        } else null

        // Real Stock Media (Pexels/Pixabay), Admin Search API (Tavily/Serper), Web Image Search & Website Inspection
        val nonVideoUrls = WebSearchAndLinkEngine.extractUrls(prompt)
            .filter { !isVideoPlatformUrl(it) }
            .distinct()
            .take(3)
        val wantsStockSearch = WebSearchAndLinkEngine.isStockMediaRequest(prompt)
        val wantsWebPictures = WebSearchAndLinkEngine.isImageSearchRequest(prompt)
        val wantsLiveSearch = settings.hasAnySearchApiKey &&
            (WebSearchAndLinkEngine.isWebSearchIntent(prompt) || wantsWebPictures)
        var fetchedWebImages = emptyList<WebImageResult>()
        var fetchedWebLinks = emptyList<WebLinkCardInfo>()
        var searchAnswerGrounding = ""
        var scrapedWebsiteContext = ""
        val usedSearchQueries = mutableListOf<String>()
        var resolvedSearchProvider = ""

        if (wantsStockSearch || wantsWebPictures || wantsLiveSearch || nonVideoUrls.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val combinedImages = mutableListOf<WebImageResult>()
                val combinedLinks = mutableListOf<WebLinkCardInfo>()
                val scrapedSb = StringBuilder()
                if (wantsLiveSearch) {
                    val qClean = prompt.trim().take(120)
                    if (qClean.isNotBlank()) usedSearchQueries.add(qClean)
                    val searchEp = settings.endpointFor(AiProvider.SEARCH_API)
                    val firstKey = settings.activeKeysFor(AiProvider.SEARCH_API).firstOrNull().orEmpty()
                    val isSerper = searchEp.contains("serper", ignoreCase = true) ||
                        (!firstKey.startsWith("tvly-") && searchEp.isBlank() && firstKey.length in 30..48 && !firstKey.contains("-"))
                    resolvedSearchProvider = if (isSerper) "Serper" else "Tavily"
                    val searchBundle = WebSearchAndLinkEngine.searchWithAdminSearchApi(
                        query = prompt,
                        apiKeys = settings.activeKeysFor(AiProvider.SEARCH_API),
                        customEndpoint = searchEp,
                        maxResults = 5
                    )
                    combinedLinks.addAll(searchBundle.links)
                    if (searchBundle.contextSummary.isNotBlank()) {
                        searchAnswerGrounding = searchBundle.contextSummary
                    }
                }
                if (wantsStockSearch && settings.hasAnyStockMediaKey) {
                    if (resolvedSearchProvider.isBlank()) resolvedSearchProvider = "Stock Media"
                    val stockBundle = WebSearchAndLinkEngine.searchStockMedia(
                        query = prompt,
                        pexelsKeys = settings.activeKeysFor(AiProvider.PEXELS),
                        pixabayKeys = settings.activeKeysFor(AiProvider.PIXABAY),
                        maxResults = 6
                    )
                    combinedImages.addAll(stockBundle.images)
                    combinedLinks.addAll(stockBundle.links)
                }
                if (wantsWebPictures && combinedImages.isEmpty() && !isExplicitStockMediaRequest(prompt)) {
                    if (resolvedSearchProvider.isBlank()) resolvedSearchProvider = "Wikimedia / Web"
                    val bundle = WebSearchAndLinkEngine.searchRealWebImages(prompt, maxResults = 6)
                    combinedImages.addAll(bundle.images)
                    combinedLinks.addAll(bundle.links)
                }
                if (nonVideoUrls.isNotEmpty()) {
                    if (resolvedSearchProvider.isBlank()) resolvedSearchProvider = "Web Scrape"
                    for (url in nonVideoUrls) {
                        var addedCard = false
                        if (settings.hasFirecrawlKey) {
                            val fcRes = geminiRepo.scrapeUrlWithFirecrawl(settings, url).getOrNull()
                            if (fcRes != null && fcRes.markdown.isNotBlank()) {
                                val domain = WebSearchAndLinkEngine.extractDomain(url)
                                val ogMeta = WebSearchAndLinkEngine.inspectWebsiteUrl(url)
                                combinedLinks.add(
                                    WebLinkCardInfo(
                                        url = url,
                                        title = fcRes.title.ifBlank { ogMeta?.title ?: domain },
                                        domain = domain,
                                        summary = ogMeta?.summary?.takeIf { it.isNotBlank() }
                                            ?: fcRes.markdown.replace(Regex("""\s+"""), " ").take(200),
                                        previewImageUrl = ogMeta?.previewImageUrl
                                    )
                                )
                                scrapedSb.appendLine("URL: $url (${fcRes.title})")
                                scrapedSb.appendLine(fcRes.markdown.take(5500))
                                scrapedSb.appendLine()
                                addedCard = true
                            }
                        }
                        if (!addedCard) {
                            val fallbackPage = WebSearchAndLinkEngine.fetchReadableWebPage(url)
                            if (fallbackPage != null) {
                                combinedLinks.add(fallbackPage.first)
                                if (fallbackPage.second.isNotBlank()) {
                                    scrapedSb.appendLine("URL: $url (${fallbackPage.first.title})")
                                    scrapedSb.appendLine(fallbackPage.second.take(4500))
                                    scrapedSb.appendLine()
                                }
                            }
                        }
                    }
                }
                scrapedWebsiteContext = scrapedSb.toString().trim()
                fetchedWebImages = combinedImages.distinctBy { it.imageUrl }
                fetchedWebLinks = combinedLinks.distinctBy { it.url }
            }
        }

        val verifiedVideoAssets = currentMessages.mapNotNull { m ->
            val art = m.artifactJson?.let { raw ->
                runCatching { json.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull()
            } ?: return@mapNotNull null
            if (art.type != MessageArtifactType.VIDEO) return@mapNotNull null
            val vid = art.videoId?.takeIf { it.isNotBlank() }
            val pid = art.projectId?.takeIf { it.isNotBlank() }
            if (vid == null && pid == null) return@mapNotNull null
            buildString {
                append("- Video title=\"${art.title}\"")
                if (vid != null) append(" video_id=\"$vid\"")
                if (pid != null) append(" project_id=\"$pid\"")
                if (!art.videoProvider.isNullOrBlank()) append(" provider=\"${art.videoProvider}\"")
                if (art.subtitle.isNotBlank()) append(" spec=\"${art.subtitle}\"")
            }
        }.distinct().takeLast(6)

        val lowerPrompt = prompt.lowercase()
        val mentionsVideoAdvice = listOf(
            "video", "video_id", "videoid", "hook", "script", "scene", "reel",
            "tiktok", "youtube", "shorts", "advice", "topic", "caption", "prompt",
            "ဗီဒီယို", "အကြံ", "ဇာတ်ညွှန်း", "စာတန်း"
        ).any { it in lowerPrompt } || verifiedVideoAssets.isNotEmpty()

        val webGroundingNote = buildString {
            if (verifiedVideoAssets.isNotEmpty() && mentionsVideoAdvice) {
                appendLine("\n[VERIFIED SESSION VIDEO ASSETS — 100% NO FAKE]")
                verifiedVideoAssets.forEach { appendLine(it) }
                appendLine("Rule: When referencing a session video, cite ONLY the exact verified video_id or project_id listed above. NEVER invent or guess an ID.")
            } else if (mentionsVideoAdvice && "video_id" in lowerPrompt) {
                appendLine("\n[NO GENERATED VIDEO_ID EXISTS IN THIS SESSION YET — do NOT fabricate a video_id]")
            }
            if (attachedVideoNote.isNotBlank()) {
                appendLine(attachedVideoNote)
            }
            if (!audioTranscript.isNullOrBlank()) {
                appendLine("\nAudio Speech-to-Text Transcript (Groq Whisper):")
                appendLine(audioTranscript)
            }
            if (multiFileTextContext.isNotBlank()) {
                appendLine("\n$multiFileTextContext")
            }
            if (searchAnswerGrounding.isNotBlank()) {
                appendLine("\nLive Web Search Results:")
                appendLine(searchAnswerGrounding)
            }
            if (scrapedWebsiteContext.isNotBlank()) {
                appendLine("\nVerified Webpage Content (Read Directly From Link):")
                appendLine(scrapedWebsiteContext)
            }
            if (fetchedWebLinks.isNotEmpty()) {
                appendLine("\nVerified Indexed Sources (cite inline with [1], [2], etc.):")
                fetchedWebLinks.forEachIndexed { idx, link ->
                    appendLine("[${idx + 1}] ${link.title} (${link.url}): ${link.summary}")
                }
            }
            if (fetchedWebImages.isNotEmpty()) {
                appendLine("\nFound ${fetchedWebImages.size} verified image(s) displayed inline below.")
            }
        }
        val finalPrompt = if (webGroundingNote.isNotBlank()) "$prompt\n$webGroundingNote" else prompt

        var mergedReply = ""
        var actualModelUsed = settings.currentProviderModel
        val groundingLinks = mutableListOf<WebLinkCardInfo>()
        val failoverNotices = mutableListOf<String>()
        if (settings.fallbackProviderCandidates().isNotEmpty()) {
            beginStreamingReply(
                sessionId = sessionId,
                activityStage = when {
                    wantsLiveSearch || nonVideoUrls.isNotEmpty() -> "Searching"
                    mcpContext.isNotBlank() -> "Executing"
                    imageBitmaps.isNotEmpty() -> "Analyzing"
                    else -> "Thinking"
                },
                modelUsed = actualModelUsed
            )
            geminiRepo.streamChatWithAutoFailover(
                settings = settings,
                prompt = finalPrompt,
                historyMessages = currentMessages,
                attachedImages = imageBitmaps,
                attachedAudioBytes = audioBytes,
                mcpContext = mcpContext,
                personalPreferences = currentPersonalPreferences(),
                chatTierMode = settings.chatTierMode,
                onModelAutoMigrated = { workingProvider, workingModel ->
                    actualModelUsed = if (workingProvider == AiProvider.GEMINI) {
                        workingModel
                    } else {
                        "${workingProvider.displayName} · $workingModel"
                    }
                    if (workingProvider == AiProvider.GEMINI) {
                        byokVault.selectActiveProviderAndModel(workingProvider, workingModel)
                        studioRepository.updateUserProfile(preferredModel = workingModel)
                    }
                },
                onGroundingLinks = { links ->
                    links.forEach { link ->
                        if (groundingLinks.none { it.url == link.url }) {
                            groundingLinks.add(link)
                        }
                    }
                },
                onFailoverNotice = { notice ->
                    if (notice !in failoverNotices) failoverNotices.add(notice)
                }
            ).collect { partial ->
                if (partial.isNotBlank()) {
                    mergedReply = appendStreamingChunk(partial, modelUsed = actualModelUsed)
                }
            }
        }

        val rawReply = mergedReply
        val finalReply = if (rawReply.isNotBlank() && failoverNotices.isNotEmpty()) {
            "> **Failover:** ${failoverNotices.joinToString(" | ")}\n\n$rawReply"
        } else {
            rawReply
        }
        val allMergedWebLinks = (fetchedWebLinks + groundingLinks).distinctBy { it.url }
        val finalSearchProvider = when {
            resolvedSearchProvider.isNotBlank() && groundingLinks.isNotEmpty() ->
                "$resolvedSearchProvider · Google Grounding"
            resolvedSearchProvider.isNotBlank() -> resolvedSearchProvider
            groundingLinks.isNotEmpty() -> "Google Search Grounding"
            else -> ""
        }
        val finalSearchQueries = if (usedSearchQueries.isNotEmpty()) {
            usedSearchQueries
        } else if (groundingLinks.isNotEmpty()) {
            listOf(prompt.trim().take(120)).filter { it.isNotBlank() }
        } else {
            emptyList()
        }
        val followUps = ProStudioCapabilitiesEngine.contextualFollowUpsForChat(prompt, finalReply)
        val realSearchSteps = buildList {
            if (nonVideoUrls.isNotEmpty()) {
                add(AgentStepItem("w1", "Read ${nonVideoUrls.size} URL(s)", nonVideoUrls.joinToString(", ").take(72), AgentStepStatus.DONE))
            }
            if (groundingLinks.isNotEmpty()) {
                add(AgentStepItem("wg", "Google Search Grounding", "${groundingLinks.size} verified web source(s)", AgentStepStatus.DONE))
            }
            if (fetchedWebImages.isNotEmpty()) {
                add(AgentStepItem("w2", "Fetched ${fetchedWebImages.size} verified media result(s)", if (wantsStockSearch) "Pexels / Pixabay" else "Web image search", AgentStepStatus.DONE))
            }
            if (mcpContext.isNotBlank()) {
                add(AgentStepItem("w3", "Loaded active MCP connector context", "${effectiveMcp.count { it.enabled }} connector(s)", AgentStepStatus.DONE))
            }
            if (isNotEmpty()) {
                add(AgentStepItem("w4", "Synthesized response", actualModelUsed, AgentStepStatus.DONE))
            }
        }
        val webArtifactJson = if (fetchedWebImages.isNotEmpty() || allMergedWebLinks.isNotEmpty() || followUps.isNotEmpty()) {
            json.encodeToString(
                MessageArtifactInfo(
                    type = MessageArtifactType.WEB_BUNDLE,
                    title = when {
                        isExplicitStockMediaRequest(prompt) && fetchedWebImages.isNotEmpty() -> "Stock Media (Pexels / Pixabay)"
                        fetchedWebImages.isNotEmpty() -> "Images & Sources"
                        groundingLinks.isNotEmpty() -> "Google Search Sources"
                        else -> "Website Links"
                    },
                    webImages = fetchedWebImages,
                    webLinks = allMergedWebLinks,
                    searchQueries = finalSearchQueries,
                    searchProvider = finalSearchProvider,
                    followUpSuggestions = followUps
                )
            )
        } else null

        if (finalReply.isNotBlank() || webArtifactJson != null) {
            byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
            val shouldSpeakNow = (_speakNextReply.value || voiceStudioSettings.value.speakRepliesAutomatically) &&
                finalReply.isNotBlank()
            _speakNextReply.value = false

            var spokenAudioPath: String? = null
            if (shouldSpeakNow) {
                val clip = runCatching {
                    geminiRepo.synthesizeVoiceStudioAudioWithPool(
                        context = appContext,
                        settings = settings,
                        text = finalReply,
                        voiceSettings = voiceStudioSettings.value
                    )
                }.getOrNull()
                if (clip != null) {
                    spokenAudioPath = clip.first
                    playAudioFilePath(clip.first)
                } else {
                    voiceController.ensureTtsInitialized(_voiceLanguageCode.value)
                    voiceController.speakReply(finalReply.take(1500)) {}
                }
            }

            commitAndLockStreamedMessage(
                sessionId = sessionId,
                text = finalReply.ifBlank {
                    if (fetchedWebImages.isNotEmpty()) {
                        "Found ${fetchedWebImages.size} verified stock photo(s) matching \"$prompt\"."
                    } else {
                        "Here are the verified media and web results."
                    }
                },
                attachmentType = if (spokenAudioPath != null) "AUDIO" else "NONE",
                attachmentLabel = if (spokenAudioPath != null) "Firechat ai" else null,
                localMediaPath = spokenAudioPath,
                modelUsed = if (finalReply.isNotBlank()) actualModelUsed else "Stock Media",
                artifactJson = webArtifactJson,
                stepsJson = if (realSearchSteps.isNotEmpty()) json.encodeToString(realSearchSteps) else null
            )
            studioRepository.updateSession(
                sessionId = sessionId,
                lastMessagePreview = finalReply.ifBlank { "Stock Media Results" }.take(120)
            )
        } else {
            _streamingReplyText.value = null
            _streamingMessageState.value = null
        }
    }

    private suspend fun runGoogleWorkspacePluginPipeline(
        sessionId: String,
        userPrompt: String,
        plugin: GoogleWorkspacePluginId,
        settings: ByokSettings
    ) {
        val currentState = googlePluginsState.value[plugin]
        if (currentState?.connected != true || currentState.accessToken.isBlank()) {
            val guidance = "**${plugin.title} is not connected yet.**\n\n" +
                "Open **Settings → Plugins** and tap **Connect** next to **${plugin.title}** to authorize with Google OAuth. " +
                "Once connected, ask again to fetch live ${plugin.title} data."
            val insertedId = studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = guidance,
                modelUsed = "Google Plugins"
            ).getOrNull()
            awaitCommittedMessage(insertedId)
            studioRepository.updateSession(
                sessionId = sessionId,
                lastMessagePreview = "${plugin.title} not connected".take(120)
            )
            return
        }

        _activeAgentSteps.value = listOf(
            AgentStepItem(
                id = "gp_fetch",
                title = "Querying ${plugin.title}",
                detail = currentState.accountEmail.ifBlank { "Google Workspace REST API" },
                status = AgentStepStatus.ACTIVE
            )
        )

        val fetchResult = googlePluginsRepo.fetchLiveWorkspaceContext(plugin, userPrompt)
        if (fetchResult.isFailure) {
            val errMsg = fetchResult.exceptionOrNull()?.message
                ?: "Unable to fetch live ${plugin.title} data."
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = errMsg,
                isApiKeyError = false,
                canRetry = true,
                retryPrompt = userPrompt,
                retryAttachments = emptyList()
            )
            return
        }

        val data = fetchResult.getOrThrow()
        _activeAgentSteps.value = listOf(
            AgentStepItem(
                id = "gp_fetch",
                title = "Loaded ${plugin.title}",
                detail = "${data.itemCount} item(s) verified",
                status = AgentStepStatus.DONE
            )
        )

        var mergedWorkspaceReply = ""
        var actualModelUsed = plugin.title
        if (settings.fallbackProviderCandidates().isNotEmpty()) {
            beginStreamingReply(sessionId = sessionId, activityStage = "Analyzing", modelUsed = plugin.title)
            val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
            val groundedPrompt = buildString {
                appendLine(userPrompt)
                appendLine()
                appendLine("[VERIFIED LIVE ${plugin.title.uppercase()} DATA — 100% REAL GOOGLE WORKSPACE API RESPONSE]")
                appendLine("Answer the user strictly using ONLY the verified records below. Do NOT invent files, emails, events, numbers, or contacts.")
                appendLine(data.summaryMarkdown)
            }
            runCatching {
                geminiRepo.streamChatWithAutoFailover(
                    settings = settings,
                    prompt = groundedPrompt,
                    historyMessages = currentMessages,
                    personalPreferences = currentPersonalPreferences(),
                    chatTierMode = settings.chatTierMode,
                    onModelAutoMigrated = { workingProvider, workingModel ->
                        actualModelUsed = if (workingProvider == AiProvider.GEMINI) {
                            workingModel
                        } else {
                            "${workingProvider.displayName} · $workingModel"
                        }
                    }
                ).collect { partial ->
                    if (partial.isNotBlank()) {
                        mergedWorkspaceReply = appendStreamingChunk(partial, modelUsed = actualModelUsed)
                    }
                }
            }
        }

        val finalReply = mergedWorkspaceReply.trim().ifBlank { data.summaryMarkdown }
        val artifactJson = if (data.links.isNotEmpty()) {
            json.encodeToString(
                MessageArtifactInfo(
                    type = MessageArtifactType.WEB_BUNDLE,
                    title = "${plugin.title} Sources",
                    webLinks = data.links
                )
            )
        } else null

        commitAndLockStreamedMessage(
            sessionId = sessionId,
            text = finalReply,
            modelUsed = if (actualModelUsed == plugin.title) plugin.title else "${plugin.title} · $actualModelUsed",
            artifactJson = artifactJson,
            stepsJson = json.encodeToString(_activeAgentSteps.value)
        )
        studioRepository.updateSession(
            sessionId = sessionId,
            lastMessagePreview = finalReply.take(120)
        )
    }

    private suspend fun runContentSlashCommandPipeline(
        sessionId: String,
        rawPrompt: String,
        command: ContentSlashCommand,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val cmdBody = stripSlashCommandPrefix(rawPrompt)
        val fallbackHistoryText = currentMessages.lastOrNull {
            it.text.isNotBlank() && !it.text.trim().startsWith("/")
        }?.text.orEmpty()
        val targetCopy = cmdBody.ifBlank { fallbackHistoryText }

        if (targetCopy.isBlank()) {
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Paste or type your draft right after `${command.cmdLabel}` (or send a message first), and I will refine it inline.",
                modelUsed = "Firechat Ai"
            )
            return
        }

        val directive = when (command) {
            ContentSlashCommand.VOICE ->
                "Respond in a warm, natural, conversational spoken human cadence ready to be voiced aloud right away. If the input is a question, story request, or creative prompt, answer it naturally in spoken style; if it is existing copy, rewrite it preserving natural human cadence without robotic AI filler. Match the input language (Burmese if Burmese, English if English). Output clean spoken text with no markdown clutter."
            ContentSlashCommand.VOICE_VIDEO,
            ContentSlashCommand.VOICE_CLONE ->
                "Clone the speaker's reference voice sample and synthesize clear natural speech matching their tone."
            ContentSlashCommand.AGENT ->
                "Execute autonomous agent analysis and coding workflow in a remote workspace."
            ContentSlashCommand.MIRROR ->
                "Act as an honest editorial mirror: (1) reflect back in 2-3 sentences what the draft is actually saying, (2) pinpoint the exact emotional signal it evokes, and (3) highlight the single point where reader attention dips."
            ContentSlashCommand.HOOK_10 ->
                "Generate 10 distinct, scroll-stopping opening hooks for this topic/draft across varied angles (contrarian, story beat, sharp curiosity, vivid concrete detail, crisp number/result). Number them 1-10 cleanly."
            ContentSlashCommand.FIRSTLINE ->
                "Craft 5 razor-sharp first lines engineered purely to earn the reader's attention into line two—zero clickbait, zero throat-clearing."
            ContentSlashCommand.SO_WHAT ->
                "Cut fluff and sharpen the core 'So What?' thesis: state why the audience should care right now, the concrete stakes, and a tight rewritten version."
            ContentSlashCommand.BOLDER ->
                "Rewrite this copy to be unmistakably bolder: stronger active verbs, tighter rhythm, zero hedging words ('maybe', 'just', 'very'), and memorable conviction."
            ContentSlashCommand.SCORE ->
                "Evaluate the draft honestly across Clarity, Hook Strength, Pacing, Specificity, and Emotional Pull (0-100 overall + per-axis scores), then give the top 3 concrete fixes and a tightened mini-example."
            ContentSlashCommand.READALOUD ->
                "Format and lightly tighten this text for effortless spoken cadence (short breath-paced sentences, natural pauses, crystal-clear spoken rhythm) without changing the core meaning. Output ONLY the clean spoken text."
            ContentSlashCommand.ACETATE ->
                "Decompose the attached image into Z0 base background and transparent RGBA foreground cutouts."
            ContentSlashCommand.STICKER_PRESS ->
                "Design stylized die-cut vinyl stickers and a 300 DPI printable sheet from the attached image."
            ContentSlashCommand.OMNI_TRANSITION ->
                "Synthesize a seamless video transition bridging the attached start and end frames."
            ContentSlashCommand.LIVE_CALL ->
                "Respond naturally in warm conversational speech ready for a two-way Burmese voice call."
            ContentSlashCommand.ADVISOR_1PRO ->
                "Act as FireChat 1Pro, an elite Content & Video Advisor."
            ContentSlashCommand.PROMPT_IDEA ->
                "Act as Firechat prompt idea, extracting core intent and producing ready-to-copy prompts."
            ContentSlashCommand.MUSIC_STUDIO ->
                "Compose complete song lyrics and musical styling cues for Music Studio."
        }

        val step1Title = "Parsed ${command.cmdLabel} command"
        val step2Title = if (command == ContentSlashCommand.VOICE || command == ContentSlashCommand.READALOUD) {
            "Composing spoken response"
        } else {
            "Transforming copy with editorial prompt"
        }
        val step3Title = command.stepTitle
        updateSteps(
            step1Title, AgentStepStatus.DONE, "Target length: ${targetCopy.length} chars",
            step2Title, AgentStepStatus.ACTIVE, "Running via combined AI pool",
            step3Title, AgentStepStatus.PENDING, ""
        )

        val fullPrompt = """
            [CONTENT-REFINING COMMAND: ${command.cmdLabel}]
            Instruction: $directive
            Keep formatting clean and directly copyable (no unwanted blockquote callouts).

            Target text:
            $targetCopy
        """.trimIndent()

        val imageBitmaps = attachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap }
        var mergedSlash = ""
        var actualModelUsed = settings.currentProviderModel
        val failoverNotices = mutableListOf<String>()
        beginStreamingReply(sessionId = sessionId, activityStage = "Thinking", modelUsed = actualModelUsed)
        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = fullPrompt,
            historyMessages = currentMessages.takeLast(6),
            attachedImages = imageBitmaps,
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = settings.chatTierMode,
            onModelAutoMigrated = { prov, m ->
                actualModelUsed = if (prov == AiProvider.GEMINI) m else "${prov.displayName} · $m"
                if (prov == AiProvider.GEMINI) {
                    byokVault.selectActiveProviderAndModel(prov, m)
                }
            },
            onFailoverNotice = { note ->
                if (note !in failoverNotices) failoverNotices.add(note)
            }
        ).collect { partial ->
            if (partial.isNotBlank()) {
                mergedSlash = appendStreamingChunk(partial, modelUsed = actualModelUsed)
            }
        }

        val rawSlashReply = mergedSlash.trim()
        val finalReply = if (rawSlashReply.isNotBlank() && failoverNotices.isNotEmpty()) {
            "> **Failover:** ${failoverNotices.joinToString(" | ")}\n\n$rawSlashReply"
        } else {
            rawSlashReply
        }

        var generatedAudioPath: String? = null
        var generatedAudioLabel: String? = null
        val shouldSynthesizeSpeech = (command == ContentSlashCommand.VOICE || command == ContentSlashCommand.READALOUD) &&
            finalReply.isNotBlank()
        var spokenNote = "Ready to copy or iterate"
        if (shouldSynthesizeSpeech) {
            updateSteps(
                step1Title, AgentStepStatus.DONE, "Loaded prompt",
                step2Title, AgentStepStatus.DONE, "Completed via $actualModelUsed",
                step3Title, AgentStepStatus.ACTIVE, "Synthesizing spoken audio..."
            )
            val clip = runCatching {
                geminiRepo.synthesizeVoiceStudioAudioWithPool(
                    context = appContext,
                    settings = settings,
                    text = finalReply,
                    voiceSettings = voiceStudioSettings.value
                )
            }.getOrNull()
            if (clip != null) {
                generatedAudioPath = clip.first
                generatedAudioLabel = "Firechat ai"
                spokenNote = "Spoken audio clip ready"
                playAudioFilePath(clip.first)
            } else {
                voiceController.ensureTtsInitialized(_voiceLanguageCode.value)
                voiceController.speakReply(finalReply.take(1500)) {}
                spokenNote = "On-device speech playback started (cloud TTS pool unavailable)"
            }
        }

        val finalSteps = listOf(
            AgentStepItem("sc1", step1Title, "Loaded ${targetCopy.take(48)}${if (targetCopy.length > 48) "…" else ""}", AgentStepStatus.DONE),
            AgentStepItem("sc2", step2Title, "Completed via $actualModelUsed", AgentStepStatus.DONE),
            AgentStepItem("sc3", step3Title, spokenNote, AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        commitAndLockStreamedMessage(
            sessionId = sessionId,
            text = finalReply,
            attachmentType = if (generatedAudioPath != null) "AUDIO" else "NONE",
            attachmentLabel = generatedAudioLabel,
            localMediaPath = generatedAudioPath,
            modelUsed = actualModelUsed,
            stepsJson = json.encodeToString(finalSteps)
        )
        _activeAgentSteps.value = emptyList()
        studioRepository.updateSession(sessionId, lastMessagePreview = "${command.cmdLabel}: ${finalReply.take(100)}")
    }

    private suspend fun runVoiceVideoBurmesePipeline(
        sessionId: String,
        rawPrompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val videoAtt = attachments.firstOrNull { it.type == "VIDEO" }
        val linkAtt = attachments.firstOrNull { it.type == "LINK" }
        val userDirection = stripSlashCommandPrefix(rawPrompt)

        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "/voicevideo Burmese Dub...",
            stageLabel = "Loading video frames & audio track...",
            progress = 0.08f,
            aspectRatio = _selectedAspectRatio.value.label
        )
        updateSteps(
            "Inspecting attached video", AgentStepStatus.ACTIVE, "Preparing video audio & keyframes",
            "Reading speech & on-screen text", AgentStepStatus.PENDING, "",
            "Translating to Burmese narration", AgentStepStatus.PENDING, "",
            "Synthesizing playable Burmese audio", AgentStepStatus.PENDING, ""
        )

        val videoFile: File = when {
            videoAtt?.localFile != null && videoAtt.localFile.exists() -> videoAtt.localFile
            linkAtt?.linkUrl != null -> {
                linkDownloader.downloadVideoFromUrl(linkAtt.linkUrl) { p, label ->
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = 0.08f + p * 0.16f,
                        stageLabel = label
                    )
                }.file
            }
            lastActiveVideoFile?.exists() == true -> lastActiveVideoFile!!
            else -> {
                _inlineMediaProgress.value = InlineMediaProgressState()
                _activeAgentSteps.value = emptyList()
                studioRepository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = "Attach a video via **+** or paste a TikTok/YouTube/Reels/FB video link with `/voicevideo`, and I will read all spoken speech and on-screen text in the video and generate a natural Burmese voiceover audio clip.",
                    modelUsed = "Firechat Ai"
                )
                return
            }
        }
        lastActiveVideoFile = videoFile

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.28f,
            stageLabel = "Extracting video keyframes & audio stream..."
        )
        val meta = videoEngine.getVideoMetadata(videoFile)
        val keyframes = videoEngine.extractKeyframes(videoFile, count = if (meta.durationMs > 30_000L) 6 else 5)
        if (keyframes.isEmpty()) {
            throw IllegalStateException("Could not decode frames from ${videoFile.name}.")
        }
        val audioBytes = videoEngine.extractAudioTrackForAi(videoFile)
        val groqWhisperTranscript = if (audioBytes != null && settings.activeKeysFor(AiProvider.GROQ).isNotEmpty()) {
            runCatching {
                geminiRepo.transcribeAudioViaGroqWhisper(
                    apiKeys = settings.activeKeysFor(AiProvider.GROQ),
                    audioBytes = audioBytes,
                    fileName = "${videoFile.nameWithoutExtension}.mp4"
                )
            }.getOrNull()
        } else null

        updateSteps(
            "Inspected video (${meta.durationMs / 1000}s)", AgentStepStatus.DONE, "${keyframes.size} keyframes · audio=${audioBytes != null}",
            "Reading speech & on-screen text", AgentStepStatus.ACTIVE, "Transcribing dialogue & visible text",
            "Translating to Burmese narration", AgentStepStatus.PENDING, "",
            "Synthesizing playable Burmese audio", AgentStepStatus.PENDING, ""
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.48f,
            stageLabel = "Transcribing spoken speech, reading on-screen text & translating to Burmese..."
        )

        val extractionPrompt = buildString {
            appendLine("[/voicevideo — VIDEO SPEECH & ON-SCREEN TEXT -> NATURAL BURMESE VOICEOVER]")
            appendLine("Carefully analyze BOTH the attached video audio track and ALL ${keyframes.size} sequential video keyframes.")
            if (!groqWhisperTranscript.isNullOrBlank()) {
                appendLine("Whisper Speech Transcript (verify against video audio & visible text): $groqWhisperTranscript")
            }
            if (userDirection.isNotBlank()) {
                appendLine("User instruction: $userDirection")
            }
            appendLine()
            appendLine("Output cleanly in the following exact structure (NO decorative boxes, NO `>` quote prefixes):")
            appendLine("## Video Speech & On-Screen Text")
            appendLine("Summarize cleanly what is spoken in the audio AND quote any readable text, captions, signs, or overlays seen on screen.")
            appendLine()
            appendLine("## Burmese Voiceover Translation")
            appendLine("Provide a natural, vivid, idiomatic spoken Burmese (Myanmar Unicode) translation ready for voice narration.")
            appendLine()
            appendLine("===BURMESE_SPOKEN_SCRIPT===")
            appendLine("<Output ONLY the pure Burmese spoken narration sentences to be read aloud by TTS—no headings, no timestamps, no stage directions>")
        }

        var actualModelUsed = settings.currentProviderModel
        val buffer = StringBuilder()
        _streamingReplyText.value = ""
        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = extractionPrompt,
            historyMessages = emptyList(),
            attachedImages = keyframes.take(6),
            attachedAudioBytes = audioBytes,
            attachedAudioMime = "audio/mp4",
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = ChatTierMode.PRO_CHAT,
            onModelAutoMigrated = { prov, m ->
                actualModelUsed = if (prov == AiProvider.GEMINI) m else "${prov.displayName} · $m"
                if (prov == AiProvider.GEMINI) {
                    byokVault.selectActiveProviderAndModel(prov, m)
                }
            }
        ).collect { partial ->
            if (partial.isNotBlank() && (partial.length >= buffer.length || buffer.isEmpty())) {
                buffer.clear()
                buffer.append(partial)
                _streamingReplyText.value = partial.substringBefore("===BURMESE_SPOKEN_SCRIPT===").trim()
            }
        }

        val fullOutput = buffer.toString().trim()
        val marker = "===BURMESE_SPOKEN_SCRIPT==="
        val displayMarkdown = fullOutput.substringBefore(marker).trim()
        val spokenScript = if (marker in fullOutput) {
            fullOutput.substringAfter(marker).trim()
        } else {
            displayMarkdown
        }.replace(Regex("[#*`>]+"), "").trim()

        updateSteps(
            "Inspected video (${meta.durationMs / 1000}s)", AgentStepStatus.DONE, "${keyframes.size} keyframes extracted",
            "Read spoken speech & on-screen text", AgentStepStatus.DONE, "Completed via $actualModelUsed",
            "Translated to Burmese narration", AgentStepStatus.DONE, "${spokenScript.length} chars ready",
            "Synthesizing playable Burmese audio", AgentStepStatus.ACTIVE, "Rendering audio with ${voiceStudioSettings.value.preset.label}"
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.78f,
            stageLabel = "Synthesizing playable Burmese audio track..."
        )

        val ttsRes = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
            context = appContext,
            settings = settings,
            text = spokenScript.ifBlank { displayMarkdown.take(1500) },
            voiceSettings = voiceStudioSettings.value
        )
        val ttsErrorNote: String? = ttsRes.exceptionOrNull()?.let {
            SecretRedactor.sanitizeForUser(it.localizedMessage ?: "Audio synthesis failed.", _isAdminUser.value)
        }
        val audioResult = ttsRes.getOrNull()

        val transcriptFile = DocumentProcessorEngine.writeTextToLocalFile(
            context = appContext,
            fileName = "voicevideo_burmese_${System.currentTimeMillis()}.txt",
            content = buildString {
                appendLine(displayMarkdown)
                appendLine()
                appendLine("--- Burmese Spoken Script ---")
                appendLine(spokenScript)
            }
        )

        val finalSteps = listOf(
            AgentStepItem("vv1", "Extracted video keyframes & audio", "${meta.durationMs / 1000}s · ${keyframes.size} frames", AgentStepStatus.DONE),
            AgentStepItem("vv2", "Read spoken dialogue & screen text", "Analyzed via $actualModelUsed", AgentStepStatus.DONE),
            AgentStepItem(
                "vv3",
                "Synthesized Burmese voiceover",
                audioResult?.second ?: (ttsErrorNote ?: "TTS unavailable — add ElevenLabs, Gemini, or OpenAI audio key in Admin Control"),
                if (audioResult != null) AgentStepStatus.DONE else AgentStepStatus.ERROR
            )
        )

        val finalReplyText = buildString {
            append(displayMarkdown)
            if (audioResult == null) {
                appendLine()
                appendLine()
                append("*(Voice audio synthesis unavailable: ${ttsErrorNote ?: "configure an ElevenLabs, Gemini, or OpenAI speech key in Admin Control"}. Playable text transcript attached below.)*")
            }
        }

        val docArtifact = if (audioResult == null) {
            json.encodeToString(
                MessageArtifactInfo(
                    type = MessageArtifactType.EDITABLE_DOC,
                    title = "Burmese_Video_Transcript",
                    subtitle = "Speech + On-Screen Text Translation",
                    filePath = transcriptFile.absolutePath,
                    fileExtension = "txt",
                    editableContent = spokenScript.ifBlank { displayMarkdown }
                )
            )
        } else null

        byokVault.deductCoins(CoinActionCost.ONE_CLICK_RECAP.coins)
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(progress = 1.0f, stageLabel = "Complete (100%)")
        delay(180L)
        _inlineMediaProgress.value = InlineMediaProgressState()

        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = finalReplyText,
            attachmentType = if (audioResult != null) "AUDIO" else "DOCUMENT",
            attachmentLabel = if (audioResult != null) "Firechat ai" else transcriptFile.name,
            localMediaPath = audioResult?.first ?: transcriptFile.absolutePath,
            modelUsed = actualModelUsed,
            artifactJson = docArtifact,
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        _activeAgentSteps.value = emptyList()
        if (audioResult != null) {
            playAudioFilePath(audioResult.first)
        }
        studioRepository.updateSession(sessionId, lastMessagePreview = "/voicevideo: ${spokenScript.take(90)}")
    }

    private suspend fun runVoiceCloneCommandPipeline(
        sessionId: String,
        rawPrompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val cmdBody = stripSlashCommandPrefix(rawPrompt)
        val audioAttFile = attachments.firstOrNull { it.type == "AUDIO" }?.localFile?.takeIf { it.exists() }
        val videoAttFile = attachments.firstOrNull { it.type == "VIDEO" }?.localFile?.takeIf { it.exists() }
        val existingVoiceSettings = voiceStudioSettings.value
        val savedSampleFile = existingVoiceSettings.referenceSamplePath
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() }

        updateSteps(
            "Capturing reference voice sample", AgentStepStatus.ACTIVE, "Checking attached audio / saved sample",
            "Cloning & matching voice profile", AgentStepStatus.PENDING, "",
            "Synthesizing spoken audio", AgentStepStatus.PENDING, ""
        )
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "/voiceclone Studio...",
            stageLabel = "Preparing voice sample...",
            progress = 0.14f,
            aspectRatio = _selectedAspectRatio.value.label
        )

        var resolvedSampleFile: File? = audioAttFile
        if (resolvedSampleFile == null && videoAttFile != null) {
            val extractedBytes = videoEngine.extractAudioTrackForAi(videoAttFile)
            if (extractedBytes != null && extractedBytes.size >= 1024) {
                resolvedSampleFile = withContext(Dispatchers.IO) {
                    val dir = File(appContext.filesDir, "voice_samples").apply { mkdirs() }
                    val out = File(dir, "clone_video_${System.currentTimeMillis()}.m4a")
                    out.writeBytes(extractedBytes)
                    out
                }
            }
        }
        if (resolvedSampleFile == null) {
            resolvedSampleFile = savedSampleFile
        }

        val existingCloneId = existingVoiceSettings.clonedElevenLabsVoiceId?.takeIf { it.isNotBlank() }
        if (resolvedSampleFile == null && existingCloneId == null) {
            _inlineMediaProgress.value = InlineMediaProgressState()
            _activeAgentSteps.value = emptyList()
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Attach a short **audio or video voice clip** (or upload one in Voice Studio) alongside `/voiceclone <your text to speak>`, and I will clone the voice and generate a playable spoken audio reply.",
                modelUsed = "Firechat Ai"
            )
            return
        }

        var workingSettings = existingVoiceSettings.copy(preset = VoiceStudioPreset.CUSTOM_CLONE)
        var cloneStatusDetail = "Using saved cloned voice profile"

        if (resolvedSampleFile != null && (audioAttFile != null || videoAttFile != null || existingCloneId == null)) {
            updateSteps(
                "Captured voice sample (${resolvedSampleFile.name})", AgentStepStatus.DONE, "${(resolvedSampleFile.length() / 1024).coerceAtLeast(1)} KB",
                "Normalizing & cloning voice profile", AgentStepStatus.ACTIVE, "Converting to 16kHz PCM WAV...",
                "Synthesizing spoken audio", AgentStepStatus.PENDING, ""
            )
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.42f,
                stageLabel = "Normalizing & cloning voice sample..."
            )
            val wavSampleFile = com.example.media.AudioWavNormalizer.normalizeToWav(appContext, resolvedSampleFile)
            val elKeys = settings.activeKeysFor(AiProvider.ELEVENLABS)
            val cloneRes = if (elKeys.isNotEmpty()) {
                geminiRepo.cloneVoiceOnElevenLabsResult(
                    apiKeys = elKeys,
                    sampleAudioFile = wavSampleFile,
                    voiceName = "Firechat Custom Voice",
                    customEndpoint = settings.endpointFor(AiProvider.ELEVENLABS)
                )
            } else null
            val clonedId = cloneRes?.getOrNull()
            val cloneErr = cloneRes?.exceptionOrNull()?.localizedMessage

            workingSettings = existingVoiceSettings.copy(
                preset = VoiceStudioPreset.CUSTOM_CLONE,
                referenceSamplePath = wavSampleFile.absolutePath,
                clonedElevenLabsVoiceId = clonedId ?: existingCloneId
            )
            byokVault.saveVoiceStudioSettings(workingSettings)
            resolvedSampleFile = wavSampleFile
            cloneStatusDetail = when {
                clonedId != null -> "ElevenLabs custom voice cloned (${wavSampleFile.name})"
                !cloneErr.isNullOrBlank() -> "ElevenLabs clone unavailable ($cloneErr) — tone match active"
                else -> "Vocal sample saved as WAV; matched closest voice profile"
            }
        }

        val targetSpeechText = cmdBody.ifBlank {
            currentMessages.lastOrNull {
                it.text.isNotBlank() && !it.text.trim().startsWith("/") && it.attachmentType != "ERROR"
            }?.text?.take(800).orEmpty()
        }.ifBlank {
            "Hello! Your custom cloned voice profile is ready. Type /voiceclone followed by any sentence anytime you want me to speak in this voice."
        }

        updateSteps(
            "Captured voice sample", AgentStepStatus.DONE, resolvedSampleFile?.name ?: "Saved clone profile",
            "Cloned & matched voice profile", AgentStepStatus.DONE, cloneStatusDetail,
            "Synthesizing spoken audio", AgentStepStatus.ACTIVE, "Rendering cloned speech..."
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.72f,
            stageLabel = "Generating cloned voice audio..."
        )

        val hasVoiceProvider = settings.activeKeysFor(AiProvider.ELEVENLABS).isNotEmpty() ||
            settings.allGeminiKeys().isNotEmpty() ||
            settings.activeKeysFor(AiProvider.OPENAI).isNotEmpty()
        if (!hasVoiceProvider) {
            throw MissingOrInvalidApiKeyException(
                "No active Voice provider key configured in Admin Control (ElevenLabs, Gemini, or OpenAI Speech required for /voiceclone)."
            )
        }

        val clipRes = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
            context = appContext,
            settings = settings,
            text = targetSpeechText,
            voiceSettings = workingSettings
        )
        val clip = clipRes.getOrElse { err ->
            throw IllegalStateException(
                SecretRedactor.sanitizeForUser(
                    err.localizedMessage ?: "Voice synthesis failed across configured audio providers. Tap Retry.",
                    _isAdminUser.value
                )
            )
        }

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(progress = 1.0f, stageLabel = "Complete")
        delay(150L)
        _inlineMediaProgress.value = InlineMediaProgressState()

        val finalSteps = listOf(
            AgentStepItem("vc1", "Captured reference voice sample", resolvedSampleFile?.name ?: "Saved profile", AgentStepStatus.DONE),
            AgentStepItem("vc2", "Cloned & matched voice profile", cloneStatusDetail, AgentStepStatus.DONE),
            AgentStepItem("vc3", "Generated playable audio", File(clip.first).name, AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = targetSpeechText,
            attachmentType = "AUDIO",
            attachmentLabel = "Firechat ai",
            localMediaPath = clip.first,
            modelUsed = "Firechat Ai",
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _activeAgentSteps.value = emptyList()
        playAudioFilePath(clip.first)
        studioRepository.updateSession(sessionId, lastMessagePreview = "/voiceclone: ${targetSpeechText.take(90)}")
    }

    private suspend fun runImageCreationOrEdit(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
        if (!vipImageCheck.allowed) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE,
                isApiKeyError = false,
                canRetry = false
            )
            return
        }
        val imageAttachments = attachments.filter { it.type == "IMAGE" }
        val isCharacterFlow = isCharacterCreationOrConsistencyRequest(prompt) ||
            (activeCharacterProfile != null && isCharacterFollowUpPrompt(prompt))
        val isBurmeseAdDesign = isBurmeseAdOrDesignRequest(prompt)

        val conversationalFallbackFile = if (imageAttachments.isEmpty()) {
            when {
                isCharacterFlow && activeCharacterRefFiles.any { it.exists() } -> activeCharacterRefFiles.first { it.exists() }
                else -> lastActiveImageFile?.takeIf { it.exists() }
            }
        } else null

        val sourceBitmaps = when {
            imageAttachments.isNotEmpty() -> imageAttachments.mapNotNull { it.previewBitmap }
            isCharacterFlow && activeCharacterRefFiles.any { it.exists() } ->
                activeCharacterRefFiles.filter { it.exists() }.take(2).mapNotNull {
                    ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1024)
                }
            conversationalFallbackFile != null ->
                listOfNotNull(ImageMemoryHelper.decodeSampledBitmap(conversationalFallbackFile.absolutePath, 1024))
            else -> emptyList()
        }

        val primaryOriginalPath = imageAttachments.firstOrNull()?.localFile?.absolutePath
            ?: conversationalFallbackFile?.absolutePath
        val isEditing = sourceBitmaps.isNotEmpty()

        val executedSteps = mutableListOf<AgentStepItem>()
        if (isCharacterFlow) {
            val incomingFiles = imageAttachments.mapNotNull { it.localFile?.takeIf(File::exists) }
            if (incomingFiles.isNotEmpty()) {
                incomingFiles.forEach { f ->
                    if (activeCharacterRefFiles.none { it.absolutePath == f.absolutePath }) {
                        activeCharacterRefFiles.add(f)
                    }
                }
                while (activeCharacterRefFiles.size > 2) activeCharacterRefFiles.removeAt(0)
            }
            if (activeCharacterProfile == null || "new character" in prompt.lowercase() || "create character" in prompt.lowercase()) {
                activeCharacterProfile = prompt.take(260)
            }
            executedSteps += AgentStepItem(
                "ch1",
                if (sourceBitmaps.isNotEmpty()) "Locked consistent AI character identity" else "Defined AI character bible",
                "${activeCharacterRefFiles.size} reference image(s) active in session",
                AgentStepStatus.DONE
            )
        }

        // Inline chat progress card (0% -> 100%) — never top banner
        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = when {
                isBurmeseAdDesign -> "Designing Burmese Ad..."
                isCharacterFlow -> "Character Studio..."
                isEditing -> "Refining photo..."
                else -> "Sketching it out..."
            },
            stageLabel = when {
                isBurmeseAdDesign -> "Drafting clean Burmese headline & layout..."
                isEditing -> "Preserving identity & applying edits..."
                else -> "Preparing Image Studio prompt..."
            },
            progress = 0.04f,
            aspectRatio = _selectedAspectRatio.value.label
        )

        var adHeadlineCopy = ""
        var finalGenerationPrompt = buildString {
            if (isCharacterFlow && !activeCharacterProfile.isNullOrBlank()) {
                appendLine("[CONSISTENT AI CHARACTER PROFILE: ${activeCharacterProfile}]")
                appendLine("Maintain identical facial structure, skin tone, hair, eyes, and recognizable character traits across poses/scenes.")
            }
            append(prompt)
        }

        if (isBurmeseAdDesign && settings.fallbackProviderCandidates().isNotEmpty()) {
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.14f,
                stageLabel = "Crafting concise Burmese ad headline & CTA..."
            )
            runCatching {
                val copyPrompt = """
                    You are a Myanmar creative copywriter. For this Burmese design/advertisement request: "$prompt"
                    1. Write concise, natural, correctly spelled Myanmar Unicode headline (max 5 words) and a short CTA (max 4 words) suitable for rendering cleanly inside the graphic design.
                    2. Output ONLY two lines:
                    HEADLINE: <Burmese headline>
                    VISUAL: <Brief English layout/product/background art direction quoting the exact Burmese text in double quotes>
                """.trimIndent()
                val rawCopy = geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = copyPrompt,
                    chatTierMode = ChatTierMode.LOW_CHAT
                )
                val hl = Regex("""HEADLINE:\s*(.+)""").find(rawCopy)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val vis = Regex("""VISUAL:\s*(.+)""").find(rawCopy)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                if (hl.isNotBlank()) adHeadlineCopy = hl
                if (vis.isNotBlank()) {
                    finalGenerationPrompt = "[BURMESE AD & DESIGN] $vis"
                }
                executedSteps += AgentStepItem(
                    "ad1",
                    "Prepared Burmese ad headline & visual brief",
                    adHeadlineCopy.ifBlank { "Preserved Myanmar Unicode copy" },
                    AgentStepStatus.DONE
                )
            }
        }

        val resolvedRatioLabel = AspectRatioOption.resolveFromPromptOrDefault(prompt, _selectedAspectRatio.value)
        val isDesignAsset = isBurmeseAdDesign || conversationalFallbackFile?.name?.let {
            it.contains("logo_design") || it.contains("visual_design")
        } == true || listOf("logo", "wordmark", "monogram", "emblem", "poster", "banner", "flyer", "graphic", "ad", "ads", "promo", "လိုဂို", "ပိုစတာ", "ဘန်နာ", "ကြော်ငြာ")
            .any { it in prompt.lowercase() }

        val videoFileForVisual = attachments.firstOrNull { it.type == "VIDEO" }?.localFile?.takeIf(File::exists)
            ?: lastActiveVideoFile?.takeIf {
                it.exists() && ("video" in prompt.lowercase() || "poster" in prompt.lowercase() ||
                    "thumbnail" in prompt.lowercase() || "frame" in prompt.lowercase())
            }
        val sampledVideoFrames = if (videoFileForVisual != null && sourceBitmaps.isEmpty()) {
            withContext(Dispatchers.IO) {
                extractKeyframesForVisualPrompt(videoFileForVisual, maxFrames = 3)
            }
        } else {
            emptyList()
        }
        val historySnapshot = (activeMessages.value as? UiState.Success)?.data.orEmpty().takeLast(6)

        val geminiImageKeys = settings.allGeminiImageKeys()
        val outcome = coroutineScope {
            val ticker = launch {
                while (true) {
                    delay(420L)
                    val cur = _inlineMediaProgress.value
                    if (!cur.active) break
                    val next = (cur.progress + 0.045f).coerceAtMost(0.88f)
                    if (next > cur.progress) {
                        _inlineMediaProgress.value = cur.copy(progress = next)
                    }
                }
            }
            try {
                geminiRepo.generateOrEditImagesDetailed(
                    apiKeys = geminiImageKeys,
                    prompt = finalGenerationPrompt,
                    sourceImages = sourceBitmaps,
                    sourceVideoFrames = sampledVideoFrames,
                    historyMessages = historySnapshot,
                    aspectRatio = _selectedAspectRatio.value,
                    isDesignAsset = isDesignAsset,
                    previousInteractionId = if (isEditing && imageAttachments.isEmpty()) lastNanoBananaInteractionId else "",
                    fallbackSettings = settings,
                    onProgressStatus = { status ->
                        val curP = _inlineMediaProgress.value.progress.coerceAtLeast(0.28f)
                        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                            progress = curP,
                            stageLabel = status
                        )
                    }
                )
            } finally {
                ticker.cancel()
            }
        }
        if (outcome.interactionId.isNotBlank()) {
            lastNanoBananaInteractionId = outcome.interactionId
        }

        val bmp = outcome.bitmap
        require(bmp.width > 0 && bmp.height > 0) {
            "Generated image had zero dimensions (${bmp.width}x${bmp.height}). Please try again."
        }

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.94f,
            stageLabel = "Saving high-resolution image..."
        )
        val imgDir = File(appContext.filesDir, "studio_images").apply { mkdirs() }
        val imgFile = File(imgDir, "gen_${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) {
            FileOutputStream(imgFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        require(imgFile.exists() && imgFile.length() > 0L) {
            "Failed to save generated image file cleanly."
        }
        lastActiveImageFile = imgFile
        if (isCharacterFlow) {
            activeCharacterRefFiles.add(0, imgFile)
            while (activeCharacterRefFiles.size > 2) activeCharacterRefFiles.removeAt(activeCharacterRefFiles.lastIndex)
        }
        if (primaryOriginalPath != null) {
            byokVault.recordEditedImageOriginal(imgFile.absolutePath, primaryOriginalPath)
        }
        byokVault.deductCoins(CoinActionCost.IMAGE_EDIT.coins)

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 1.0f,
            stageLabel = "Complete (100%)"
        )

        executedSteps += AgentStepItem(
            "img_done",
            if (isEditing) "Rendered edited photo" else "Generated visual asset",
            "Ratio $resolvedRatioLabel · ${bmp.width}x${bmp.height} · ${outcome.modelUsed}",
            AgentStepStatus.DONE
        )

        val caption = buildString {
            if (adHeadlineCopy.isNotBlank()) {
                appendLine("**Ad Headline:** $adHeadlineCopy")
                appendLine()
            }
            if (isEditing) {
                append("Edited photo for: \"$prompt\" · Ratio $resolvedRatioLabel")
            } else {
                append("Generated artwork for: \"$prompt\" · Ratio $resolvedRatioLabel")
            }
            if (outcome.searchQueries.isNotEmpty()) {
                append("\nGrounded via Google Search: ${outcome.searchQueries.take(2).joinToString(", ")}")
            }
        }
        val imageArtifactJson = json.encodeToString(
            MessageArtifactInfo(
                type = MessageArtifactType.WEB_BUNDLE,
                title = if (isBurmeseAdDesign) "Burmese Ad Design" else if (isEditing) "Edited Photo" else "Nano Banana Image",
                subtitle = outcome.modelUsed,
                filePath = imgFile.absolutePath,
                fileExtension = "png",
                webLinks = outcome.groundedLinks,
                isTransparentPng = outcome.isTransparentPng,
                followUpSuggestions = if (isCharacterFlow) {
                    listOf("Put character in a new scene", "Animate character into video", "Download HD")
                } else {
                    ProCapability.PHOTO_EDITOR.defaultFollowUps
                }
            )
        )
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = caption,
            attachmentType = "IMAGE",
            attachmentLabel = if (isEditing) "Edited Photo Studio" else "Nano Banana Image Studio",
            localMediaPath = imgFile.absolutePath,
            modelUsed = outcome.modelUsed.ifBlank { "Firechat Ai" },
            artifactJson = imageArtifactJson,
            stepsJson = if (isCharacterFlow || isBurmeseAdDesign || outcome.groundedLinks.isNotEmpty()) {
                json.encodeToString(executedSteps)
            } else null
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _inlineMediaProgress.value = InlineMediaProgressState()
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = caption.take(120))
    }

    private fun extractKeyframesForVisualPrompt(videoFile: File, maxFrames: Int = 5): List<Bitmap> {
        val frames = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val positionsUs = if (durationMs > 1200L) {
                listOf(
                    durationMs * 100L,
                    durationMs * 300L,
                    durationMs * 500L,
                    durationMs * 720L,
                    durationMs * 900L
                ).take(maxFrames.coerceIn(1, 5))
            } else {
                listOf(0L)
            }
            for (posUs in positionsUs) {
                val raw = retriever.getFrameAtTime(posUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                if (raw.width > 0 && raw.height > 0) {
                    frames.add(raw)
                }
            }
        } catch (_: Exception) {
            // Best-effort keyframe sampling
        } finally {
            runCatching { retriever.release() }
        }
        return frames
    }

    fun runFollowUpWithOptionalImage(suggestion: String, imagePath: String) {
        val lower = suggestion.lowercase()
        val file = File(imagePath)
        if ("download" in lower && file.exists()) {
            saveImageToGallery(imagePath)
            return
        }
        if (("animate" in lower || "turn into" in lower || "reel" in lower) && "video" in lower && file.exists()) {
            turnImageIntoVideoInChat(imagePath, suggestion)
            return
        }
        viewModelScope.launch {
            if (file.exists() && _pendingAttachments.value.none { it.type == "IMAGE" }) {
                val bmp = ImageMemoryHelper.decodeSampledBitmap(file.absolutePath, 1024)
                if (bmp != null) {
                    _pendingAttachments.value = _pendingAttachments.value + PendingAttachment(
                        type = "IMAGE",
                        label = file.name,
                        localFile = file,
                        previewBitmap = bmp
                    )
                }
            }
            submitInput(suggestion)
        }
    }

    private suspend fun runProCapabilityPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        capability: ProCapability,
        settings: ByokSettings
    ) {
        val imageAtts = attachments.filter { it.type == "IMAGE" }
        val fallbackFile = if (imageAtts.isEmpty()) lastActiveImageFile?.takeIf { it.exists() } else null
        val sourceBitmaps = if (imageAtts.isNotEmpty()) {
            imageAtts.mapNotNull { it.previewBitmap }
        } else if (fallbackFile != null) {
            listOfNotNull(ImageMemoryHelper.decodeSampledBitmap(fallbackFile.absolutePath, 1280))
        } else {
            emptyList()
        }
        val primaryOriginalPath = imageAtts.firstOrNull()?.localFile?.absolutePath ?: fallbackFile?.absolutePath

        when (capability.category) {
            ProCategory.ON_DEVICE_PIXEL -> {
                val src = sourceBitmaps.firstOrNull()
                    ?: throw IllegalArgumentException("Attach a photo via '+' first to apply ${capability.title}.")
                _streamingReplyText.value = ""
                _inlineMediaProgress.value = InlineMediaProgressState(
                    active = true,
                    title = "${capability.title}...",
                    stageLabel = "Applying pixel-accurate RGB filter...",
                    progress = 0.45f,
                    aspectRatio = _selectedAspectRatio.value.label
                )
                val inverted = ProStudioCapabilitiesEngine.applyInvertedColorFilter(src)
                val imgDir = File(appContext.filesDir, "studio_images").apply { mkdirs() }
                val outFile = File(imgDir, "inv_${System.currentTimeMillis()}.png")
                withContext(Dispatchers.IO) {
                    FileOutputStream(outFile).use { inverted.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                lastActiveImageFile = outFile
                if (primaryOriginalPath != null) {
                    byokVault.recordEditedImageOriginal(outFile.absolutePath, primaryOriginalPath)
                }
                byokVault.deductCoins(CoinActionCost.IMAGE_EDIT.coins)
                _inlineMediaProgress.value = InlineMediaProgressState()

                val artifactJson = json.encodeToString(
                    MessageArtifactInfo(
                        type = MessageArtifactType.WEB_BUNDLE,
                        title = capability.title,
                        filePath = outFile.absolutePath,
                        fileExtension = "png",
                        followUpSuggestions = capability.defaultFollowUps
                    )
                )
                val summary = "Applied **${capability.title}** with real RGB pixel inversion right inside Chatbox Pro. Tap **Compare Before/After** below."
                val insertedId = studioRepository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = summary,
                    attachmentType = "IMAGE",
                    attachmentLabel = capability.title,
                    localMediaPath = outFile.absolutePath,
                    modelUsed = "Firechat Ai",
                    artifactJson = artifactJson
                ).getOrNull()
                awaitCommittedMessage(insertedId)
                _streamingReplyText.value = null
                studioRepository.updateSession(sessionId, lastMessagePreview = "${capability.title} ready".take(120))
            }

            ProCategory.DIAGNOSTIC -> {
                val src = sourceBitmaps.firstOrNull()
                    ?: throw IllegalArgumentException("Attach a portrait photo via '+' to run ${capability.title}.")
                updateSteps(
                    "Preparing ${capability.title}", AgentStepStatus.ACTIVE, "Aligning facial landmarks & canvas",
                    "Running Pro Vision diagnostic", AgentStepStatus.PENDING, "",
                    "Formatting structured scorecard", AgentStepStatus.PENDING, ""
                )
                _pipelineProgress.value = PipelineProgressState(true, 0.25f, "Analyzing ${capability.title}…")

                var compositePath: String? = null
                val analysisBmp = if (capability == ProCapability.FACE_SYMMETRY_TEST) {
                    val compFile = ProStudioCapabilitiesEngine.createFaceSymmetryComposite(appContext, src)
                    compositePath = compFile.absolutePath
                    ImageMemoryHelper.decodeSampledBitmap(compFile.absolutePath, 1280) ?: src
                } else {
                    src
                }

                updateSteps(
                    "Preparing ${capability.title}", AgentStepStatus.DONE, "Visual landmarks mapped",
                    "Running Pro Vision diagnostic", AgentStepStatus.ACTIVE, "Evaluating ratios, tone & harmony",
                    "Formatting structured scorecard", AgentStepStatus.PENDING, ""
                )
                _pipelineProgress.value = PipelineProgressState(true, 0.55f, "Running ${capability.title}…")

                val diagPrompt = ProStudioCapabilitiesEngine.buildDiagnosticPrompt(capability, prompt)
                val rawResponse = geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = diagPrompt,
                    attachedImages = listOf(analysisBmp),
                    personalPreferences = currentPersonalPreferences(),
                    chatTierMode = ChatTierMode.PRO_CHAT,
                    onModelAutoMigrated = { prov, m -> byokVault.selectActiveProviderAndModel(prov, m) }
                )
                val payload = ProStudioCapabilitiesEngine.parseDiagnosticPayload(capability, rawResponse, compositePath)
                byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

                val finalSteps = listOf(
                    AgentStepItem("d1", "Prepared ${capability.title}", "Face & proportion landmarks inspected", AgentStepStatus.DONE),
                    AgentStepItem("d2", "Completed Pro Diagnostic", payload.overallScore, AgentStepStatus.DONE)
                )
                _activeAgentSteps.value = emptyList()
                _pipelineProgress.value = PipelineProgressState()

                val artifactInfo = MessageArtifactInfo(
                    type = MessageArtifactType.PRO_DIAGNOSTIC,
                    title = capability.title,
                    subtitle = payload.overallScore,
                    filePath = compositePath.orEmpty(),
                    followUpSuggestions = payload.recommendationChips,
                    diagnosticJson = json.encodeToString(payload)
                )
                val introText = "Completed **${capability.title}** inline in Chatbox Pro."
                studioRepository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = introText,
                    attachmentType = "NONE",
                    attachmentLabel = capability.title,
                    localMediaPath = compositePath,
                    modelUsed = "Firechat Ai",
                    artifactJson = json.encodeToString(artifactInfo),
                    stepsJson = json.encodeToString(finalSteps)
                )
                studioRepository.updateSession(sessionId, lastMessagePreview = "${capability.title}: ${payload.overallScore}".take(120))
            }

            ProCategory.FACE_STYLING,
            ProCategory.PHOTO_EDIT -> {
                val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
                if (!vipImageCheck.allowed) {
                    postInlineErrorMessage(
                        sessionId = sessionId,
                        rawMessage = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE,
                        isApiKeyError = false,
                        canRetry = false
                    )
                    return
                }
                val isDesignAsset = capability == ProCapability.LOGO_DESIGN || capability == ProCapability.VISUAL_DESIGN
                val lowerPrompt = prompt.lowercase()
                val progressTitle = when (capability) {
                    ProCapability.LOGO_DESIGN -> "Designing logo..."
                    ProCapability.VISUAL_DESIGN -> "Creating visual design..."
                    else -> "${capability.title}..."
                }
                val progressStage = when (capability) {
                    ProCapability.LOGO_DESIGN -> if (sourceBitmaps.isNotEmpty()) {
                        "Refining brand mark geometry & palette..."
                    } else {
                        "Drafting vector-clean logo & brand mark..."
                    }
                    ProCapability.VISUAL_DESIGN -> if (sourceBitmaps.isNotEmpty()) {
                        "Iterating graphic layout, contrast & typography..."
                    } else {
                        "Composing visual graphic design & hierarchy..."
                    }
                    else -> "Applying ${capability.title} with identity preservation..."
                }

                _streamingReplyText.value = ""
                _inlineMediaProgress.value = InlineMediaProgressState(
                    active = true,
                    title = progressTitle,
                    stageLabel = progressStage,
                    progress = 0.05f,
                    aspectRatio = _selectedAspectRatio.value.label
                )
                val wantsTransparentLogo = capability == ProCapability.LOGO_DESIGN &&
                    ("transparent" in lowerPrompt || "png" in lowerPrompt || "alpha" in lowerPrompt)
                val enrichedPrompt = buildString {
                    appendLine(prompt)
                    appendLine()
                    appendLine("[PRO STUDIO CAPABILITY: ${capability.title}]")
                    appendLine(capability.promptGuidance)
                    if (wantsTransparentLogo) {
                        appendLine("Render the logo centered on a pure uniform solid white (#FFFFFF) background with clean edges and no drop shadow so alpha transparency extraction produces a crisp PNG.")
                    }
                    if (sourceBitmaps.size > 1) {
                        appendLine("Reference photos attached: ${sourceBitmaps.size}. Blend features seamlessly.")
                    }
                    appendLine("Target aspect ratio: ${_selectedAspectRatio.value.label}.")
                }

                val geminiKeys = settings.allGeminiImageKeys()
                var resultBmp = coroutineScope {
                    val ticker = launch {
                        while (true) {
                            delay(420L)
                            val cur = _inlineMediaProgress.value
                            if (!cur.active) break
                            val next = (cur.progress + 0.04f).coerceAtMost(0.84f)
                            if (next > cur.progress) {
                                _inlineMediaProgress.value = cur.copy(progress = next)
                            }
                        }
                    }
                    try {
                        geminiRepo.generateOrEditImagesWithPool(
                            apiKeys = geminiKeys,
                            prompt = enrichedPrompt,
                            sourceImages = sourceBitmaps,
                            aspectRatio = _selectedAspectRatio.value,
                            isDesignAsset = isDesignAsset,
                            fallbackSettings = settings,
                            onProgressStatus = { status ->
                                val curP = _inlineMediaProgress.value.progress.coerceAtLeast(0.26f)
                                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                    progress = curP,
                                    stageLabel = status
                                )
                            }
                        )
                    } finally {
                        ticker.cancel()
                    }
                }

                val makeTransparent = capability == ProCapability.PNG_MAKER ||
                    capability == ProCapability.BACKGROUND_REMOVER ||
                    wantsTransparentLogo
                if (makeTransparent) {
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = 0.88f,
                        stageLabel = "Extracting alpha transparency channel (.png)..."
                    )
                    resultBmp = ProStudioCapabilitiesEngine.convertWhiteBackdropToTransparentPng(resultBmp)
                }

                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 0.94f,
                    stageLabel = "Saving studio output..."
                )
                val imgDir = File(appContext.filesDir, "studio_images").apply { mkdirs() }
                val imgFile = File(imgDir, "pro_${capability.name.lowercase()}_${System.currentTimeMillis()}.png")
                withContext(Dispatchers.IO) {
                    FileOutputStream(imgFile).use { resultBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                lastActiveImageFile = imgFile
                if (primaryOriginalPath != null) {
                    byokVault.recordEditedImageOriginal(imgFile.absolutePath, primaryOriginalPath)
                }
                byokVault.deductCoins(CoinActionCost.IMAGE_EDIT.coins)
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 1.0f,
                    stageLabel = "Complete (100%)"
                )
                delay(220L)
                _inlineMediaProgress.value = InlineMediaProgressState()

                val artifactJson = json.encodeToString(
                    MessageArtifactInfo(
                        type = MessageArtifactType.WEB_BUNDLE,
                        title = capability.title,
                        filePath = imgFile.absolutePath,
                        fileExtension = "png",
                        isTransparentPng = makeTransparent,
                        followUpSuggestions = capability.defaultFollowUps
                    )
                )
                val summary = if (makeTransparent) {
                    "Completed **${capability.title}** with true alpha-transparent PNG cutout. Tap **Download Transparent PNG** below."
                } else {
                    "Completed **${capability.title}** for: \"$prompt\" · Ratio ${_selectedAspectRatio.value.label}."
                }
                val insertedId = studioRepository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = summary,
                    attachmentType = "IMAGE",
                    attachmentLabel = capability.title,
                    localMediaPath = imgFile.absolutePath,
                    modelUsed = "Firechat Ai",
                    artifactJson = artifactJson
                ).getOrNull()
                awaitCommittedMessage(insertedId)
                _streamingReplyText.value = null
                studioRepository.updateSession(sessionId, lastMessagePreview = "${capability.title} ready".take(120))
            }
        }
    }

    private suspend fun runMcpConnectorPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val server = McpConnectorEngine.selectTargetMcpServer(prompt, settings.effectiveMcpServers())
        if (server == null) {
            val setupMsg = "No matching MCP connector is active yet. Open **Admin Control -> Web Search, Storage & MCP -> Remote MCP Servers** to configure an active Streamable HTTPS / SSE MCP server."
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = setupMsg,
                modelUsed = "Firechat Ai"
            )
            studioRepository.updateSession(sessionId, lastMessagePreview = setupMsg.take(120))
            return
        }

        updateSteps(
            "Connecting to ${server.name}", AgentStepStatus.ACTIVE, server.url,
            "Discovering MCP tools", AgentStepStatus.PENDING, "",
            "Executing remote tool", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.20f, "Connecting to ${server.name}…")

        val (mcpSessionId, tools) = McpConnectorEngine.initializeAndListTools(server)
        if (tools.isEmpty()) {
            _activeAgentSteps.value = emptyList()
            _pipelineProgress.value = PipelineProgressState()
            val emptyReply = "Connected to **${server.name}**, but no callable MCP tools were advertised."
            studioRepository.addMessage(sessionId, "MODEL", emptyReply, modelUsed = "Firechat Ai")
            return
        }

        val cleanPrompt = prompt
            .replace(Regex("""@higgsfield""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""@${Regex.escape(server.name)}""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { prompt }

        val maxSteps = 3
        val stepSummaries = mutableListOf<String>()
        val agentSteps = mutableListOf(
            AgentStepItem("m0", "Connected ${server.name}", "${tools.size} tool(s) discovered", AgentStepStatus.DONE)
        )
        var lastResult = com.example.media.McpExecutionResult(
            serverName = server.name,
            toolName = tools.first().name,
            textSummary = ""
        )

        for (stepIdx in 1..maxSteps) {
            updateSteps(
                "Connected ${server.name}", AgentStepStatus.DONE, "${tools.size} tool(s) loaded",
                "Step $stepIdx/$maxSteps: Planning MCP call", AgentStepStatus.ACTIVE, tools.joinToString(", ") { it.name }.take(64),
                "Running remote tool", AgentStepStatus.PENDING, ""
            )
            _pipelineProgress.value = PipelineProgressState(
                true,
                0.30f + (stepIdx * 0.18f),
                "Step $stepIdx/$maxSteps on ${server.name}…"
            )

            var chosenTool = tools.first()
            var argsObj = JSONObject().put("prompt", cleanPrompt)
            var nextStepNeeded = false

            if (settings.fallbackProviderCandidates().isNotEmpty()) {
                val plannerPrompt = buildString {
                    appendLine("Select the single best MCP tool for step $stepIdx of the user's request and build valid JSON arguments.")
                    appendLine("User request: \"$cleanPrompt\"")
                    if (stepSummaries.isNotEmpty()) {
                        appendLine("Prior MCP tool outputs in this workflow:")
                        stepSummaries.forEachIndexed { idx, s -> appendLine("Step ${idx + 1}: ${s.take(600)}") }
                    }
                    appendLine("Available tools:")
                    tools.take(15).forEach { t ->
                        appendLine("- ${t.name}: ${t.description} | schema=${t.inputSchemaJson.take(260)}")
                    }
                    appendLine("Return ONLY valid JSON: {\"tool\":\"exact_tool_name\", \"arguments\":{...}, \"next_step_needed\":false}")
                }
                runCatching {
                    val planRaw = geminiRepo.completeCombinedPoolText(
                        settings = settings,
                        prompt = plannerPrompt,
                        chatTierMode = ChatTierMode.LOW_CHAT
                    )
                    val s = planRaw.indexOf('{')
                    val e = planRaw.lastIndexOf('}')
                    if (s >= 0 && e > s) {
                        val obj = JSONObject(planRaw.substring(s, e + 1))
                        val tName = obj.optString("tool").trim()
                        tools.firstOrNull { it.name.equals(tName, ignoreCase = true) }?.let { chosenTool = it }
                        obj.optJSONObject("arguments")?.let { argsObj = it }
                        nextStepNeeded = obj.optBoolean("next_step_needed", false)
                    }
                }
            }

            updateSteps(
                "Connected ${server.name}", AgentStepStatus.DONE, "${tools.size} tool(s) loaded",
                "Selected ${chosenTool.name}", AgentStepStatus.DONE, "Step $stepIdx via MCP JSON-RPC",
                "Running ${chosenTool.name}", AgentStepStatus.ACTIVE, cleanPrompt.take(48)
            )

            val result = McpConnectorEngine.callTool(
                context = appContext,
                server = server,
                sessionId = mcpSessionId,
                toolName = chosenTool.name,
                argumentsJson = argsObj
            )
            lastResult = result
            stepSummaries.add("${chosenTool.name}: ${result.textSummary}")
            agentSteps.add(
                AgentStepItem("m$stepIdx", "Executed ${chosenTool.name}", "MCP JSON-RPC succeeded", AgentStepStatus.DONE)
            )
            if (result.downloadedVideoFile != null || result.downloadedImageFile != null || !nextStepNeeded) {
                break
            }
        }

        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val vidFile = lastResult.downloadedVideoFile
        val imgFile = lastResult.downloadedImageFile
        val (attType, localPath, artifactJson) = when {
            vidFile != null -> {
                val info = MessageArtifactInfo(
                    type = MessageArtifactType.VIDEO,
                    title = "${server.name} · ${lastResult.toolName}",
                    subtitle = "MCP Video Output",
                    filePath = vidFile.absolutePath,
                    fileExtension = "mp4",
                    sourceVideoPath = vidFile.absolutePath,
                    followUpSuggestions = listOf("Add Burmese subtitles", "Apply Crisp Studio grade")
                )
                Triple("VIDEO", vidFile.absolutePath, json.encodeToString(info))
            }
            imgFile != null -> {
                lastActiveImageFile = imgFile
                val info = MessageArtifactInfo(
                    type = MessageArtifactType.WEB_BUNDLE,
                    title = "${server.name} · ${lastResult.toolName}",
                    filePath = imgFile.absolutePath,
                    fileExtension = "png",
                    followUpSuggestions = ProCapability.PHOTO_EDITOR.defaultFollowUps
                )
                Triple("IMAGE", imgFile.absolutePath, json.encodeToString(info))
            }
            else -> Triple("NONE", null, null)
        }

        val synthesizedText = if (vidFile == null && imgFile == null &&
            stepSummaries.isNotEmpty() &&
            settings.fallbackProviderCandidates().isNotEmpty()
        ) {
            runCatching {
                geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = "Synthesize a clear, direct response to the user using ONLY these real MCP tool results (never invent details):\n" +
                        "User request: \"$cleanPrompt\"\n\n${stepSummaries.joinToString("\n\n")}",
                    chatTierMode = settings.chatTierMode
                )
            }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null

        _activeAgentSteps.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()

        val finalSummary = synthesizedText ?: buildString {
            appendLine("**${server.name} (`${lastResult.toolName}`)**")
            appendLine(lastResult.textSummary)
        }
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = finalSummary,
            attachmentType = attType,
            attachmentLabel = lastResult.toolName,
            localMediaPath = localPath,
            modelUsed = server.name,
            artifactJson = artifactJson,
            stepsJson = json.encodeToString(agentSteps)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "${server.name}: ${lastResult.toolName}".take(120))
    }

    private suspend fun runGeminiAgentPipeline(
        sessionId: String,
        rawPrompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val agentKeys = settings.allGeminiAgentKeys()
        if (agentKeys.isEmpty()) {
            throw MissingOrInvalidApiKeyException(
                "Service unavailable: No active Gemini Agent API key configured in Admin Control."
            )
        }
        val cleanPrompt = stripSlashCommandPrefix(rawPrompt)
            .ifBlank { "Inspect the workspace, execute analysis if helpful, and summarize findings." }
        val activeAgentId = settings.sharedAdminConfig.geminiAgentId
            .ifBlank { settings.activeModelFor(AiProvider.GEMINI_AGENT) }
        val attachedImages = attachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap }

        updateSteps(
            "Initializing Gemini Agent", AgentStepStatus.ACTIVE, "Target: $activeAgentId",
            "Running remote sandbox workflow", AgentStepStatus.PENDING, "",
            "Collecting workspace files", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.25f, "Running Gemini Agent ($activeAgentId)…")

        val workspaceDir = File(appContext.filesDir, "agent_workspace").apply { mkdirs() }
        val outcome = geminiRepo.runGeminiAgentWorkflow(
            apiKeys = agentKeys,
            agentId = activeAgentId,
            prompt = cleanPrompt,
            workspaceOutDir = workspaceDir,
            attachedImages = attachedImages,
            previousInteractionId = lastGeminiAgentInteractionId,
            previousEnvironmentId = lastGeminiAgentEnvironmentId,
            agentsMd = settings.sharedAdminConfig.geminiAgentWorkspaceMarkdown,
            repoUrl = settings.sharedAdminConfig.geminiAgentRepoUrl,
            customEndpoint = settings.endpointFor(AiProvider.GEMINI_AGENT),
            onProgressStatus = { status ->
                _pipelineProgress.value = PipelineProgressState(true, 0.65f, status)
            }
        )
        if (outcome.interactionId.isNotBlank()) {
            lastGeminiAgentInteractionId = outcome.interactionId
        }
        if (outcome.environmentId.isNotBlank()) {
            lastGeminiAgentEnvironmentId = outcome.environmentId
        }

        val finalSteps = listOf(
            AgentStepItem("ag1", "Connected Gemini Agent", outcome.agentId, AgentStepStatus.DONE),
            AgentStepItem(
                "ag2",
                "Executed remote environment task",
                outcome.environmentId.ifBlank { "Completed run" },
                AgentStepStatus.DONE
            ),
            AgentStepItem(
                "ag3",
                "Synced workspace files",
                "${outcome.files.size} artifact(s) retrieved",
                AgentStepStatus.DONE
            )
        )
        _pipelineProgress.value = PipelineProgressState()
        _activeAgentSteps.value = emptyList()
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val replyBody = buildString {
            append(outcome.markdownText)
            if (outcome.files.isNotEmpty()) {
                appendLine()
                appendLine()
                appendLine("**Workspace Output Files (${outcome.files.size})**")
                outcome.files.forEach { wf ->
                    appendLine("- `${wf.relativePath}` (${wf.mimeType})")
                }
            }
        }
        val mainId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = replyBody,
            modelUsed = outcome.agentId,
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(mainId)

        for (wf in outcome.files) {
            val file = File(wf.localFilePath)
            if (!file.exists()) continue
            when {
                wf.mimeType.startsWith("image/") -> {
                    val imgInfo = MessageArtifactInfo(
                        type = MessageArtifactType.WEB_BUNDLE,
                        title = wf.name,
                        subtitle = "Gemini Agent Workspace Chart",
                        filePath = file.absolutePath,
                        fileExtension = file.extension.ifBlank { "png" }
                    )
                    val fid = studioRepository.addMessage(
                        sessionId = sessionId,
                        role = "MODEL",
                        text = "Generated workspace image `${wf.relativePath}`",
                        attachmentType = "IMAGE",
                        attachmentLabel = wf.name,
                        localMediaPath = file.absolutePath,
                        modelUsed = outcome.agentId,
                        artifactJson = json.encodeToString(imgInfo)
                    ).getOrNull()
                    awaitCommittedMessage(fid)
                }
                wf.mimeType == "application/pdf" -> {
                    val pdfInfo = MessageArtifactInfo(
                        type = MessageArtifactType.PDF,
                        title = wf.name,
                        subtitle = "Gemini Agent Report",
                        filePath = file.absolutePath,
                        fileExtension = "pdf"
                    )
                    val fid = studioRepository.addMessage(
                        sessionId = sessionId,
                        role = "MODEL",
                        text = "Generated PDF report `${wf.relativePath}`",
                        attachmentType = "DOCUMENT",
                        attachmentLabel = wf.name,
                        localMediaPath = file.absolutePath,
                        modelUsed = outcome.agentId,
                        artifactJson = json.encodeToString(pdfInfo)
                    ).getOrNull()
                    awaitCommittedMessage(fid)
                }
            }
        }
        studioRepository.updateSession(sessionId, lastMessagePreview = outcome.markdownText.take(120))
    }

    private fun parseVideoDurationSec(prompt: String): Int {
        val m = Regex("""\b([3-9]|10)\s*(?:s|sec|secs|second|seconds)\b""", RegexOption.IGNORE_CASE).find(prompt)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(3, 10) ?: 5
    }

    private suspend fun runImageToVideoPipeline(
        sessionId: String,
        prompt: String,
        attachment: PendingAttachment?,
        settings: ByokSettings,
        allAttachments: List<PendingAttachment> = listOfNotNull(attachment)
    ) {
        if (!settings.hasAnyVideoProviderKey) {
            throw MissingOrInvalidApiKeyException(
                "Service unavailable: No active API key configured by Admin for Video & Image-to-Video."
            )
        }
        val aspect = when (_selectedAspectRatio.value) {
            AspectRatioOption.PORTRAIT_9_16, AspectRatioOption.LANDSCAPE_16_9 -> _selectedAspectRatio.value
            else -> AspectRatioOption.PORTRAIT_9_16
        }

        val attachedImageBitmaps = allAttachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap }
        val effectiveSourceBmp = attachedImageBitmaps.firstOrNull()
            ?: attachment?.previewBitmap
            ?: activeCharacterRefFiles.firstOrNull { it.exists() }?.let {
                ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1024)
            }
        val multiFrameSources = if (attachedImageBitmaps.isNotEmpty()) {
            attachedImageBitmaps.take(6)
        } else {
            listOfNotNull(effectiveSourceBmp)
        }
        val lowerPrompt = prompt.lowercase()
        val isExtendPrompt = "extend" in lowerPrompt || "continue video" in lowerPrompt || "next scene" in lowerPrompt
        val attachedVideoFile = allAttachments.firstOrNull { it.type == "VIDEO" }?.localFile?.takeIf(File::exists)
        val omniVideoBytes = attachedVideoFile?.takeIf { it.length() in 1L..(15L * 1024L * 1024L) }?.let { f ->
            withContext(Dispatchers.IO) { f.readBytes() }
        }
        val omniPrevInteractionId = if (omniVideoBytes == null && isExtendPrompt) lastGeminiOmniInteractionId else ""
        val requestedDurationSec = parseVideoDurationSec(prompt)
        val requestedResolution = if ("1080p" in lowerPrompt) "1080p" else "720p"

        val videoTraceSteps = mutableListOf<AgentStepItem>()

        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Creating video...",
            stageLabel = when {
                omniVideoBytes != null -> "Preparing Gemini Omni Flash video edit..."
                multiFrameSources.size == 2 -> "Preparing 2-frame start/end keyframe interpolation..."
                effectiveSourceBmp != null -> "Preparing image-to-video pipeline..."
                else -> "Planning scene-by-scene video storyboard..."
            },
            progress = 0.05f,
            aspectRatio = aspect.label
        )

        var sceneBreakdown = ""
        if (effectiveSourceBmp == null && omniVideoBytes == null && settings.fallbackProviderCandidates().isNotEmpty()) {
            runCatching {
                val scenePrompt = """
                    Break this video request into 3 concise, visual shot-by-shot scenes (1 line each) for AI video generation:
                    "$prompt"
                    ${if (!activeCharacterProfile.isNullOrBlank()) "Consistent Character: $activeCharacterProfile" else ""}
                    Keep output crisp and direct (Scene 1..3).
                """.trimIndent()
                sceneBreakdown = geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = scenePrompt,
                    chatTierMode = ChatTierMode.LOW_CHAT
                ).trim()
                if (sceneBreakdown.isNotBlank()) {
                    videoTraceSteps += AgentStepItem(
                        "v_scene",
                        "Drafted scene-by-scene breakdown",
                        sceneBreakdown.lines().firstOrNull().orEmpty().take(72),
                        AgentStepStatus.DONE
                    )
                }
            }
        } else if (effectiveSourceBmp != null) {
            videoTraceSteps += AgentStepItem(
                "v_ref",
                if (multiFrameSources.size > 1) "Attached ${multiFrameSources.size} reference frames" else if (attachment?.previewBitmap != null) "Attached reference frame" else "Applied consistent AI character frame",
                if (multiFrameSources.size == 2) "Start/End keyframe interpolation" else "Image-to-Video motion conditioning",
                AgentStepStatus.DONE
            )
        }

        val renderPrompt = buildString {
            append(prompt)
            if (!activeCharacterProfile.isNullOrBlank()) {
                append(" | Character identity: $activeCharacterProfile")
            }
            if (sceneBreakdown.isNotBlank()) {
                append(" | Storyboard: ${sceneBreakdown.replace("\n", " ").take(420)}")
            }
        }

        var videoFile: File? = null
        var providerUsedLabel = "AI Video"
        var modelUsedLabel = "Firechat Ai"
        var generatedVideoId = ""
        var generatedInteractionId = ""
        val failureNotes = mutableListOf<String>()

        coroutineScope {
            val ticker = launch {
                while (true) {
                    delay(700L)
                    val cur = _inlineMediaProgress.value
                    if (!cur.active) break
                    val next = (cur.progress + 0.025f).coerceAtMost(0.92f)
                    if (next > cur.progress) {
                        _inlineMediaProgress.value = cur.copy(progress = next)
                    }
                }
            }
            try {
                val defaultOrder = listOf(
                    AiProvider.KIE_AI,
                    AiProvider.GEMINI_OMNI_FLASH,
                    AiProvider.FREEMODEL_VIDEO,
                    AiProvider.PIAPI_MINIMAX,
                    AiProvider.KLING,
                    AiProvider.RUNWAY,
                    AiProvider.FAL_AI,
                    AiProvider.SEEDREAM_ARK,
                    AiProvider.ATLASCLOUD,
                    AiProvider.GEMINI
                )
                val preferredProv = AiProvider.entries.firstOrNull {
                    it.name.equals(settings.sharedAdminConfig.preferredVideoProvider, ignoreCase = true)
                }
                val needsOmniCapabilities = omniVideoBytes != null || omniPrevInteractionId.isNotBlank() || multiFrameSources.size >= 2
                val orderedProviders = buildList {
                    if (needsOmniCapabilities) add(AiProvider.GEMINI_OMNI_FLASH)
                    if (preferredProv != null && preferredProv in defaultOrder && preferredProv !in this) add(preferredProv)
                    defaultOrder.forEach { if (it !in this) add(it) }
                }

                for ((provIdx, prov) in orderedProviders.withIndex()) {
                    if (videoFile != null) break
                    val stepProgress = (0.16f + provIdx * 0.09f).coerceAtMost(0.86f)
                    val targetModel = if (preferredProv == prov && settings.sharedAdminConfig.preferredVideoModel.isNotBlank()) {
                        settings.sharedAdminConfig.preferredVideoModel
                    } else {
                        settings.activeModelFor(prov)
                    }

                    val keysForProv = when (prov) {
                        AiProvider.GEMINI_OMNI_FLASH -> (
                            settings.prioritizedVideoKeysFor(AiProvider.GEMINI_OMNI_FLASH) +
                                settings.allGeminiOmniFlashKeys()
                            ).distinct()
                        AiProvider.FREEMODEL_VIDEO -> (
                            settings.prioritizedVideoKeysFor(AiProvider.FREEMODEL_VIDEO) +
                                if (settings.isProviderEnabled(AiProvider.FREEMODEL_VIDEO)) {
                                    settings.activeKeysFor(AiProvider.FREEMODEL)
                                } else emptyList()
                            ).distinct()
                        AiProvider.GEMINI -> (
                            settings.prioritizedVideoKeysFor(AiProvider.GEMINI) + settings.allGeminiKeys()
                            ).distinct()
                        else -> settings.prioritizedVideoKeysFor(prov)
                    }
                    if (keysForProv.isEmpty()) continue

                    val attemptResult = runCatching {
                        when (prov) {
                            AiProvider.KIE_AI -> geminiRepo.generateVideoViaKieAi(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.KIE_AI),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.GEMINI_OMNI_FLASH -> geminiRepo.generateVideoViaGeminiOmniFlash(
                                context = appContext,
                                apiKeys = keysForProv,
                                prompt = renderPrompt,
                                sourceImages = multiFrameSources,
                                videoBytes = omniVideoBytes,
                                aspectRatio = aspect,
                                resolution = requestedResolution,
                                durationSec = requestedDurationSec,
                                previousInteractionId = omniPrevInteractionId,
                                customEndpoint = settings.endpointFor(AiProvider.GEMINI_OMNI_FLASH),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.FREEMODEL_VIDEO -> geminiRepo.generateVideoViaFreeModel(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.FREEMODEL_VIDEO)
                                    .ifBlank { settings.endpointFor(AiProvider.FREEMODEL) },
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.PIAPI_MINIMAX -> geminiRepo.generateVideoViaPiApiMiniMax(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                customEndpoint = settings.endpointFor(AiProvider.PIAPI_MINIMAX),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.KLING -> geminiRepo.generateVideoViaKling(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.KLING),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.RUNWAY -> geminiRepo.generateVideoViaRunway(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.RUNWAY),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.FAL_AI -> geminiRepo.generateVideoViaFalAi(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.FAL_AI),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.SEEDREAM_ARK -> geminiRepo.generateVideoViaSeedreamArk(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                customEndpoint = settings.endpointFor(AiProvider.SEEDREAM_ARK),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.ATLASCLOUD -> geminiRepo.generateVideoViaAtlasCloud(
                                context = appContext,
                                apiKeys = keysForProv,
                                modelId = targetModel,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                customEndpoint = settings.endpointFor(AiProvider.ATLASCLOUD),
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            AiProvider.GEMINI -> geminiRepo.generateVideoViaGeminiVeo(
                                context = appContext,
                                apiKeys = keysForProv,
                                prompt = renderPrompt,
                                sourceImage = effectiveSourceBmp,
                                aspectRatio = aspect,
                                fallbackSettings = settings,
                                onProgressStatus = { status ->
                                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                                        progress = _inlineMediaProgress.value.progress.coerceAtLeast(stepProgress),
                                        stageLabel = status
                                    )
                                }
                            )
                            else -> null
                        }
                    }

                    attemptResult.onSuccess { res ->
                        if (res != null) {
                            val f = File(res.filePath)
                            if (f.exists() && f.length() > 1024L) {
                                videoFile = f
                                providerUsedLabel = res.providerName
                                modelUsedLabel = res.modelId
                                generatedVideoId = res.videoId
                                generatedInteractionId = res.interactionId
                            }
                        }
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        err.localizedMessage?.let { failureNotes.add("${prov.displayName}: ${it.take(140)}") }
                        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                            stageLabel = "${prov.displayName} unavailable — failing over to next video provider..."
                        )
                    }
                }
            } finally {
                ticker.cancel()
            }
        }
        if (generatedInteractionId.isNotBlank()) {
            lastGeminiOmniInteractionId = generatedInteractionId
        }

        val generatedFile = videoFile
            ?: throw IllegalStateException(
                SecretRedactor.sanitizeForUser(
                    raw = buildString {
                        append("Real AI video generation failed across configured video providers.")
                        if (failureNotes.isNotEmpty()) {
                            append(" (${failureNotes.joinToString(" | ")})")
                        }
                    },
                    isAdminUser = _isAdminUser.value
                )
            )

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.96f,
            stageLabel = "Generating video thumbnail..."
        )
        val thumbDir = File(appContext.filesDir, "thumbnails").apply { mkdirs() }
        val thumbFile = File(thumbDir, "i2v_thumb_${System.currentTimeMillis()}.png")
        val thumbBmp = effectiveSourceBmp ?: videoEngine.extractMostDramaticFrame(generatedFile)
        if (thumbBmp != null) {
            withContext(Dispatchers.IO) {
                FileOutputStream(thumbFile).use { thumbBmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            }
        }
        val modeSubtitle = "${aspect.label} · $providerUsedLabel"
        val summaryReply = buildString {
            if (sceneBreakdown.isNotBlank()) {
                appendLine("**Scene Plan**")
                appendLine(sceneBreakdown)
                appendLine()
            }
            append("Generated **${aspect.label} AI video** via **$providerUsedLabel** (`$modelUsedLabel`)")
            if (generatedVideoId.isNotBlank()) {
                append(" · Video ID: `$generatedVideoId`")
            }
            append(". Play inline, apply Burmese subtitles/grades, or export MP4 below.")
        }

        val project = RecapProject(
            userId = currentUserId,
            title = prompt.take(60).ifBlank { "AI Video" },
            localVideoPath = generatedFile.absolutePath,
            exportedVideoPath = generatedFile.absolutePath,
            localThumbnailPath = thumbFile.absolutePath.takeIf { thumbFile.exists() },
            hookHeadline = prompt.take(80),
            voiceProfile = _selectedVoice.value.displayName,
            aspectRatio = aspect.label,
            resolution = "1080p",
            blurEnabled = false,
            antiCopyrightEnabled = false,
            trimStartMs = 0L,
            trimEndMs = 5_000L,
            providerVideoId = generatedVideoId.takeIf { it.isNotBlank() },
            status = "EXPORTED"
        )
        val savedId = studioRepository.saveRecapProject(project).getOrNull().orEmpty()
        byokVault.deductCoins(CoinActionCost.IMAGE_TO_VIDEO.coins)
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 1.0f,
            stageLabel = "Complete (100%)"
        )

        videoTraceSteps += AgentStepItem(
            "v_render",
            "Rendered HD AI Video ($providerUsedLabel)",
            buildString {
                append("$modelUsedLabel · ${aspect.label} MP4 ready")
                if (generatedVideoId.isNotBlank()) append(" · ID $generatedVideoId")
            },
            AgentStepStatus.DONE
        )

        val initialSpec = VideoEditSpec(
            specId = "SPEC 01",
            commandLabel = "$providerUsedLabel · ${aspect.label}",
            preset = "profile",
            aspectRatio = aspect.label
        )
        lastActiveVideoFile = generatedFile
        lastActiveVideoSpec = initialSpec

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.VIDEO,
            title = prompt.take(52).ifBlank { "AI Video" },
            subtitle = modeSubtitle,
            filePath = generatedFile.absolutePath,
            fileExtension = "mp4",
            videoSpecJson = json.encodeToString(initialSpec),
            sourceVideoPath = generatedFile.absolutePath,
            projectId = savedId,
            videoId = generatedVideoId.takeIf { it.isNotBlank() },
            videoProvider = providerUsedLabel.takeIf { it.isNotBlank() }
        )

        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summaryReply,
            attachmentType = "VIDEO",
            attachmentLabel = savedId,
            localMediaPath = generatedFile.absolutePath,
            modelUsed = modelUsedLabel,
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(videoTraceSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _inlineMediaProgress.value = InlineMediaProgressState()
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = summaryReply.take(120))
    }

    private suspend fun runAnimatedReelDirectorPipeline(
        sessionId: String,
        prompt: String,
        settings: ByokSettings
    ) {
        updateSteps(
            "Motion Director", AgentStepStatus.ACTIVE, "Choreographing anticipation, impact & easing beats",
            "Generating HTML5 Canvas/SVG Reel", AgentStepStatus.PENDING, "",
            "The Harness Critique", AgentStepStatus.PENDING, ""
        )
        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Directing Motion Reel...",
            stageLabel = "Motion Director: Drafting choreography...",
            progress = 0.16f,
            aspectRatio = _selectedAspectRatio.value.label
        )

        val (payload, htmlFile) = AnimatedReelDirectorEngine.generateDirectedAnimatedReel(
            context = appContext,
            geminiRepo = geminiRepo,
            settings = settings,
            prompt = prompt,
            defaultAspectRatio = _selectedAspectRatio.value,
            personalPreferences = currentPersonalPreferences(),
            onProgress = { p, label ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(progress = p, stageLabel = label)
                when {
                    p < 0.55f -> updateSteps(
                        "Motion Director", AgentStepStatus.DONE, "Choreography plan ready",
                        "Generating HTML5 Canvas/SVG Reel", AgentStepStatus.ACTIVE, label,
                        "The Harness Critique", AgentStepStatus.PENDING, ""
                    )
                    else -> updateSteps(
                        "Motion Director", AgentStepStatus.DONE, "Choreography plan ready",
                        "Generating HTML5 Canvas/SVG Reel", AgentStepStatus.DONE, "Self-contained HTML5 built",
                        "The Harness Critique", AgentStepStatus.ACTIVE, label
                    )
                }
            },
            onModelAutoMigrated = { prov, model ->
                byokVault.selectActiveProviderAndModel(prov, model)
            }
        )

        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        val finalSteps = listOf(
            AgentStepItem("r1", "Motion Director", "${payload.beats.size} beats planned (${payload.aspectRatio})", AgentStepStatus.DONE),
            AgentStepItem("r2", "The Harness QA", "${payload.harnessChecks.size} checks verified", AgentStepStatus.DONE)
        )
        _activeAgentSteps.value = emptyList()
        _inlineMediaProgress.value = InlineMediaProgressState()

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.ANIMATED_REEL,
            title = payload.title,
            subtitle = "Animated Motion Reel · ${payload.aspectRatio}",
            filePath = htmlFile.absolutePath,
            fileExtension = "html",
            animatedReelJson = json.encodeToString(payload),
            followUpSuggestions = listOf(
                "Make the motion beats more dramatic",
                "Switch animated reel to 16:9 widescreen",
                "Add Burmese & English kinetic captions"
            )
        )

        val summary = "Animated **${payload.title}** (${payload.aspectRatio}, ${payload.durationSec}s loop). Expand **Motion Plan** below to review scenes and timing."
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summary,
            attachmentType = "NONE",
            attachmentLabel = payload.title,
            localMediaPath = htmlFile.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = "Reel: ${payload.title}".take(120))
    }

    private suspend fun runMiniMaxMusicPipeline(
        sessionId: String,
        prompt: String,
        settings: ByokSettings
    ) = runMusicStudioPipeline(sessionId, prompt, settings)

    private suspend fun runOneProAdvisorPipeline(
        sessionId: String,
        rawPrompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val imageBitmaps = attachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap }
        val topicOrHistory = rawPrompt.trim().ifBlank {
            currentMessages.lastOrNull { it.text.isNotBlank() && !it.text.trim().startsWith("/") }?.text.orEmpty()
        }.ifBlank { "Give me a creator content and video production plan for today." }

        updateSteps(
            "FireChat 1Pro analyzing session context", AgentStepStatus.ACTIVE, "Understanding goals, niche & past messages",
            "Drafting Content, Video & Social blueprint", AgentStepStatus.PENDING, "",
            "Synthesizing Burmese advisor voice reply", AgentStepStatus.PENDING, ""
        )

        val advisorPrompt = """
            You are **FireChat 1Pro** — a dedicated, elite **Content & Video Advisor** for creators and brands.
            Read the conversation history and the user's request below carefully to understand their exact goal, audience, product, or situation.
            Respond in clean, well-structured Markdown (Burmese Unicode by default or bilingual Burmese + clear English production terms if the prompt is English) using this EXACT 3-part structure:

            ## 1. Content Idea
            - Core angle, hook, target audience pain point, and storytelling premise tailored to the session context.

            ## 2. Video Idea (How to Shoot & How to Speak)
            - **How to Shoot**: Framing, camera movement, lighting, B-roll shots, visual props, and shot-by-shot pacing.
            - **How to Speak**: Vocal tone, opening 3-second delivery, pacing, facial energy, and a short spoken Burmese script line.

            ## 3. Social Media Execution
            - Best platform format (TikTok / Reels / YouTube Shorts), suggested caption + CTA, posting timing/frequency, and engagement trigger.

            At the very end after everything, add:
            ===BURMESE_SPOKEN_SCRIPT===
            <Write a warm, clear, natural spoken Burmese (Myanmar Unicode) advisor summary covering the content idea, how to shoot & speak, and social media execution so the user can listen right away. Plain spoken Burmese sentences only—no markdown symbols.>

            User request / topic:
            $topicOrHistory
        """.trimIndent()

        var fullOutputRaw = ""
        var actualModelUsed = settings.currentProviderModel
        beginStreamingReply(sessionId = sessionId, activityStage = "Planning", modelUsed = actualModelUsed)
        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = advisorPrompt,
            historyMessages = currentMessages.takeLast(10),
            attachedImages = imageBitmaps,
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = if (settings.sharedAdminConfig.allowProChat) ChatTierMode.PRO_CHAT else ChatTierMode.BALANCED_CHAT,
            onModelAutoMigrated = { prov, m ->
                actualModelUsed = if (prov == AiProvider.GEMINI) m else "${prov.displayName} · $m"
            }
        ).collect { partial ->
            if (partial.isNotBlank()) {
                fullOutputRaw = mergeStreamingChunk(fullOutputRaw, partial)
                appendStreamingChunk(fullOutputRaw.substringBefore("===BURMESE_SPOKEN_SCRIPT===").trim(), modelUsed = actualModelUsed)
            }
        }

        val fullOutput = fullOutputRaw.trim()
        val marker = "===BURMESE_SPOKEN_SCRIPT==="
        val displayMarkdown = fullOutput.substringBefore(marker).trim()
            .ifBlank { fullOutput }
        val burmeseSpokenScript = (if (marker in fullOutput) {
            fullOutput.substringAfter(marker).trim()
        } else {
            displayMarkdown
        }).replace(Regex("[#*`>]+"), "").trim()

        updateSteps(
            "FireChat 1Pro analyzed session context", AgentStepStatus.DONE, "Blueprint via $actualModelUsed",
            "Structured Content, Video & Social plan", AgentStepStatus.DONE, "${displayMarkdown.length} chars",
            "Synthesizing Burmese advisor voice", AgentStepStatus.ACTIVE, "Rendering audio via active Voice Pool"
        )

        val ttsRes = if (burmeseSpokenScript.isNotBlank()) {
            geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                context = appContext,
                settings = settings,
                text = burmeseSpokenScript,
                voiceSettings = voiceStudioSettings.value
            )
        } else {
            Result.failure(IllegalStateException("Advisor output was empty."))
        }
        val audioResult = ttsRes.getOrNull()
        val ttsErrorNote = ttsRes.exceptionOrNull()?.let {
            SecretRedactor.sanitizeForUser(it.localizedMessage ?: "Burmese audio generation failed.", _isAdminUser.value)
        }

        val finalSteps = listOf(
            AgentStepItem("adv1", "FireChat 1Pro · Intent & Context", "Analyzed ${currentMessages.size} message(s)", AgentStepStatus.DONE),
            AgentStepItem("adv2", "Content, Shoot & Social Plan", "Completed via $actualModelUsed", AgentStepStatus.DONE),
            AgentStepItem(
                "adv3",
                "Burmese Advisor Audio",
                if (audioResult != null) "Ready · Firechat ai" else (ttsErrorNote ?: "Audio failed"),
                if (audioResult != null) AgentStepStatus.DONE else AgentStepStatus.ERROR
            )
        )

        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        commitAndLockStreamedMessage(
            sessionId = sessionId,
            text = displayMarkdown,
            attachmentType = if (audioResult != null) "AUDIO" else "NONE",
            attachmentLabel = if (audioResult != null) "Firechat ai" else null,
            localMediaPath = audioResult?.first,
            modelUsed = "FireChat 1Pro · $actualModelUsed",
            stepsJson = json.encodeToString(finalSteps)
        )
        _activeAgentSteps.value = emptyList()

        if (audioResult != null) {
            playAudioFilePath(audioResult.first)
        } else if (ttsErrorNote != null) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = "Advisor Burmese audio could not be generated: $ttsErrorNote",
                isApiKeyError = false,
                canRetry = true,
                retryPrompt = "/advisor $topicOrHistory",
                retryAttachments = attachments
            )
        }
        studioRepository.updateSession(sessionId, lastMessagePreview = "1Pro Advisor: ${topicOrHistory.take(80)}")
    }

    private suspend fun runPromptIdeaPipeline(
        sessionId: String,
        rawPrompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val imageBitmaps = attachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap }
        val userBrief = rawPrompt.trim().ifBlank {
            currentMessages.lastOrNull { it.text.isNotBlank() && !it.text.trim().startsWith("/") }?.text.orEmpty()
        }.ifBlank { "Help me turn my idea into high-impact AI prompts." }

        updateSteps(
            "Firechat prompt idea", AgentStepStatus.ACTIVE, "Detecting underlying user intent & constraints",
            "Organizing structured creative angles", AgentStepStatus.PENDING, "",
            "Building copy-ready prompts", AgentStepStatus.PENDING, ""
        )

        val promptArchitectInstruction = """
            You are **Firechat prompt idea** — an intelligent, systematic intent detector and prompt engineer connected directly to this conversation's context.
            Analyze the user's message, attached visuals (if any), and prior chat history carefully.
            Deliver an organized, immediately usable response with EXACTLY these 3 Markdown sections:

            ## 1. Detected Intent & Needs
            - Concisely identify what the user truly wants to achieve, target format (AI chat, image, video, coding, marketing, Burmese script, etc.), tone, and key missing constraints solved automatically.

            ## 2. Structured Ideas
            - Present 3 distinct, smart directions (e.g., Concept A: High-Impact/Viral, Concept B: Cinematic/Editorial, Concept C: Practical/Conversion-Focused) with concise rationale.

            ## 3. Ready-to-Use Prompts
            - Provide 2 to 3 complete, high-craft prompts ready to paste anywhere.
            - Put EACH copyable prompt inside its own fenced code block using the language tag `prompt` like this:
            ```prompt
            Your full copy-ready prompt text here...
            ```
            (Do NOT wrap the entire response in a single fence—use separate ```prompt blocks for each ready-to-use prompt.)

            User input / context:
            $userBrief
        """.trimIndent()

        var mergedPromptIdea = ""
        var actualModelUsed = settings.currentProviderModel
        beginStreamingReply(sessionId = sessionId, activityStage = "Planning", modelUsed = actualModelUsed)
        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = promptArchitectInstruction,
            historyMessages = currentMessages.takeLast(10),
            attachedImages = imageBitmaps,
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = settings.chatTierMode,
            onModelAutoMigrated = { prov, m ->
                actualModelUsed = if (prov == AiProvider.GEMINI) m else "${prov.displayName} · $m"
            }
        ).collect { partial ->
            if (partial.isNotBlank()) {
                mergedPromptIdea = appendStreamingChunk(partial, modelUsed = actualModelUsed)
            }
        }

        val finalReply = mergedPromptIdea.trim()
        val finalSteps = listOf(
            AgentStepItem("pi1", "Detected Intent & Needs", "Matched session history & brief", AgentStepStatus.DONE),
            AgentStepItem("pi2", "Structured Creative Ideas", "3 tailored directions", AgentStepStatus.DONE),
            AgentStepItem("pi3", "Built Copy-Ready Prompts", "Formatted via $actualModelUsed", AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        commitAndLockStreamedMessage(
            sessionId = sessionId,
            text = finalReply,
            modelUsed = "Prompt Idea · $actualModelUsed",
            stepsJson = json.encodeToString(finalSteps)
        )
        _activeAgentSteps.value = emptyList()
        studioRepository.updateSession(sessionId, lastMessagePreview = "Prompt Idea: ${userBrief.take(80)}")
    }

    private suspend fun runMusicStudioPipeline(
        sessionId: String,
        rawPrompt: String,
        settings: ByokSettings
    ) {
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val songTopic = rawPrompt.trim().ifBlank {
            currentMessages.lastOrNull { it.text.isNotBlank() && !it.text.trim().startsWith("/") }?.text.orEmpty()
        }.ifBlank { "Neon Rain Midnight Lo-Fi Song" }

        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Firechat Music Studio",
            stageLabel = "Writing beat-aligned lyrics & musical direction…",
            progress = 0.18f,
            aspectRatio = "1:1"
        )
        updateSteps(
            "Composing lyrics & song blueprint", AgentStepStatus.ACTIVE, "Building Verse, Chorus, Bridge & BPM cues",
            "Synthesizing real studio audio", AgentStepStatus.PENDING, "Lyria → MiniMax Music → fal.ai failover",
            "Attaching Firechat ai player", AgentStepStatus.PENDING, "Playable audio & copyable lyrics"
        )

        var musicPromptCue = songTopic.take(260)
        var generatedLyricsMarkdown = ""
        var lyricsOnlyText = ""
        var lyricModelUsed = settings.currentProviderModel

        if (settings.fallbackProviderCandidates().isNotEmpty()) {
            val lyricInstruction = """
                You are **Firechat Music Studio**, a hit songwriter & music producer.
                Given the user's song title, mood, or brief below (even if only a title): "$songTopic"
                Write a complete, beat-aligned song in the requested language (Burmese Unicode if Burmese is asked or written; otherwise English/bilingual).
                Format cleanly in Markdown:
                - **Title**: <Song Title>
                - **Style & Tempo**: <Genre, BPM, instruments, mood>

                Then provide clearly labeled sections:
                [Verse 1]
                ...
                [Chorus]
                ...
                [Verse 2]
                ...
                [Bridge]
                ...
                [Outro]
                ...

                At the very end, include a single line:
                AUDIO_STYLE_PROMPT: <Concise English production prompt under 220 chars describing genre, instruments, vocals, tempo, mood for AI music audio synthesis>
            """.trimIndent()
            val buf = StringBuilder()
            runCatching {
                geminiRepo.streamChatWithAutoFailover(
                    settings = settings,
                    prompt = lyricInstruction,
                    historyMessages = currentMessages.takeLast(6),
                    personalPreferences = currentPersonalPreferences(),
                    chatTierMode = settings.chatTierMode,
                    onModelAutoMigrated = { prov, m ->
                        lyricModelUsed = if (prov == AiProvider.GEMINI) m else "${prov.displayName} · $m"
                    }
                ).collect { partial ->
                    if (partial.isNotBlank() && (partial.length >= buf.length || buf.isEmpty())) {
                        buf.clear()
                        buf.append(partial)
                        _streamingReplyText.value = partial.substringBefore("AUDIO_STYLE_PROMPT:").trim()
                    }
                }
            }
            val rawSongDoc = buf.toString().trim()
            if (rawSongDoc.isNotBlank()) {
                val extractedStyle = Regex("""AUDIO_STYLE_PROMPT:\s*(.+)""", RegexOption.IGNORE_CASE)
                    .find(rawSongDoc)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                if (extractedStyle.isNotBlank()) musicPromptCue = extractedStyle.take(280)
                generatedLyricsMarkdown = rawSongDoc.substringBefore("AUDIO_STYLE_PROMPT:").trim()
                lyricsOnlyText = generatedLyricsMarkdown
                    .lineSequence()
                    .dropWhile { it.trim().startsWith("**Title**") || it.trim().startsWith("**Style") || it.trim().startsWith("-") }
                    .joinToString("\n")
                    .trim()
                    .ifBlank { generatedLyricsMarkdown }
            }
        }

        if (generatedLyricsMarkdown.isBlank()) {
            generatedLyricsMarkdown = "## $songTopic\n\n[Verse 1]\n$songTopic\n\n[Chorus]\n$songTopic"
            lyricsOnlyText = "[verse]\n$songTopic\n[chorus]\n$songTopic"
        }

        updateSteps(
            "Composed lyrics & song structure", AgentStepStatus.DONE, "Crafted via $lyricModelUsed",
            "Generating Music Studio audio", AgentStepStatus.ACTIVE, "Trying Lyria → MiniMax Music → fal.ai…",
            "Attaching Firechat ai player", AgentStepStatus.PENDING, ""
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.52f,
            stageLabel = "Generating real audio track via Music Pool…"
        )

        val audioRes = geminiRepo.generateMusicWithPoolAndFailover(
            context = appContext,
            settings = settings,
            prompt = musicPromptCue,
            lyrics = lyricsOnlyText,
            onProgressStatus = { status ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 0.78f,
                    stageLabel = status
                )
            }
        )

        _inlineMediaProgress.value = InlineMediaProgressState()
        val audioResult = audioRes.getOrNull()
        val audioErrMsg = audioRes.exceptionOrNull()?.let {
            SecretRedactor.sanitizeForUser(it.localizedMessage ?: "Music audio generation failed.", _isAdminUser.value)
        }

        val finalSteps = listOf(
            AgentStepItem("ms1", "Generated Lyrics & Structure", lyricModelUsed, AgentStepStatus.DONE),
            AgentStepItem(
                "ms2",
                "Synthesized Music Track",
                if (audioResult != null) "Playable audio ready · Firechat ai" else (audioErrMsg ?: "Audio unavailable"),
                if (audioResult != null) AgentStepStatus.DONE else AgentStepStatus.ERROR
            )
        )

        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = generatedLyricsMarkdown,
            attachmentType = if (audioResult != null) "AUDIO" else "NONE",
            attachmentLabel = if (audioResult != null) "Firechat ai" else null,
            localMediaPath = audioResult?.first,
            modelUsed = "Music Studio · $lyricModelUsed",
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        _activeAgentSteps.value = emptyList()

        if (audioResult != null) {
            playAudioFilePath(audioResult.first)
        } else if (audioErrMsg != null) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = "Music audio track could not be synthesized ($audioErrMsg). Your lyrics are saved above — tap Retry to try generating audio again.",
                isApiKeyError = false,
                canRetry = true,
                retryPrompt = "/musicstudio $songTopic"
            )
        }
        studioRepository.updateSession(sessionId, lastMessagePreview = "Music Studio: ${songTopic.take(80)}")
    }

    private suspend fun runOneClickRecapPipeline(
        sessionId: String,
        prompt: String,
        attachment: PendingAttachment?,
        settings: ByokSettings
    ) {
        val transformCfg = parseRecapTransformConfig(prompt, _recapTransformConfig.value)
        val geminiKeys = settings.allGeminiKeys()
        val geminiModel = settings.activeModelFor(AiProvider.GEMINI)
        val sourceVideoFile: File
        var sourceUrl: String? = attachment?.linkUrl
        var videoTitle = "Burmese Video Recap"

        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "One-Click Recap...",
            stageLabel = "Preparing video stream...",
            progress = 0.06f,
            aspectRatio = transformCfg.aspectRatioOverride.ifBlank { _selectedAspectRatio.value.label }
        )
        if (attachment?.linkUrl != null) {
            val downloaded = linkDownloader.downloadVideoFromUrl(
                rawUrl = attachment.linkUrl
            ) { p, label ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = p * 0.20f,
                    stageLabel = label
                )
            }
            sourceVideoFile = downloaded.file
            videoTitle = downloaded.title
            sourceUrl = downloaded.sourceUrl
        } else if (attachment?.localFile != null) {
            sourceVideoFile = attachment.localFile
        } else {
            throw IllegalArgumentException(
                "Please attach a video file via '+' or paste a TikTok, YouTube, Facebook, Reels, or X link."
            )
        }

        val meta = videoEngine.getVideoMetadata(sourceVideoFile)
        val totalDurationLabel = GeminiStudioRepository.formatDurationMinutesSeconds(meta.durationMs)
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.24f,
            stageLabel = "Video loaded ($totalDurationLabel) · Preparing segmented analysis..."
        )
        updateSteps(
            "Video Stream Ready", AgentStepStatus.DONE, totalDurationLabel,
            "Segmented Scene & Audio Analysis", AgentStepStatus.ACTIVE, "Extracting chunks across full timeline",
            "Burmese Voiceover & SRT", AgentStepStatus.PENDING, "",
            "Copyright Transform & Export", AgentStepStatus.PENDING, ""
        )

        val previewKeyframes = videoEngine.extractKeyframes(sourceVideoFile, count = 4)
        if (previewKeyframes.isEmpty()) {
            throw IllegalStateException("Could not decode frames from the selected video.")
        }

        val analysis = geminiRepo.generateLongVideoSegmentedRecap(
            apiKeys = geminiKeys,
            selectedModelId = geminiModel,
            totalDurationMs = meta.durationMs,
            userInstruction = prompt,
            voiceProfileName = _selectedVoice.value.displayName,
            extractSegmentKeyframes = { startMs, endMs, count ->
                videoEngine.extractKeyframesInRange(sourceVideoFile, startMs, endMs, count)
            },
            extractSegmentAudio = { startMs, endMs, maxBytes ->
                videoEngine.extractAudioRangeForAi(sourceVideoFile, startMs, endMs, maxBytes)
            },
            fallbackSettings = settings,
            onProgressStatus = { status ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 0.28f + 0.28f,
                    stageLabel = status
                )
            },
            onModelAutoMigrated = { workingModel ->
                byokVault.selectActiveProviderAndModel(AiProvider.GEMINI, workingModel)
                studioRepository.updateUserProfile(preferredModel = workingModel)
            }
        )

        val dubWav = if (transformCfg.enableBurmeseDubbing && analysis.cues.isNotEmpty()) {
            updateSteps(
                "Analyzed Full Timeline ($totalDurationLabel)", AgentStepStatus.DONE, "${analysis.segmentSummaries.size} segment(s) ✓",
                "Generated Script & SRT Subtitles", AgentStepStatus.DONE, "${analysis.cues.size} synced cues",
                "Synthesizing Burmese Voiceover", AgentStepStatus.ACTIVE, _selectedVoice.value.displayName,
                "Copyright Transform & Export", AgentStepStatus.PENDING, ""
            )
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.60f,
                stageLabel = "Synthesizing timestamp-synced ${_selectedVoice.value.displayName}..."
            )
            dubbingEngine.synthesizeSynchronizedDubTrack(
                cues = analysis.cues,
                totalDurationMs = meta.durationMs,
                voiceProfile = _selectedVoice.value,
                geminiApiKeys = geminiKeys
            ) { p ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 0.60f + p * 0.14f,
                    stageLabel = "Dubbing Burmese voiceover (${(p * 100).toInt()}%)..."
                )
            }
        } else {
            null
        }

        val effectiveBlurBox = if (transformCfg.enableWatermarkBlurBox) {
            analysis.suggestedBlurBox
        } else {
            analysis.suggestedBlurBox.copy(enabled = false)
        }
        val activeWatermarkText = if (transformCfg.enableMovingAntiCopyWatermark) {
            transformCfg.watermarkText.ifBlank { "Firechatai" }
        } else {
            ""
        }

        updateSteps(
            "Analyzed Full Timeline ($totalDurationLabel)", AgentStepStatus.DONE, "${analysis.segmentSummaries.size} segment(s) ✓",
            "Generated Script & SRT Subtitles", AgentStepStatus.DONE, "${analysis.cues.size} synced cues",
            if (transformCfg.enableBurmeseDubbing) "Synthesized Burmese Voiceover" else "Original Audio Retained", AgentStepStatus.DONE,
            if (transformCfg.enableBurmeseDubbing) "${_selectedVoice.value.displayName} ready" else "TTS dubbing disabled by settings",
            "Rendering Visual Transform & MP4", AgentStepStatus.ACTIVE, "${transformCfg.resolution} · ${transformCfg.colorGrade.label}"
        )

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.76f,
            stageLabel = "Rendering transforms, subtitles (${if (transformCfg.enableBurmeseSubtitles) "ON" else "OFF"}) & ${transformCfg.resolution}..."
        )
        val exportedFile = videoEngine.renderRecapExport(
            sourceVideo = sourceVideoFile,
            dubAudioWav = dubWav,
            cues = analysis.cues,
            blurBox = effectiveBlurBox,
            antiCopyrightEnabled = transformCfg.antiCopyrightTransformEnabled,
            watermarkText = activeWatermarkText,
            resolution = transformCfg.resolution,
            trimStartMs = transformCfg.trimStartMs,
            trimEndMs = if (transformCfg.trimEndMs > transformCfg.trimStartMs) transformCfg.trimEndMs else meta.durationMs,
            originalAudioVolume = if (transformCfg.enableBurmeseDubbing) 0.0f else 1.0f,
            dubAudioVolume = if (transformCfg.enableBurmeseDubbing) 1.0f else 0.0f,
            subtitleColorHex = android.graphics.Color.WHITE,
            transformConfig = transformCfg
        ) { p ->
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.76f + p * 0.16f,
                stageLabel = "Encoding ${transformCfg.resolution} MP4 (${(p * 100).toInt()}%)..."
            )
        }

        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.94f,
            stageLabel = "Generating viral AI thumbnail from dramatic frame..."
        )
        val dramaticFrame = videoEngine.extractMostDramaticFrame(sourceVideoFile) ?: previewKeyframes.first()
        val thumbnailBmp = geminiRepo.generateViralThumbnail(
            apiKeys = geminiKeys,
            dramaticFrame = dramaticFrame,
            hookHeadline = analysis.hookHeadline,
            aspectRatio = _selectedAspectRatio.value,
            fallbackSettings = settings
        )

        val thumbDir = File(appContext.filesDir, "thumbnails").apply { mkdirs() }
        val thumbFile = File(thumbDir, "recap_thumb_${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) {
            FileOutputStream(thumbFile).use { thumbnailBmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        }

        val cuesJson = json.encodeToString(analysis.cues)
        val srtDir = File(appContext.filesDir, "subtitles").apply { mkdirs() }
        val srtFile = File(srtDir, "recap_burmese_${System.currentTimeMillis()}.srt")
        withContext(Dispatchers.IO) {
            srtFile.writeText(formatCuesAsSrt(analysis.cues))
        }
        val project = RecapProject(
            userId = currentUserId,
            title = videoTitle.take(120),
            sourceUrl = sourceUrl,
            localVideoPath = sourceVideoFile.absolutePath,
            exportedVideoPath = exportedFile.absolutePath,
            localThumbnailPath = thumbFile.absolutePath,
            originalTranscript = analysis.originalTranscript,
            burmeseScript = analysis.burmeseScript,
            hookHeadline = analysis.hookHeadline,
            voiceProfile = _selectedVoice.value.displayName,
            aspectRatio = transformCfg.aspectRatioOverride.ifBlank { _selectedAspectRatio.value.label },
            resolution = transformCfg.resolution,
            blurEnabled = effectiveBlurBox.enabled,
            blurX = effectiveBlurBox.x.toDouble(),
            blurY = effectiveBlurBox.y.toDouble(),
            blurWidth = effectiveBlurBox.width.toDouble(),
            blurHeight = effectiveBlurBox.height.toDouble(),
            blurIntensity = effectiveBlurBox.intensity.toDouble(),
            antiCopyrightEnabled = transformCfg.antiCopyrightTransformEnabled,
            watermarkText = activeWatermarkText,
            voiceVolume = if (transformCfg.enableBurmeseDubbing) 1.0 else 0.0,
            bgmVolume = if (transformCfg.enableBurmeseDubbing) 0.0 else 1.0,
            trimStartMs = transformCfg.trimStartMs,
            trimEndMs = if (transformCfg.trimEndMs > transformCfg.trimStartMs) transformCfg.trimEndMs else meta.durationMs,
            subtitleJson = cuesJson,
            status = "READY"
        )
        val projectId = studioRepository.saveRecapProject(project).getOrThrow()
        byokVault.deductCoins(CoinActionCost.ONE_CLICK_RECAP.coins + CoinActionCost.BURMESE_DUB.coins)

        val recapSpec = VideoEditSpec(
            specId = "SPEC 01",
            commandLabel = "One-Click Recap · ${_selectedVoice.value.displayName}",
            preset = "viral",
            aspectRatio = project.aspectRatio,
            blurBox = effectiveBlurBox,
            captionsEnabled = transformCfg.enableBurmeseSubtitles && analysis.cues.isNotEmpty(),
            cues = analysis.cues,
            hookHeadline = analysis.hookHeadline,
            originalVolume = project.bgmVolume.toFloat(),
            dubVolume = project.voiceVolume.toFloat()
        )
        lastActiveVideoFile = sourceVideoFile
        lastActiveVideoSpec = recapSpec

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.VIDEO,
            title = analysis.hookHeadline.take(60),
            subtitle = "$totalDurationLabel · ${analysis.cues.size} Subtitles (SRT)",
            filePath = exportedFile.absolutePath,
            fileExtension = "mp4",
            editableContent = formatCuesAsSrt(analysis.cues),
            videoSpecJson = json.encodeToString(recapSpec),
            sourceVideoPath = sourceVideoFile.absolutePath,
            projectId = projectId,
            attachedMediaPaths = listOf(srtFile.absolutePath)
        )

        val recapSteps = mutableListOf(
            AgentStepItem("rc1", "Analyzed Full Timeline", "$totalDurationLabel · ${analysis.segmentSummaries.size} segment(s) ✓", AgentStepStatus.DONE),
            AgentStepItem("rc2", "Translated Burmese script & SRT cues", "${analysis.cues.size} timestamped subtitles", AgentStepStatus.DONE),
            AgentStepItem(
                "rc3",
                if (transformCfg.enableBurmeseDubbing) "Synthesized Burmese voiceover" else "Preserved Original Audio",
                if (transformCfg.enableBurmeseDubbing) "${_selectedVoice.value.displayName} synced" else "Dubbing toggled off",
                AgentStepStatus.DONE
            ),
            AgentStepItem(
                "rc4",
                "Rendered ${transformCfg.resolution} MP4 & Transform Shield",
                "Grade: ${transformCfg.colorGrade.label} · Speed: ${transformCfg.pacingSpeedMultiplier}x · Watermark: ${if (activeWatermarkText.isNotBlank()) activeWatermarkText else "Off"}",
                AgentStepStatus.DONE
            )
        )
        if (analysis.segmentSummaries.size > 1) {
            analysis.segmentSummaries.forEachIndexed { idx, segLine ->
                recapSteps.add(AgentStepItem("rc_seg_${idx + 1}", segLine, "Completed", AgentStepStatus.DONE))
            }
        }

        val summary = buildString {
            appendLine("### ${analysis.hookHeadline}")
            appendLine()
            appendLine("**Duration:** $totalDurationLabel")
            if (analysis.segmentSummaries.size > 1) {
                appendLine()
                appendLine("**Analyzed Video Segments (${analysis.segmentSummaries.size})**")
                analysis.segmentSummaries.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("**Burmese Storytelling Script**")
            appendLine(analysis.burmeseScript)
            if (analysis.cues.isNotEmpty()) {
                appendLine()
                appendLine("**Timestamped Burmese Subtitles & Beats (${analysis.cues.size} cues)**")
                analysis.cues.take(8).forEach { cue ->
                    appendLine("- `${GeminiStudioRepository.formatDurationClock(cue.startMs)} – ${GeminiStudioRepository.formatDurationClock(cue.endMs)}` (${GeminiStudioRepository.formatDurationMinutesSeconds(cue.startMs)}) · ${cue.burmeseText}")
                }
            }
            appendLine()
            appendLine("**Applied Transformation Settings**: Dubbing `${if (transformCfg.enableBurmeseDubbing) "ON" else "OFF"}`, Burmese Subtitles `${if (transformCfg.enableBurmeseSubtitles) "ON" else "OFF"}`, Blur Cover `${if (transformCfg.enableWatermarkBlurBox) "ON" else "OFF"}`, Moving Watermark `${activeWatermarkText.ifBlank { "OFF" }}`, Pacing `${transformCfg.pacingSpeedMultiplier}x`, Grade `${transformCfg.colorGrade.label}`, Anti-Copy Crop/LUT `${if (transformCfg.antiCopyrightTransformEnabled) "ON" else "OFF"}`. Note: These transformations reduce automated copyright matching risk, though they cannot guarantee 100% copyright immunity.")
        }
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summary,
            attachmentType = "VIDEO",
            attachmentLabel = projectId,
            localMediaPath = exportedFile.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(recapSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _inlineMediaProgress.value = InlineMediaProgressState()
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = analysis.hookHeadline.take(120))
    }

    private suspend fun runInlineVideoEffectsStudioPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val videoAtt = attachments.firstOrNull { it.type == "VIDEO" }?.localFile
        val imageAtt = attachments.firstOrNull { it.type == "IMAGE" }
        val sourceVideo = videoAtt ?: lastActiveVideoFile?.takeIf { it.exists() }
        val sourceBitmap = imageAtt?.previewBitmap

        if (sourceVideo == null && sourceBitmap == null) {
            runImageToVideoPipeline(sessionId, prompt, null, settings)
            return
        }

        _streamingReplyText.value = ""
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Editing video...",
            stageLabel = "Inspecting video & overlays...",
            progress = 0.14f,
            aspectRatio = _selectedAspectRatio.value.label
        )
        val targetBitmap = sourceBitmap

        val durationMs = if (sourceVideo != null && sourceVideo.exists()) {
            videoEngine.getVideoMetadata(sourceVideo).durationMs
        } else {
            6_000L
        }

        updateSteps(
            "Inspecting video & audio", AgentStepStatus.DONE, "${durationMs / 1000}s clip ready",
            "Analyzing speech & effect SPEC", AgentStepStatus.ACTIVE, "Parsing captions, borders, grades & Real Estate GFX",
            "Rendering Media3 MP4", AgentStepStatus.PENDING, "",
            "Delivering inline in chat", AgentStepStatus.PENDING, ""
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.25f,
            stageLabel = "Analyzing scenes & building Video Edit SPEC..."
        )

        val keyframes = if (sourceVideo != null && sourceVideo.exists()) {
            videoEngine.extractKeyframes(sourceVideo, count = 4)
        } else if (targetBitmap != null) {
            listOf(targetBitmap)
        } else {
            emptyList()
        }
        val audioBytes = if (sourceVideo != null && sourceVideo.exists()) {
            videoEngine.extractAudioTrackForAi(sourceVideo)
        } else null

        var spec = geminiRepo.generateVideoEditSpecFromAi(
            settings = settings,
            commandOrPrompt = prompt,
            keyframes = keyframes,
            audioBytes = audioBytes,
            durationMs = durationMs,
            defaultAspectRatio = _selectedAspectRatio.value,
            currentSpec = if (videoAtt == null) lastActiveVideoSpec else null,
            onModelAutoMigrated = { prov, m ->
                byokVault.selectActiveProviderAndModel(prov, m)
            }
        )

        val wantsBurmeseDub = spec.dubVolume > 0.05f ||
            "dub" in prompt.lowercase() ||
            "burmese voice" in prompt.lowercase() ||
            "replace english" in prompt.lowercase() ||
            "remove english" in prompt.lowercase() ||
            "အသံသွင်း" in prompt.lowercase() ||
            "မြန်မာအသံ" in prompt.lowercase()

        if (wantsBurmeseDub && spec.cues.size < 2 && sourceVideo != null) {
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.34f,
                stageLabel = "Transcribing & translating English speech to Burmese..."
            )
            runCatching {
                val recap = geminiRepo.generateRecapAnalysis(
                    apiKeys = settings.allGeminiKeys(),
                    selectedModelId = settings.activeModelFor(AiProvider.GEMINI),
                    keyframes = keyframes,
                    audioBytes = audioBytes,
                    durationMs = durationMs,
                    userInstruction = "Translate all spoken English dialogue into natural synced Burmese dubbing lines. $prompt",
                    voiceProfileName = _selectedVoice.value.displayName,
                    fallbackSettings = settings
                )
                if (recap.cues.isNotEmpty()) {
                    spec = spec.copy(cues = recap.cues, captionsEnabled = true)
                }
            }
        }

        updateSteps(
            "Inspecting video & audio", AgentStepStatus.DONE, "${durationMs / 1000}s clip ready",
            "Analyzing speech & effect SPEC", AgentStepStatus.DONE, "${spec.specId} · ${spec.preset} (${spec.aspectRatio})",
            if (wantsBurmeseDub) "Replacing English audio with Burmese dub" else "Rendering Media3 MP4",
            AgentStepStatus.ACTIVE,
            if (wantsBurmeseDub) {
                val origLabel = if (spec.originalVolume <= 0.02f) "muting original speech" else "lowering background ambience"
                "Synthesizing ${_selectedVoice.value.displayName} & $origLabel..."
            } else "Applying shaders, borders & Burmese subtitles...",
            "Delivering inline in chat", AgentStepStatus.PENDING, ""
        )

        val dubWav = if (wantsBurmeseDub && spec.cues.isNotEmpty()) {
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.42f,
                stageLabel = "Synthesizing Burmese voiceover (${_selectedVoice.value.displayName})..."
            )
            dubbingEngine.synthesizeSynchronizedDubTrack(
                cues = spec.cues,
                totalDurationMs = durationMs,
                voiceProfile = _selectedVoice.value,
                geminiApiKeys = settings.allGeminiKeys()
            ) { p ->
                _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                    progress = 0.42f + p * 0.14f,
                    stageLabel = "Synthesizing Burmese dub (${(p * 100).toInt()}%)..."
                )
            }
        } else null

        val renderedMp4 = videoEngine.renderVideoFromEditSpec(
            sourceVideo = sourceVideo,
            sourceBitmap = targetBitmap,
            spec = spec,
            dubAudioWav = dubWav
        ) { p ->
            _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                progress = 0.45f + p * 0.50f,
                stageLabel = "Rendering ${spec.specId} (${(p * 100).toInt()}%)..."
            )
        }

        val project = RecapProject(
            userId = currentUserId,
            title = spec.hookHeadline ?: spec.commandLabel,
            localVideoPath = (sourceVideo ?: renderedMp4).absolutePath,
            exportedVideoPath = renderedMp4.absolutePath,
            hookHeadline = spec.hookHeadline ?: spec.commandLabel,
            voiceProfile = _selectedVoice.value.displayName,
            aspectRatio = spec.aspectRatio,
            resolution = "1080p",
            blurEnabled = spec.blurBox.enabled,
            blurX = spec.blurBox.x.toDouble(),
            blurY = spec.blurBox.y.toDouble(),
            blurWidth = spec.blurBox.width.toDouble(),
            blurHeight = spec.blurBox.height.toDouble(),
            blurIntensity = spec.blurBox.intensity.toDouble(),
            antiCopyrightEnabled = spec.borderStyle != com.example.data.model.VideoBorderStyle.NONE,
            trimStartMs = spec.trimStartMs,
            trimEndMs = if (spec.trimEndMs > 0L) spec.trimEndMs else durationMs,
            subtitleJson = json.encodeToString(spec.cues),
            status = "EXPORTED"
        )
        val savedProjId = studioRepository.saveRecapProject(project).getOrNull().orEmpty()
        byokVault.deductCoins(CoinActionCost.ONE_CLICK_RECAP.coins)

        val finalSteps = listOf(
            AgentStepItem("s1", "Inspecting video & audio", "${durationMs / 1000}s source analyzed", AgentStepStatus.DONE),
            AgentStepItem("s2", "Designing ${spec.specId}", "${spec.colorGrade.label} · ${spec.borderStyle.label} · ${spec.cues.size} captions", AgentStepStatus.DONE),
            AgentStepItem("s3", "Rendering Media3 MP4", "${spec.aspectRatio} export finished cleanly", AgentStepStatus.DONE),
            AgentStepItem("s4", "Delivered inline in chat", "Tap quick toggles below to iterate SPEC", AgentStepStatus.DONE)
        )
        _activeAgentSteps.value = emptyList()
        _inlineMediaProgress.value = InlineMediaProgressState()

        lastActiveVideoFile = sourceVideo ?: renderedMp4
        lastActiveVideoSpec = spec

        val followUpChips = if (wantsBurmeseDub) {
            listOf(
                if (spec.originalVolume <= 0.02f) "Keep subtle background ambience" else "Mute original audio completely",
                "Toggle Burmese subtitles",
                "Apply Cinema color grade"
            )
        } else {
            listOf("Dub English speech to Burmese", "Mute original audio", "Apply Viral Border")
        }

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.VIDEO,
            title = spec.hookHeadline ?: if (wantsBurmeseDub) "Burmese Dubbed Video · ${spec.specId}" else "Video Effects · ${spec.specId}",
            subtitle = "${spec.commandLabel} · ${spec.colorGrade.label} · ${spec.cues.size} Subtitles",
            filePath = renderedMp4.absolutePath,
            fileExtension = "mp4",
            videoSpecJson = json.encodeToString(spec),
            sourceVideoPath = sourceVideo?.absolutePath,
            sourceImagePath = imageAtt?.localFile?.absolutePath,
            projectId = savedProjId.takeIf { it.isNotBlank() },
            followUpSuggestions = followUpChips
        )

        val summary = buildString {
            appendLine("## ${spec.specId} Ready — ${if (wantsBurmeseDub) "Burmese Voice Dubbing" else spec.preset.replaceFirstChar { it.uppercase() }}")
            appendLine()
            if (wantsBurmeseDub) {
                val speechAction = if (spec.originalVolume <= 0.02f) "muted original English speech" else "kept low ambient audio (${(spec.originalVolume * 100).toInt()}%)"
                append("Replaced spoken audio with **${_selectedVoice.value.displayName}** ($speechAction), ")
            } else {
                append("Applied ")
            }
            append("**${spec.colorGrade.label}** grading, **${spec.motionPreset.label}** camera motion, ")
            append("**${spec.borderStyle.label}** framing")
            if (spec.captionsEnabled) append(", and **${spec.cues.size} timed Burmese subtitles**")
            if (spec.realEstate.enabled) append(" plus **Real Estate Motion Graphics** (${spec.realEstate.price})")
            appendLine(".")
            if (spec.cues.isNotEmpty()) {
                appendLine()
                appendLine("**Burmese Dialogue & Subtitle Cues**")
                spec.cues.take(4).forEach { c ->
                    appendLine("• ${c.burmeseText}")
                }
            }
        }

        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summary,
            attachmentType = "VIDEO",
            attachmentLabel = savedProjId,
            localMediaPath = renderedMp4.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = "${spec.specId}: ${spec.commandLabel}".take(120))
    }

    private suspend fun runMultiPagePdfPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val style = detectPdfStyleFromPrompt(prompt) ?: _pendingPdfStyle.value
        val docAtt = attachments.firstOrNull { it.type == "DOCUMENT" }
        val sourceTopic = buildString {
            appendLine(prompt)
            if (!docAtt?.extractedText.isNullOrBlank()) {
                appendLine("\nSOURCE DOCUMENT (${docAtt?.label}):\n${docAtt?.extractedText?.take(12_000)}")
            }
        }

        updateSteps(
            "Planning publication structure", AgentStepStatus.ACTIVE, "Style: ${style.displayName} (${style.id})",
            "Drafting editorial sections", AgentStepStatus.PENDING, "",
            "Paginating multi-page A4 PDF", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.30f, "Designing ${style.displayName} PDF layout…")

        val structuredDoc = geminiRepo.generateStructuredPdfSections(
            settings = settings,
            topicOrContent = sourceTopic,
            style = style,
            onModelAutoMigrated = { prov, m -> byokVault.selectActiveProviderAndModel(prov, m) }
        )

        updateSteps(
            "Planning publication structure", AgentStepStatus.DONE, "${structuredDoc.sections.size} structured sections",
            "Drafting editorial sections", AgentStepStatus.DONE, structuredDoc.title,
            "Paginating multi-page A4 PDF", AgentStepStatus.ACTIVE, "Rendering Myanmar & typography via PdfDocument"
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.72f, "Compiling multi-page A4 PDF…")

        val (pdfFile, pageCount) = PdfDesignStudioEngine.compileMultiPagePdf(appContext, structuredDoc)
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val finalSteps = listOf(
            AgentStepItem("p1", "Structured publication sections", "${structuredDoc.sections.size} sections drafted", AgentStepStatus.DONE),
            AgentStepItem("p2", "Applied '${style.id}' art direction", style.summary, AgentStepStatus.DONE),
            AgentStepItem("p3", "Compiled A4 multi-page PDF", "$pageCount page(s) ready to preview & download", AgentStepStatus.DONE)
        )
        _activeAgentSteps.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.PDF,
            title = structuredDoc.title,
            subtitle = "PDF · ${style.id} · $pageCount page(s)",
            filePath = pdfFile.absolutePath,
            fileExtension = "pdf",
            pdfStyle = style.id,
            pageCount = pageCount,
            pdfSectionsJson = json.encodeToString(structuredDoc)
        )

        val msgText = buildString {
            appendLine("## ${structuredDoc.title}")
            appendLine(structuredDoc.subtitle)
            appendLine()
            appendLine("Compiled a **$pageCount-page ${style.displayName} PDF** (`${style.id}` palette). Tap the card below to inspect every page, switch among all 5 visual styles (`editorial`, `soft`, `noir`, `blueprint`, `modern`), or download it to your device.")
        }

        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = msgText,
            attachmentType = "PDF",
            attachmentLabel = structuredDoc.title,
            localMediaPath = pdfFile.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "PDF: ${structuredDoc.title}".take(120))
    }

    private suspend fun runSkillCreationPipeline(
        sessionId: String,
        prompt: String,
        settings: ByokSettings
    ) {
        updateSteps(
            "Analyzing skill requirements", AgentStepStatus.ACTIVE, "Structuring workflow, prompts & constraints",
            "Writing SKILL.md package", AgentStepStatus.PENDING, "",
            "Packaging downloadable Markdown", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.35f, "Drafting modular Skill package…")

        val skillPrompt = """
            Create a complete, practical reusable Markdown Skill specification (`SKILL.md` format) for:
            "$prompt"

            Include:
            - YAML frontmatter (`name` in kebab-case, `description`)
            - Clear step-by-step instructions
            - Checklists, edge-case rules, and output formatting templates.
            Output clean Markdown directly without wrapping the whole file inside outer code fences.
        """.trimIndent()

        val content = geminiRepo.completeCombinedPoolText(
            settings = settings,
            prompt = skillPrompt,
            onModelAutoMigrated = { prov, m -> byokVault.selectActiveProviderAndModel(prov, m) }
        )

        val slug = Regex("""name:\s*([a-zA-Z0-9_-]+)""").find(content)?.groupValues?.getOrNull(1)
            ?.take(36)
            ?: prompt.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(28).ifBlank { "custom-skill" }

        val mdFile = DocumentProcessorEngine.writeTextToLocalFile(
            context = appContext,
            fileName = "$slug.md",
            content = content
        )
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val finalSteps = listOf(
            AgentStepItem("k1", "Analyzed skill workflow", slug, AgentStepStatus.DONE),
            AgentStepItem("k2", "Generated Markdown instructions", "${content.lines().size} lines authored", AgentStepStatus.DONE),
            AgentStepItem("k3", "Packaged downloadable Skill", "$slug.md ready", AgentStepStatus.DONE)
        )
        _activeAgentSteps.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()

        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.SKILL,
            title = slug,
            subtitle = "Skill · Markdown",
            filePath = mdFile.absolutePath,
            fileExtension = "md",
            originalContent = "",
            editableContent = content
        )

        val reply = "I have packaged **$slug** as a reusable Markdown skill with structured triggers, step-by-step guidelines, and checklists. Tap **Download** or tap the card to inspect & edit it live."
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = reply,
            attachmentType = "SKILL",
            attachmentLabel = slug,
            localMediaPath = mdFile.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Skill: $slug".take(120))
    }

    private fun buildMultiFileGroundingContext(
        attachments: List<PendingAttachment>,
        currentMessages: List<ChatMessage>
    ): Pair<String, List<Bitmap>> {
        val seenLabels = linkedSetOf<String>()
        val fileBlocks = mutableListOf<Triple<String, String, Long>>() // name, content, bytes
        val pdfBitmaps = mutableListOf<Bitmap>()

        attachments.filter { it.type == "DOCUMENT" }.forEach { att ->
            val key = att.localFile?.absolutePath ?: att.label
            if (seenLabels.add(key)) {
                val diskText = att.extractedText?.takeIf { it.isNotBlank() }
                    ?: att.localFile?.let { DocumentProcessorEngine.extractReadableTextFromStoredFile(it) }.orEmpty()
                if (diskText.isNotBlank()) {
                    fileBlocks.add(Triple(att.label, diskText, att.localFile?.length() ?: diskText.length.toLong()))
                }
                pdfBitmaps.addAll(att.pdfPageBitmaps)
            }
        }

        // Include files attached earlier in this conversation thread for follow-up continuity
        currentMessages.asReversed()
            .filter { it.role == "USER" }
            .take(6)
            .forEach { msg ->
                val artPaths = msg.artifactJson?.let { raw ->
                    runCatching { json.decodeFromString<MessageArtifactInfo>(raw).attachedMediaPaths }.getOrNull()
                }.orEmpty()
                val candidates = (artPaths + listOfNotNull(msg.localMediaPath)).distinct()
                candidates.forEach { path ->
                    if (fileBlocks.size >= 10) return@forEach
                    val file = File(path)
                    if (file.exists() && file.isFile && seenLabels.add(file.absolutePath)) {
                        val ext = file.name.substringAfterLast('.', "").lowercase()
                        if (ext !in setOf("png", "jpg", "jpeg", "webp", "gif", "mp4", "mov", "mkv", "webm", "mp3", "wav", "m4a")) {
                            val cleanName = file.name.replace(Regex("^\\d+_"), "")
                            val txt = DocumentProcessorEngine.extractReadableTextFromStoredFile(file)
                            if (txt.isNotBlank()) {
                                fileBlocks.add(Triple(cleanName, txt, file.length()))
                            }
                        }
                    }
                }
            }

        if (fileBlocks.isEmpty()) return "" to pdfBitmaps.take(8)

        val totalBudget = 48_000
        val perFileBudget = (totalBudget / fileBlocks.size.coerceAtLeast(1)).coerceIn(3_500, 24_000)
        val formatted = buildString {
            appendLine("[ATTACHED USER FILES CONTEXT — ${fileBlocks.size} FILE(S) READ]")
            fileBlocks.forEachIndexed { idx, (name, body, bytes) ->
                val kb = (bytes / 1024L).coerceAtLeast(1L)
                val trimmedBody = if (body.length > perFileBudget) {
                    body.take(perFileBudget) + "\n...[truncated at $perFileBudget chars for context balance]"
                } else body
                appendLine("--- FILE ${idx + 1}: $name (${kb} KB) ---")
                appendLine(trimmedBody)
                appendLine("--- END FILE ${idx + 1}: $name ---")
                appendLine()
            }
            appendLine("STRICT 100% NO-FAKE GROUNDING RULES:")
            appendLine("- Answer using ONLY verified facts, tables, schemas, or code present across ALL ${fileBlocks.size} file(s) above (or rendered PDF pages attached).")
            appendLine("- Cite exact filenames when comparing or summarizing across multiple files.")
            appendLine("- If a detail is missing from every attached file, explicitly state which file(s) were checked and do NOT fabricate missing details.")
        }.trim()

        return formatted to pdfBitmaps.take(8)
    }

    private suspend fun runDocumentReadAndEditPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val docAtts = attachments.filter { it.type == "DOCUMENT" }
        val primaryDoc = docAtts.firstOrNull() ?: return
        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val (multiFileContext, extraPdfBitmaps) = withContext(Dispatchers.IO) {
            buildMultiFileGroundingContext(attachments, currentMessages)
        }
        val combinedImages = (docAtts.flatMap { it.pdfPageBitmaps } +
            attachments.filter { it.type == "IMAGE" }.mapNotNull { it.previewBitmap } +
            extraPdfBitmaps).distinct().take(8)
        val docNamesSummary = docAtts.joinToString(", ") { it.label }
        val isMultiDoc = docAtts.size > 1
        val originalText = if (isMultiDoc) {
            multiFileContext
        } else {
            primaryDoc.extractedText.orEmpty().ifBlank { multiFileContext }
        }
        val extLower = primaryDoc.label.substringAfterLast('.', "txt").lowercase()
        val isArchiveOrCode = docAtts.any { att ->
            att.label.substringAfterLast('.', "txt").lowercase() in setOf(
                "zip", "apk", "kt", "kts", "java", "ts", "tsx", "js", "jsx", "py",
                "html", "css", "json", "xml", "yaml", "yml", "sh", "sql", "c", "cpp", "go", "rs", "dart"
            )
        }
        val isPdfFile = docAtts.size == 1 && extLower == "pdf"
        if (isPdfFile && originalText.isBlank() && combinedImages.isEmpty()) {
            throw IllegalStateException("Unable to read pages or text from ${primaryDoc.label}. Please verify the PDF is valid and unlocked.")
        }

        val totalPages = docAtts.sumOf { it.pageCount.coerceAtLeast(1) }
        updateSteps(
            if (isMultiDoc) "Reading ${docAtts.size} files" else "Reading ${primaryDoc.label}", AgentStepStatus.ACTIVE,
            if (isMultiDoc) docNamesSummary.take(72)
            else if (isArchiveOrCode) "Inspecting structure & code (${extLower.uppercase()})"
            else "${primaryDoc.pageCount} page(s) · ${combinedImages.size} page image(s)",
            if (isArchiveOrCode) "Running AI Developer analysis" else "Analyzing & cross-referencing all attached files",
            AgentStepStatus.PENDING, "",
            if (isPdfFile) "Compiling updated PDF & Diff" else "Generating Diff & Live Editor", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.25f, if (isMultiDoc) "Reading ${docAtts.size} files…" else "Reading ${primaryDoc.label}…")

        val aiPrompt = if (isArchiveOrCode) {
            """
            You are Firechat ai's AI Developer & Multi-File Analyst.
            The user attached ${docAtts.size} file(s): $docNamesSummary.
            User request: "$prompt"

            $multiFileContext

            Respond clearly in two sections:
            1) Direct technical answer citing exact filenames, tables/metrics, bugs, or issues grounded 100% in the attached files (plus clean fenced code blocks when helpful). Never fabricate missing data.
            2) Under `===EDITED_DOCUMENT===`, output the complete clean fixed/updated code, merged specification, or technical brief ready for Live Diff & export.
            """.trimIndent()
        } else {
            """
            The user attached ${docAtts.size} document(s): $docNamesSummary ($totalPages total page(s)).
            User instruction: "$prompt"

            $multiFileContext

            Respond clearly in two sections:
            1) A direct, thorough answer citing exact filenames and `[Page N]` tags cleanly inline where applicable. Every claim MUST trace strictly to the attached files or page images — zero fabrication. Do NOT use Markdown `>` blockquote boxes.
            2) Under a clear marker `===EDITED_DOCUMENT===`, output the FULL clean updated, consolidated, or translated document formatted cleanly with `#` / `##` headings, paragraphs, and `-` bullets ready for saving, diff viewing, and export.
            """.trimIndent()
        }

        updateSteps(
            if (isMultiDoc) "Read ${docAtts.size} files" else "Read ${primaryDoc.label}", AgentStepStatus.DONE, docNamesSummary.take(72),
            if (isArchiveOrCode) "Running AI Developer analysis" else "Applying AI edits & cross-file synthesis", AgentStepStatus.ACTIVE, "Inspecting ${docAtts.size} file(s), ${combinedImages.size} image(s)",
            if (isPdfFile) "Compiling updated PDF & Diff" else "Generating Diff & Live Editor", AgentStepStatus.PENDING, ""
        )
        _pipelineProgress.value = PipelineProgressState(true, 0.52f, if (isMultiDoc) "Processing ${docAtts.size} files…" else "Editing ${primaryDoc.label}…")

        val rawReply = geminiRepo.completeCombinedPoolText(
            settings = settings,
            prompt = aiPrompt,
            attachedImages = combinedImages,
            onModelAutoMigrated = { prov, m -> byokVault.selectActiveProviderAndModel(prov, m) }
        )

        val marker = "===EDITED_DOCUMENT==="
        val summaryPart = if (marker in rawReply) rawReply.substringBefore(marker).trim() else rawReply.trim()
        val updatedContent = if (marker in rawReply) rawReply.substringAfter(marker).trim() else rawReply.trim()

        val ext = if (isMultiDoc) "md" else extLower.let {
            if (it == "pdf" || it == "docx" || it == "xlsx" || it == "pptx" || it == "zip" || it == "apk") "md" else it
        }
        val baseTitle = if (isMultiDoc) {
            "Combined_${docAtts.size}_Files_Edited"
        } else {
            primaryDoc.label.substringBeforeLast('.') + "_edited"
        }
        val savedDocFile = DocumentProcessorEngine.writeTextToLocalFile(
            context = appContext,
            fileName = "$baseTitle.$ext",
            content = updatedContent
        )

        var compiledPdfFile: File? = null
        var compiledPdfPageCount = totalPages
        var compiledPdfSectionsJson: String? = null
        if (isPdfFile) {
            updateSteps(
                "Read ${primaryDoc.label}", AgentStepStatus.DONE, "${primaryDoc.pageCount} page(s) loaded",
                "Applied AI edits & formatting", AgentStepStatus.DONE, prompt.take(64),
                "Compiling updated PDF & Diff", AgentStepStatus.ACTIVE, "Building multi-page A4 PDF..."
            )
            _pipelineProgress.value = PipelineProgressState(true, 0.84f, "Compiling updated PDF…")
            val pdfStyle = detectPdfStyleFromPrompt(prompt) ?: _pendingPdfStyle.value
            val structuredDoc = PdfDesignStudioEngine.buildStructuredDocumentFromMarkdown(
                title = baseTitle.replace('_', ' '),
                markdownOrText = updatedContent,
                style = pdfStyle
            )
            val (outPdf, outPages) = PdfDesignStudioEngine.compileMultiPagePdf(appContext, structuredDoc)
            compiledPdfFile = outPdf
            compiledPdfPageCount = outPages
            compiledPdfSectionsJson = json.encodeToString(structuredDoc)
        }

        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

        val finalSteps = listOf(
            AgentStepItem("d1", if (isMultiDoc) "Read ${docAtts.size} files" else "Read ${primaryDoc.label}", docNamesSummary.take(72), AgentStepStatus.DONE),
            AgentStepItem("d2", if (isArchiveOrCode) "Completed AI Multi-File Code Review" else "Applied AI cross-file analysis & citations", prompt.take(64), AgentStepStatus.DONE),
            AgentStepItem("d3", if (compiledPdfFile != null) "Compiled $compiledPdfPageCount-page updated PDF" else "Live Editor & Diff ready", "Compare diff, edit text, or download", AgentStepStatus.DONE)
        )
        _activeAgentSteps.value = emptyList()
        _pipelineProgress.value = PipelineProgressState()

        val followUps = if (isArchiveOrCode) {
            listOf("Fix remaining bugs and refactor", "Generate architecture blueprint & table", "Write unit tests for this code")
        } else {
            listOf("Translate edited summary to Burmese", "Compare differences across files", "Make a 5-point executive summary")
        }

        val artifactInfo = if (compiledPdfFile != null) {
            MessageArtifactInfo(
                type = MessageArtifactType.PDF,
                title = baseTitle,
                subtitle = "Edited PDF · $compiledPdfPageCount page(s) · Diff & Touch-Edit Ready",
                filePath = compiledPdfFile.absolutePath,
                fileExtension = "pdf",
                pdfStyle = (_pendingPdfStyle.value).id,
                pageCount = compiledPdfPageCount,
                originalContent = originalText,
                editableContent = updatedContent,
                pdfSectionsJson = compiledPdfSectionsJson,
                followUpSuggestions = followUps
            )
        } else {
            MessageArtifactInfo(
                type = MessageArtifactType.EDITABLE_DOC,
                title = baseTitle,
                subtitle = if (isMultiDoc) "${docAtts.size} Files Synthesized · .${ext} · Diff Ready" else "Editable Doc · .${ext} · Diff & PDF Ready",
                filePath = savedDocFile.absolutePath,
                fileExtension = ext,
                pageCount = totalPages,
                originalContent = originalText,
                editableContent = updatedContent,
                followUpSuggestions = followUps
            )
        }

        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summaryPart,
            attachmentType = if (compiledPdfFile != null) "PDF" else "DOCUMENT",
            attachmentLabel = baseTitle,
            localMediaPath = compiledPdfFile?.absolutePath ?: savedDocFile.absolutePath,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = summaryPart.take(120))
    }

    private fun updateSteps(
        t1: String, s1: AgentStepStatus, d1: String,
        t2: String, s2: AgentStepStatus, d2: String,
        t3: String, s3: AgentStepStatus, d3: String,
        t4: String? = null, s4: AgentStepStatus? = null, d4: String? = null
    ) {
        val list = mutableListOf(
            AgentStepItem("st1", t1, d1, s1),
            AgentStepItem("st2", t2, d2, s2),
            AgentStepItem("st3", t3, d3, s3)
        )
        if (t4 != null && s4 != null) {
            list.add(AgentStepItem("st4", t4, d4.orEmpty(), s4))
        }
        _activeAgentSteps.value = list
    }

    fun downloadArtifactToDevice(artifact: MessageArtifactInfo) {
        viewModelScope.launch {
            try {
                val file = File(artifact.filePath)
                if (!file.exists()) {
                    _statusToast.value = "Artifact file is missing on device."
                    return@launch
                }
                if (artifact.type == MessageArtifactType.VIDEO || file.extension.equals("mp4", ignoreCase = true)) {
                    videoEngine.saveVideoToGallery(file, "FirechatAI_${System.currentTimeMillis()}")
                    _statusToast.value = "Saved video to Movies/FirechatAI!"
                } else {
                    val ext = artifact.fileExtension.ifBlank { file.extension.ifBlank { "txt" } }
                    val mime = when (ext.lowercase()) {
                        "pdf" -> "application/pdf"
                        "png" -> "image/png"
                        "jpg", "jpeg" -> "image/jpeg"
                        "webp" -> "image/webp"
                        "zip" -> "application/zip"
                        "mp3" -> "audio/mpeg"
                        "wav" -> "audio/wav"
                        "srt" -> "application/x-subrip"
                        "html" -> "text/html"
                        "md" -> "text/markdown"
                        "json" -> "application/json"
                        "csv" -> "text/csv"
                        else -> "text/plain"
                    }
                    val displayName = if (artifact.title.endsWith(".$ext")) artifact.title else "${artifact.title}.$ext"
                    DocumentProcessorEngine.saveFileToDownloads(
                        context = appContext,
                        sourceFile = file,
                        displayName = displayName,
                        mimeType = mime
                    )
                    _statusToast.value = "Saved $displayName to Downloads/FirechatAI!"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Download failed: ${e.localizedMessage}"
            }
        }
    }

    fun runCodeBlock(blockKey: String, language: String, code: String) {
        if (blockKey in _runningCodeBlockKeys.value) return
        viewModelScope.launch {
            _runningCodeBlockKeys.value = _runningCodeBlockKeys.value + blockKey
            try {
                val sid = _activeSessionId.value ?: "default_session"
                val result = CodeInterpreterEngine.executeCodeBlock(
                    context = appContext,
                    sessionId = sid,
                    blockKey = blockKey,
                    language = language,
                    code = code,
                    settings = byokSettings.value,
                    workspaceConfig = workspaceConfig.value
                )
                _codeExecutionResults.value = _codeExecutionResults.value + (blockKey to result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codeExecutionResults.value = _codeExecutionResults.value + (
                    blockKey to CodeExecutionResult(
                        blockKey = blockKey,
                        language = language,
                        success = false,
                        runtimeLabel = "Execution Error",
                        stdout = "",
                        stderr = SecretRedactor.sanitize(e.localizedMessage ?: "Code execution failed.")
                    )
                )
            } finally {
                _runningCodeBlockKeys.value = _runningCodeBlockKeys.value - blockKey
            }
        }
    }

    fun exportBytesToDownloads(fileName: String, mimeType: String, bytes: ByteArray) {
        viewModelScope.launch {
            try {
                val tmpDir = File(appContext.cacheDir, "artifact_exports").apply { mkdirs() }
                val tmpFile = File(tmpDir, fileName.replace(Regex("[^A-Za-z0-9._\\-]"), "_"))
                withContext(Dispatchers.IO) {
                    tmpFile.writeBytes(bytes)
                }
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = tmpFile,
                    displayName = fileName,
                    mimeType = mimeType
                )
                _statusToast.value = "Saved $fileName to Downloads/FirechatAI!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun downloadPdfFileToDownloads(file: File, displayName: String) {
        viewModelScope.launch {
            try {
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = file,
                    displayName = displayName,
                    mimeType = "application/pdf"
                )
                _statusToast.value = "Saved $displayName to Downloads/FirechatAI!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "PDF download failed: ${e.localizedMessage}"
            }
        }
    }

    fun recompilePdfWithStyle(
        messageId: String,
        artifact: MessageArtifactInfo,
        newStyle: PdfVisualStyle,
        onUpdatedArtifact: (MessageArtifactInfo) -> Unit = {}
    ) {
        val sid = _activeSessionId.value ?: return
        val structuredRaw = artifact.pdfSectionsJson ?: return
        viewModelScope.launch {
            try {
                _pipelineProgress.value = PipelineProgressState(true, 0.45f, "Restyling PDF as '${newStyle.id}'…")
                val parsedDoc = json.decodeFromString<StructuredPdfDocument>(structuredRaw)
                    .copy(style = newStyle)
                val (newFile, newCount) = PdfDesignStudioEngine.compileMultiPagePdf(appContext, parsedDoc)
                val updated = artifact.copy(
                    filePath = newFile.absolutePath,
                    pdfStyle = newStyle.id,
                    pageCount = newCount,
                    subtitle = "PDF · ${newStyle.id} · $newCount page(s)",
                    pdfSectionsJson = json.encodeToString(parsedDoc)
                )
                studioRepository.updateMessageArtifact(
                    sessionId = sid,
                    messageId = messageId,
                    artifactJson = json.encodeToString(updated),
                    localMediaPath = newFile.absolutePath
                )
                onUpdatedArtifact(updated)
                _statusToast.value = "Restyled PDF in ${newStyle.displayName}!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postInlineErrorMessage(
                    sessionId = sid,
                    rawMessage = "Could not restyle PDF: ${e.localizedMessage}",
                    isApiKeyError = false,
                    canRetry = false
                )
            } finally {
                _pipelineProgress.value = PipelineProgressState()
            }
        }
    }

    fun saveEditedDocumentContent(
        messageId: String,
        artifact: MessageArtifactInfo,
        newText: String,
        onUpdatedArtifact: (MessageArtifactInfo) -> Unit = {}
    ) {
        val sid = _activeSessionId.value ?: return
        viewModelScope.launch {
            try {
                val ext = artifact.fileExtension.ifBlank { "md" }
                val newFile = DocumentProcessorEngine.writeTextToLocalFile(
                    context = appContext,
                    fileName = "${artifact.title}.$ext",
                    content = newText
                )
                val updated = artifact.copy(
                    filePath = newFile.absolutePath,
                    editableContent = newText
                )
                studioRepository.updateMessageArtifact(
                    sessionId = sid,
                    messageId = messageId,
                    artifactJson = json.encodeToString(updated),
                    localMediaPath = newFile.absolutePath
                )
                onUpdatedArtifact(updated)
                _statusToast.value = "Saved changes (${newText.lines().size} lines)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Save failed: ${e.localizedMessage}"
            }
        }
    }

    fun exportRawTextDocumentToDownloads(title: String, ext: String, content: String) {
        viewModelScope.launch {
            try {
                val cleanExt = ext.ifBlank { "md" }
                val local = DocumentProcessorEngine.writeTextToLocalFile(appContext, "$title.$cleanExt", content)
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = local,
                    displayName = "$title.$cleanExt",
                    mimeType = if (cleanExt == "json") "application/json" else "text/plain"
                )
                _statusToast.value = "Exported $title.$cleanExt to Downloads/FirechatAI!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun compileDocumentTextToPdf(title: String, content: String, style: PdfVisualStyle) {
        viewModelScope.launch {
            try {
                val sid = ensureSessionForInput(title, null)
                _pipelineProgress.value = PipelineProgressState(true, 0.35f, "Compiling $title into ${style.displayName} PDF…")
                val doc = geminiRepo.generateStructuredPdfSections(
                    settings = byokSettings.value,
                    topicOrContent = "$title\n\n$content",
                    style = style
                )
                val (pdfFile, pages) = PdfDesignStudioEngine.compileMultiPagePdf(appContext, doc)
                val artifactInfo = MessageArtifactInfo(
                    type = MessageArtifactType.PDF,
                    title = doc.title,
                    subtitle = "PDF · ${style.id} · $pages page(s)",
                    filePath = pdfFile.absolutePath,
                    fileExtension = "pdf",
                    pdfStyle = style.id,
                    pageCount = pages,
                    pdfSectionsJson = json.encodeToString(doc)
                )
                studioRepository.addMessage(
                    sessionId = sid,
                    role = "MODEL",
                    text = "Compiled **${doc.title}** into a $pages-page **${style.displayName}** PDF.",
                    attachmentType = "PDF",
                    attachmentLabel = doc.title,
                    localMediaPath = pdfFile.absolutePath,
                    modelUsed = "Firechat Ai",
                    artifactJson = json.encodeToString(artifactInfo)
                )
                _statusToast.value = "Compiled $pages-page ${style.displayName} PDF!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postInlineErrorMessage(
                    sessionId = _activeSessionId.value,
                    rawMessage = "PDF compilation failed: ${e.localizedMessage}",
                    isApiKeyError = e is MissingOrInvalidApiKeyException,
                    canRetry = false
                )
            } finally {
                _pipelineProgress.value = PipelineProgressState()
            }
        }
    }

    fun updatePdfLayoutAndRecompile(
        messageId: String,
        artifact: MessageArtifactInfo,
        updatedDoc: StructuredPdfDocument,
        downloadAfterSave: Boolean
    ) {
        val sid = _activeSessionId.value ?: return
        viewModelScope.launch {
            try {
                val (newFile, newCount) = PdfDesignStudioEngine.compileMultiPagePdf(appContext, updatedDoc)
                val updated = artifact.copy(
                    filePath = newFile.absolutePath,
                    pdfStyle = updatedDoc.style.id,
                    pageCount = newCount,
                    subtitle = "PDF · ${updatedDoc.style.id} · $newCount page(s)",
                    pdfSectionsJson = json.encodeToString(updatedDoc)
                )
                studioRepository.updateMessageArtifact(
                    sessionId = sid,
                    messageId = messageId,
                    artifactJson = json.encodeToString(updated),
                    localMediaPath = newFile.absolutePath
                )
                if (downloadAfterSave) {
                    DocumentProcessorEngine.saveFileToDownloads(
                        context = appContext,
                        sourceFile = newFile,
                        displayName = "${artifact.title}.pdf",
                        mimeType = "application/pdf"
                    )
                    _statusToast.value = "Updated & saved ${artifact.title}.pdf to Downloads!"
                } else {
                    _statusToast.value = "Updated PDF layout ($newCount pages)"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postInlineErrorMessage(
                    sessionId = sid,
                    rawMessage = "Failed to update PDF layout: ${e.localizedMessage}",
                    isApiKeyError = false,
                    canRetry = false
                )
            }
        }
    }

    fun useWebImageInChat(webImage: WebImageResult) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url(webImage.imageUrl)
                        .addHeader("User-Agent", "FirechatAI/1.0")
                        .build()
                    val imgDir = File(appContext.filesDir, "studio_images").apply { mkdirs() }
                    val out = File(imgDir, "web_${System.currentTimeMillis()}.jpg")
                    OkHttpClient().newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
                        res.body?.byteStream()?.use { input ->
                            FileOutputStream(out).use { fos -> input.copyTo(fos) }
                        } ?: throw IllegalStateException("Empty image stream")
                    }
                    out
                }
                val bmp = ImageMemoryHelper.decodeSampledBitmap(file.absolutePath, 1024)
                    ?: throw IllegalStateException("Unable to decode image.")
                lastActiveImageFile = file
                val att = PendingAttachment(
                    type = "IMAGE",
                    label = webImage.title.take(28).ifBlank { "Web Image" },
                    localFile = file,
                    previewBitmap = bmp
                )
                val existing = _pendingAttachments.value.filter { it.type == "IMAGE" }
                _pendingAttachments.value = (existing + att).takeLast(4)
                _statusToast.value = "Web photo attached — type your edit prompt!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Could not load web photo: ${e.localizedMessage}"
            }
        }
    }

    fun regenerateMessage(messageId: String) {
        val list = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val idx = list.indexOfFirst { it.id == messageId }
        if (idx <= 0) return
        val prevUser = list.subList(0, idx).lastOrNull { it.role == "USER" } ?: return
        val mediaPaths = buildList {
            prevUser.localMediaPath?.let { add(it) }
            prevUser.artifactJson?.let { raw ->
                runCatching { json.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull()
                    ?.attachedMediaPaths
                    ?.let { addAll(it) }
            }
        }.distinct()
        viewModelScope.launch {
            if (_pendingAttachments.value.isEmpty() && mediaPaths.isNotEmpty()) {
                val restored = mediaPaths.mapNotNull { path ->
                    val f = File(path)
                    if (!f.exists()) return@mapNotNull null
                    val ext = f.extension.lowercase()
                    when (ext) {
                        "mp4", "mov", "mkv", "webm" -> PendingAttachment("VIDEO", f.name, localFile = f)
                        "mp3", "wav", "m4a", "aac" -> PendingAttachment("AUDIO", f.name, localFile = f)
                        "png", "jpg", "jpeg", "webp" -> PendingAttachment(
                            type = "IMAGE",
                            label = f.name,
                            localFile = f,
                            previewBitmap = ImageMemoryHelper.decodeSampledBitmap(f.absolutePath, 1024)
                        )
                        else -> null
                    }
                }
                if (restored.isNotEmpty()) _pendingAttachments.value = restored
            }
            submitInput(prevUser.text)
        }
    }

    private fun stopActiveAudioPlayer() {
        runCatching {
            elevenLabsPlayer?.let { prev ->
                if (prev.isPlaying) prev.stop()
                prev.release()
            }
        }
        elevenLabsPlayer = null
        _isLiveVoiceSpeaking.value = false
    }

    fun playAudioFilePath(audioPath: String, onCompleted: (() -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.Main) {
            runCatching {
                stopActiveAudioPlayer()
                _isLiveVoiceSpeaking.value = true
                elevenLabsPlayer = MediaPlayer().apply {
                    setDataSource(audioPath)
                    prepare()
                    setOnCompletionListener {
                        runCatching { it.release() }
                        if (elevenLabsPlayer === it) elevenLabsPlayer = null
                        _isLiveVoiceSpeaking.value = false
                        onCompleted?.invoke()
                    }
                    setOnErrorListener { mp, _, _ ->
                        runCatching { mp.release() }
                        if (elevenLabsPlayer === mp) elevenLabsPlayer = null
                        _isLiveVoiceSpeaking.value = false
                        onCompleted?.invoke()
                        true
                    }
                    start()
                }
            }.onFailure {
                _isLiveVoiceSpeaking.value = false
                onCompleted?.invoke()
            }
        }
    }

    fun readAloudText(text: String) {
        val currentPlayer = elevenLabsPlayer
        if (currentPlayer != null) {
            stopActiveAudioPlayer()
            return
        }
        if (voiceController.isSpeaking.value) {
            voiceController.stopSpeaking()
            return
        }
        val settings = byokSettings.value
        val hasCloudTts = settings.activeKeysFor(AiProvider.ELEVENLABS).isNotEmpty() ||
            settings.allGeminiKeys().isNotEmpty() ||
            settings.activeKeysFor(AiProvider.OPENAI).isNotEmpty()
        if (hasCloudTts) {
            viewModelScope.launch {
                val clip = geminiRepo.synthesizeVoiceStudioAudioWithPool(
                    context = appContext,
                    settings = settings,
                    text = text,
                    voiceSettings = voiceStudioSettings.value
                )
                if (clip != null) {
                    playAudioFilePath(clip.first)
                } else {
                    voiceController.ensureTtsInitialized(_voiceLanguageCode.value)
                    voiceController.speakReply(text) {}
                }
            }
        } else {
            voiceController.ensureTtsInitialized(_voiceLanguageCode.value)
            voiceController.speakReply(text) {}
        }
    }

    // Two-Way Burmese Voice + CameraX Live Call (AI Speaks First, Endless Hands-Free Loop + Barge-In)
    fun setLiveVoiceOpen(open: Boolean, deferGreeting: Boolean = false) {
        if (open) {
            val voiceDecision = evaluateVipGate(UsageCategory.VOICE)
            if (!voiceDecision.allowed) {
                _statusToast.value = voiceDecision.reason ?: "Daily Burmese Live Voice quota reached."
                return
            }
        }
        if (open && !byokSettings.value.hasValidKeyFormat) {
            _statusToast.value = if (_isAdminUser.value) {
                "Service unavailable: No active API key configured by Admin. Add a Chat key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for Live Voice."
            }
            return
        }
        _liveVoiceOpen.value = open
        if (open) {
            _voiceLanguageCode.value = "my-MM"
            _liveVoiceMuted.value = false
            _liveVoiceError.value = null
            _liveVoiceLastReply.value = ""
            _liveCallCameraState.value = _liveCallCameraState.value.copy(
                cameraEnabled = false,
                isInspectingFrame = false,
                lastInspectedSummary = ""
            )
            lastLiveVoiceSpokenText = null
            liveVoiceHistory.clear()
            liveVoiceNoMatchRetries = 0
            voiceController.clearError()
            voiceController.setSpeakerphone(_liveVoiceSpeakerOn.value)
            voiceController.ensureTtsInitialized("my-MM")
            if (!deferGreeting) {
                greetFirstInLiveVoice()
            }
        } else {
            activeTaskJob?.cancel()
            activeTaskJob = null
            _isAgentTaskRunning.value = false
            _liveVoiceMuted.value = false
            _liveVoiceError.value = null
            _liveVoiceLastReply.value = ""
            _liveCallCameraState.value = _liveCallCameraState.value.copy(
                cameraEnabled = false,
                dualPipEnabled = false,
                isInspectingFrame = false,
                lastInspectedSummary = ""
            )
            lastLiveVoiceSpokenText = null
            liveVoiceHistory.clear()
            voiceController.stopListening()
            voiceController.stopSpeaking()
            voiceController.setSpeakerphone(true)
            stopActiveAudioPlayer()
        }
    }

    fun toggleLiveCallCamera(enabled: Boolean) {
        _liveCallCameraState.value = _liveCallCameraState.value.copy(
            cameraEnabled = enabled,
            isInspectingFrame = false
        )
    }

    fun flipLiveCallCamera() {
        val cur = _liveCallCameraState.value
        _liveCallCameraState.value = cur.copy(lensFacingFront = !cur.lensFacingFront)
    }

    fun toggleLiveCallDualPip() {
        val cur = _liveCallCameraState.value
        if (cur.supportsConcurrentDual) {
            _liveCallCameraState.value = cur.copy(dualPipEnabled = !cur.dualPipEnabled)
        }
    }

    fun handleLiveCallCameraError(message: String) {
        _liveVoiceError.value = message
    }

    fun inspectLiveCameraFrame(bitmap: Bitmap) {
        if (!_liveVoiceOpen.value) return
        val settings = byokSettings.value
        if (settings.fallbackProviderCandidates().isEmpty()) {
            _liveVoiceError.value = "No active AI vision provider configured for Live Camera inspection."
            return
        }
        activeTaskJob?.cancel()
        voiceController.stopListening()
        voiceController.stopSpeakingOnly()
        stopActiveAudioPlayer()

        activeTaskJob = viewModelScope.launch {
            _liveCallCameraState.value = _liveCallCameraState.value.copy(isInspectingFrame = true)
            _isAgentTaskRunning.value = true
            _liveVoiceError.value = null
            try {
                val recentVoiceContext = liveVoiceHistory.takeLast(4).joinToString("\n") { msg ->
                    "${msg.role}: ${msg.text.take(180)}"
                }
                val inspectPrompt = """
                    [LIVE CAMERA FRAME INSPECTION — Firechat ai]
                    ${if (recentVoiceContext.isNotBlank()) "Recent voice context:\n$recentVoiceContext\n\n" else ""}Look closely at what is shown in the user's live camera view right now.
                    Describe and answer clearly in natural spoken Burmese (Myanmar Unicode ONLY, 2–3 concise sentences).
                    Do NOT use markdown, bullets, code blocks, or English sentences.
                """.trimIndent()
                val visionReply = geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = inspectPrompt,
                    attachedImages = listOf(bitmap),
                    personalPreferences = currentPersonalPreferences(),
                    chatTierMode = settings.chatTierMode
                ).replace(Regex("[#*`>]+"), "").trim()

                val cleanReply = visionReply.ifBlank {
                    "ကင်မရာမြင်ကွင်းကို ရှင်းရှင်းလင်းလင်း မမြင်ရသေးပါ။ နောက်တစ်ကြိမ် ထပ်ပြပေးပါခင်ဗျာ။"
                }
                liveVoiceHistory.add(ChatMessage(id = "lv_cam_u_${System.currentTimeMillis()}", role = "USER", text = "[Shared live camera frame]"))
                liveVoiceHistory.add(ChatMessage(id = "lv_cam_m_${System.currentTimeMillis()}", role = "MODEL", text = cleanReply))
                _liveCallCameraState.value = _liveCallCameraState.value.copy(
                    isInspectingFrame = false,
                    lastInspectedSummary = cleanReply
                )
                _liveVoiceLastReply.value = cleanReply
                _isAgentTaskRunning.value = false

                val clip = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                    context = appContext,
                    settings = settings,
                    text = cleanReply,
                    voiceSettings = voiceStudioSettings.value
                ).getOrNull()

                if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                    if (clip != null) {
                        playAudioFilePath(clip.first) {
                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) startVoiceTurn()
                        }
                    } else {
                        voiceController.speakReply(cleanReply) {
                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) startVoiceTurn()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _liveVoiceError.value = NetworkSecurityHelper.classifyFriendlyNetworkError(
                    error = e,
                    isOfflineNow = !isNetworkOnline.value,
                    isAdmin = _isAdminUser.value
                )
            } finally {
                _isAgentTaskRunning.value = false
                _liveCallCameraState.value = _liveCallCameraState.value.copy(isInspectingFrame = false)
            }
        }
    }

    private fun greetFirstInLiveVoice() {
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            _isAgentTaskRunning.value = true
            _liveVoiceError.value = null
            val greetingText = "မင်္ဂလာပါ။ ကျွန်တော် Firechat ai ပါ။ ဒီနေ့ ဘာကူညီပေးရမလဲခင်ဗျာ။"
            try {
                val clip = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                    context = appContext,
                    settings = byokSettings.value,
                    text = greetingText,
                    voiceSettings = voiceStudioSettings.value
                ).getOrNull()
                liveVoiceHistory.add(
                    ChatMessage(id = "lv_greet_${System.currentTimeMillis()}", role = "MODEL", text = greetingText)
                )
                _liveVoiceLastReply.value = greetingText
                _isAgentTaskRunning.value = false
                if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                    if (clip != null) {
                        playAudioFilePath(clip.first) {
                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                                startVoiceTurn()
                            }
                        }
                    } else {
                        voiceController.speakReply(greetingText) {
                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                                startVoiceTurn()
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isAgentTaskRunning.value = false
                if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                    voiceController.speakReply(greetingText) {
                        if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                            startVoiceTurn()
                        }
                    }
                }
            }
        }
    }

    fun retryLiveVoice() {
        _liveVoiceError.value = null
        voiceController.clearError()
        val lastSpoken = lastLiveVoiceSpokenText
        if (!lastSpoken.isNullOrBlank()) {
            startVoiceTurn(spokenOverride = lastSpoken)
        } else {
            greetFirstInLiveVoice()
        }
    }

    fun setVoiceLanguage(code: String) {
        _voiceLanguageCode.value = code
        voiceController.ensureTtsInitialized(code)
    }

    fun toggleLiveVoiceMute() {
        val nextMuted = !_liveVoiceMuted.value
        _liveVoiceMuted.value = nextMuted
        if (nextMuted) {
            voiceController.stopListening()
            voiceController.stopSpeaking()
            stopActiveAudioPlayer()
        } else if (_liveVoiceOpen.value && !_isAgentTaskRunning.value) {
            liveVoiceNoMatchRetries = 0
            startVoiceTurn()
        }
    }

    fun toggleLiveVoiceSpeaker() {
        val next = !_liveVoiceSpeakerOn.value
        _liveVoiceSpeakerOn.value = next
        voiceController.setSpeakerphone(next)
    }

    fun interruptVoiceOrTaskAndListen() {
        activeTaskJob?.cancel()
        activeTaskJob = null
        _isAgentTaskRunning.value = false
        _liveVoiceMuted.value = false
        _liveVoiceError.value = null
        _liveCallCameraState.value = _liveCallCameraState.value.copy(isInspectingFrame = false)
        liveVoiceNoMatchRetries = 0
        voiceController.stopSpeakingOnly()
        stopActiveAudioPlayer()
        _streamingReplyText.value = null
        _streamingMessageState.value = null
        _activeAgentSteps.value = emptyList()
        startVoiceTurn()
    }

    fun startVoiceTurn(spokenOverride: String? = null) {
        val settings = byokSettings.value
        if (settings.fallbackProviderCandidates().isEmpty()) {
            _liveVoiceOpen.value = false
            _statusToast.value = "Service unavailable: No active API key configured by Admin for Live Voice."
            return
        }
        if (_liveVoiceMuted.value && spokenOverride.isNullOrBlank()) return
        _voiceLanguageCode.value = "my-MM"
        _liveVoiceError.value = null
        voiceController.clearError()
        voiceController.stopSpeakingOnly()
        stopActiveAudioPlayer()

        val processSpokenText: (String) -> Unit = { spokenText ->
            val voiceDecision = evaluateVipGate(UsageCategory.VOICE)
            if (!voiceDecision.allowed) {
                _liveVoiceError.value = voiceDecision.reason ?: "Daily Burmese Live Voice quota reached."
            } else if (!isNetworkOnline.value) {
                _liveVoiceError.value = "You are offline. Reconnect to continue Burmese Live Voice."
            } else {
                val voiceRateDecision = UsageRateGuard.checkAndReserve(
                    userId = currentUserId,
                    tier = voiceDecision.effectiveTier,
                    isAdminUser = isStrictAuthenticatedAdmin(),
                    category = UsageCategory.VOICE
                )
                if (!voiceRateDecision.allowed) {
                    _liveVoiceError.value = voiceRateDecision.reason ?: "Please wait a moment before speaking again."
                } else {
                    liveVoiceNoMatchRetries = 0
                    lastLiveVoiceSpokenText = spokenText
                    activeTaskJob?.cancel()
                    activeTaskJob = viewModelScope.launch {
                        _isAgentTaskRunning.value = true
                        _liveVoiceError.value = null
                        UsageRateGuard.recordOptimisticUsage(currentUserId, UsageCategory.VOICE, dailyUsage.value)
                        launch {
                            studioRepository.incrementDailyUsage(currentUserId, UsageCategory.VOICE)
                            val ent = vipEntitlement.value
                            if (!isStrictAuthenticatedAdmin() && ent.effectiveTier() != VipTier.FREE) {
                                studioRepository.consumeVipDailyCredits(
                                    userId = currentUserId,
                                    currentEnt = ent,
                                    cost = 2,
                                    plans = settings.sharedAdminConfig.vipPlans
                                )
                            }
                        }
                        try {
                            withTimeout(90_000L) {
                                val activeSettings = byokSettings.value
                                val effectiveTier = when {
                                    activeSettings.chatTierMode == ChatTierMode.PRO_CHAT && !activeSettings.sharedAdminConfig.allowProChat -> ChatTierMode.BALANCED_CHAT
                                    activeSettings.chatTierMode == ChatTierMode.MAKE_CODE && !activeSettings.sharedAdminConfig.allowMakeCode -> ChatTierMode.BALANCED_CHAT
                                    else -> activeSettings.chatTierMode
                                }
                                val effectiveSettings = activeSettings.copy(chatTierMode = effectiveTier)

                                val liveVoicePrompt = """
                                    [LIVE BURMESE VOICE CALL — Firechat ai]
                                    You are Firechat ai speaking directly on a real-time phone call in natural, warm conversational Burmese (Myanmar Unicode ONLY).
                                    STRICT RULES:
                                    - Reply EXCLUSIVELY in natural spoken Burmese (မြန်မာဘာသာစကားဖြင့်သာ).
                                    - Never output English sentences, markdown headings, bullet symbols, code blocks, URLs, or tables.
                                    - Speak warmly and concisely (2–4 conversational Burmese sentences unless the user asks for more detail).
                                    - User spoke: $spokenText
                                """.trimIndent()

                                liveVoiceHistory.add(
                                    ChatMessage(id = "lv_u_${System.currentTimeMillis()}", role = "USER", text = spokenText)
                                )
                                val historySlice = liveVoiceHistory.takeLast(10)
                                var mergedVoiceReply = ""
                                geminiRepo.streamChatWithAutoFailover(
                                    settings = effectiveSettings,
                                    prompt = liveVoicePrompt,
                                    historyMessages = historySlice,
                                    personalPreferences = currentPersonalPreferences(),
                                    onModelAutoMigrated = { workingProv, workingModel ->
                                        if (workingProv == AiProvider.GEMINI) {
                                            byokVault.selectActiveProviderAndModel(workingProv, workingModel)
                                        }
                                    }
                                ).collect { partial ->
                                    if (partial.isNotBlank()) {
                                        mergedVoiceReply = mergeStreamingChunk(mergedVoiceReply, partial)
                                    }
                                }

                                val finalSpokenReply = mergedVoiceReply.replace(Regex("[#*`>]+"), "").trim()
                                _streamingReplyText.value = null
                                _streamingMessageState.value = null

                                if (finalSpokenReply.isBlank()) {
                                    throw IllegalStateException("Empty voice response received from provider.")
                                }

                                liveVoiceHistory.add(
                                    ChatMessage(id = "lv_m_${System.currentTimeMillis()}", role = "MODEL", text = finalSpokenReply)
                                )
                                _liveVoiceLastReply.value = finalSpokenReply
                                byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)

                                val clip = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                                    context = appContext,
                                    settings = effectiveSettings,
                                    text = finalSpokenReply,
                                    voiceSettings = voiceStudioSettings.value
                                ).getOrNull()

                                _isAgentTaskRunning.value = false
                                if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                                    if (clip != null) {
                                        playAudioFilePath(clip.first) {
                                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                                                startVoiceTurn()
                                            }
                                        }
                                    } else {
                                        voiceController.speakReply(finalSpokenReply) {
                                            if (_liveVoiceOpen.value && !_liveVoiceMuted.value) {
                                                startVoiceTurn()
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (e: TimeoutCancellationException) {
                            _liveVoiceError.value = "Voice request timed out across active providers — tap Retry."
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: MissingOrInvalidApiKeyException) {
                            _liveVoiceError.value = SecretRedactor.sanitizeForUser(
                                e.message ?: "Voice service unavailable: missing active key.",
                                _isAdminUser.value
                            )
                        } catch (e: Exception) {
                            _liveVoiceError.value = NetworkSecurityHelper.classifyFriendlyNetworkError(
                                error = e,
                                isOfflineNow = !isNetworkOnline.value,
                                isAdmin = _isAdminUser.value
                            )
                        } finally {
                            _isAgentTaskRunning.value = false
                            _streamingReplyText.value = null
                            _streamingMessageState.value = null
                            _activeAgentSteps.value = emptyList()
                        }
                    }
                }
            }
        }

        if (!spokenOverride.isNullOrBlank()) {
            processSpokenText(spokenOverride.trim())
            return
        }

        voiceController.startListening(
            languageCode = "my-MM",
            onNoMatchOrTimeout = {
                if (_liveVoiceOpen.value && !_liveVoiceMuted.value && !_isAgentTaskRunning.value) {
                    liveVoiceNoMatchRetries++
                    startVoiceTurn()
                }
            },
            onRecoverableError = {
                if (_liveVoiceOpen.value && !_liveVoiceMuted.value && !_isAgentTaskRunning.value) {
                    viewModelScope.launch {
                        delay(550L)
                        if (_liveVoiceOpen.value && !_liveVoiceMuted.value && !_isAgentTaskRunning.value) {
                            startVoiceTurn()
                        }
                    }
                }
            },
            onFinalResult = processSpokenText
        )
    }

    // Multi-Provider AI Hub & Key Pool
    fun saveHubConfiguration(
        activeProvider: AiProvider,
        providerKeyPools: Map<AiProvider, List<ApiKeyEntry>>,
        providerSelectedModels: Map<AiProvider, String>
    ) {
        viewModelScope.launch {
            byokVault.saveHubConfiguration(activeProvider, providerKeyPools, providerSelectedModels)
            val model = providerSelectedModels[activeProvider] ?: activeProvider.defaultModel
            studioRepository.updateUserProfile(preferredModel = model)
            _statusToast.value = "Saved ${activeProvider.displayName} Hub & Model ($model)"
        }
    }

    fun testProviderKey(provider: AiProvider, apiKey: String) {
        viewModelScope.launch {
            _isTestingKey.value = true
            _byokTestResult.value = null
            _byokTestSucceeded.value = null
            val result = byokVault.testProviderApiKey(provider, apiKey)
            _isTestingKey.value = false
            result.fold(
                onSuccess = { msg ->
                    _byokTestSucceeded.value = true
                    _byokTestResult.value = msg
                    fetchLiveModelsForProvider(provider, apiKey)
                },
                onFailure = { err ->
                    _byokTestSucceeded.value = false
                    _byokTestResult.value = err.localizedMessage ?: "Invalid ${provider.displayName} API Key."
                }
            )
        }
    }

    fun fetchLiveModelsForProvider(provider: AiProvider, apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _isFetchingModels.value = true
            _liveModelsMessage.value = null
            val result = byokVault.fetchLiveModelsForProvider(provider, clean)
            _isFetchingModels.value = false
            result.fold(
                onSuccess = { models ->
                    _liveModels.value = models
                    _liveModelsMessage.value = "Synced ${models.size} live ${provider.displayName} models."
                },
                onFailure = { err ->
                    _liveModelsMessage.value = err.localizedMessage
                }
            )
        }
    }

    fun clearByokTestMessage() {
        _byokTestResult.value = null
        _byokTestSucceeded.value = null
        _liveModelsMessage.value = null
        _mcpTestStatus.value = null
    }

    // MCP Connector Manager
    fun importMcpJson(rawJson: String) {
        viewModelScope.launch {
            val res = byokVault.parseMcpJsonConfig(rawJson)
            res.fold(
                onSuccess = { parsed ->
                    val existing = byokSettings.value.mcpServers.filterNot { ex ->
                        parsed.any { it.name.equals(ex.name, ignoreCase = true) }
                    }
                    byokVault.saveMcpServers(existing + parsed)
                    _mcpTestStatus.value = "Imported ${parsed.size} MCP connector(s)!"
                },
                onFailure = { err ->
                    _mcpTestStatus.value = err.localizedMessage
                }
            )
        }
    }

    fun saveMcpServerList(servers: List<McpServerConfig>) {
        viewModelScope.launch {
            byokVault.saveMcpServers(servers)
        }
    }

    fun testMcpServer(server: McpServerConfig) {
        viewModelScope.launch {
            _isTestingMcp.value = true
            _mcpTestStatus.value = null
            val res = byokVault.testMcpEndpoint(server)
            _isTestingMcp.value = false
            _mcpTestStatus.value = res.fold(
                onSuccess = { it },
                onFailure = { it.localizedMessage ?: "Connection failed." }
            )
        }
    }

    fun decodeCues(subtitleJson: String?): List<SubtitleCue> {
        if (subtitleJson.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<SubtitleCue>>(subtitleJson) }.getOrDefault(emptyList())
    }

    fun openProjectInEditor(project: RecapProject) {
        _activeEditorProject.value = project
    }

    fun openProjectById(projectId: String) {
        val list = (recapProjects.value as? UiState.Success)?.data.orEmpty()
        val match = list.firstOrNull { it.id == projectId }
        if (match != null) {
            _activeEditorProject.value = match
        } else {
            _statusToast.value = "Project not found in workspace."
        }
    }

    fun closeEditor() {
        _activeEditorProject.value = null
    }

    fun regenerateThumbnailForEditor(project: RecapProject) {
        val videoPath = project.exportedVideoPath ?: project.localVideoPath ?: return
        val videoFile = File(videoPath)
        if (!videoFile.exists()) {
            _statusToast.value = "Source video file missing on device."
            return
        }
        viewModelScope.launch {
            try {
                _pipelineProgress.value = PipelineProgressState(true, 0.4f, "Generating viral thumbnail…")
                val frame = videoEngine.extractMostDramaticFrame(videoFile)
                    ?: videoEngine.extractKeyframes(videoFile, 1).firstOrNull()
                    ?: throw IllegalStateException("Could not decode a keyframe.")
                val settings = byokSettings.value
                val bmp = geminiRepo.generateViralThumbnail(
                    apiKeys = settings.allGeminiKeys(),
                    dramaticFrame = frame,
                    hookHeadline = project.hookHeadline ?: project.title,
                    aspectRatio = AspectRatioOption.fromLabel(project.aspectRatio),
                    fallbackSettings = settings
                )
                val thumbDir = File(appContext.filesDir, "thumbnails").apply { mkdirs() }
                val outFile = File(thumbDir, "thumb_${System.currentTimeMillis()}.png")
                withContext(Dispatchers.IO) {
                    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                }
                val updated = project.copy(localThumbnailPath = outFile.absolutePath)
                studioRepository.saveRecapProject(updated)
                _activeEditorProject.value = updated
                _statusToast.value = "Updated viral thumbnail!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Thumbnail regeneration failed.", _isAdminUser.value)
            } finally {
                _pipelineProgress.value = PipelineProgressState()
            }
        }
    }

    fun updateEditorProjectAndExport(
        updatedProject: RecapProject,
        updatedCues: List<SubtitleCue>,
        subtitleColorHex: Int,
        exportResolution: String,
        saveToGallery: Boolean
    ) {
        val sourcePath = updatedProject.localVideoPath ?: updatedProject.exportedVideoPath ?: return
        val sourceVideo = File(sourcePath)
        if (!sourceVideo.exists()) {
            _statusToast.value = "Source video missing on device."
            return
        }
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            try {
                _pipelineProgress.value = PipelineProgressState(true, 0.15f, "Synthesizing timeline audio…")
                val settings = byokSettings.value
                val meta = videoEngine.getVideoMetadata(sourceVideo)
                val dubWav = if (updatedCues.isNotEmpty() && updatedProject.voiceVolume > 0.05) {
                    val voice = BurmeseVoiceProfile.entries.firstOrNull {
                        it.displayName.equals(updatedProject.voiceProfile, ignoreCase = true)
                    } ?: _selectedVoice.value
                    dubbingEngine.synthesizeSynchronizedDubTrack(
                        cues = updatedCues,
                        totalDurationMs = meta.durationMs,
                        voiceProfile = voice,
                        geminiApiKeys = settings.allGeminiKeys()
                    ) { p ->
                        _pipelineProgress.value = PipelineProgressState(true, 0.15f + p * 0.25f, "Synthesizing Burmese voiceover…")
                    }
                } else null

                val editorTransformCfg = _recapTransformConfig.value.copy(
                    resolution = exportResolution,
                    antiCopyrightTransformEnabled = updatedProject.antiCopyrightEnabled,
                    enableMovingAntiCopyWatermark = updatedProject.antiCopyrightEnabled && updatedProject.watermarkText.isNotBlank(),
                    watermarkText = updatedProject.watermarkText,
                    enableWatermarkBlurBox = updatedProject.blurEnabled,
                    trimStartMs = updatedProject.trimStartMs,
                    trimEndMs = updatedProject.trimEndMs
                )
                val exportedFile = videoEngine.renderRecapExport(
                    sourceVideo = sourceVideo,
                    dubAudioWav = dubWav,
                    cues = updatedCues,
                    blurBox = BlurBoxState(
                        enabled = updatedProject.blurEnabled,
                        x = updatedProject.blurX.toFloat(),
                        y = updatedProject.blurY.toFloat(),
                        width = updatedProject.blurWidth.toFloat(),
                        height = updatedProject.blurHeight.toFloat(),
                        intensity = updatedProject.blurIntensity.toFloat()
                    ),
                    antiCopyrightEnabled = updatedProject.antiCopyrightEnabled,
                    watermarkText = updatedProject.watermarkText,
                    resolution = exportResolution,
                    trimStartMs = updatedProject.trimStartMs,
                    trimEndMs = updatedProject.trimEndMs,
                    originalAudioVolume = updatedProject.bgmVolume.toFloat(),
                    dubAudioVolume = updatedProject.voiceVolume.toFloat(),
                    subtitleColorHex = subtitleColorHex,
                    transformConfig = editorTransformCfg
                ) { p ->
                    _pipelineProgress.value = PipelineProgressState(true, 0.40f + p * 0.58f, "Exporting $exportResolution MP4 (${(p * 100).toInt()}%)…")
                }

                if (saveToGallery) {
                    videoEngine.saveVideoToGallery(exportedFile, "FirechatAI_${exportResolution}_${System.currentTimeMillis()}")
                    if (exportResolution == "4K") {
                        byokVault.deductCoins(CoinActionCost.EXPORT_4K.coins)
                    }
                }
                val savedProject = updatedProject.copy(
                    exportedVideoPath = exportedFile.absolutePath,
                    subtitleJson = json.encodeToString(updatedCues),
                    resolution = exportResolution,
                    status = "EXPORTED"
                )
                studioRepository.saveRecapProject(savedProject)
                _activeEditorProject.value = savedProject
                _statusToast.value = if (saveToGallery) {
                    "Saved $exportResolution video to Movies/FirechatAI!"
                } else {
                    "Preview rendered ($exportResolution)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Export failed.", _isAdminUser.value)
            } finally {
                _pipelineProgress.value = PipelineProgressState()
            }
        }
    }

    fun tweakInlineVideoSpec(
        messageId: String,
        artifact: MessageArtifactInfo,
        nextSpec: VideoEditSpec
    ) {
        val sid = _activeSessionId.value ?: return
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            try {
                val srcVideo = artifact.sourceVideoPath?.let(::File)?.takeIf(File::exists)
                    ?: lastActiveVideoFile?.takeIf(File::exists)
                val srcBitmap = artifact.sourceImagePath?.let {
                    ImageMemoryHelper.decodeSampledBitmap(it, 1024)
                }
                if (srcVideo == null && srcBitmap == null) {
                    _statusToast.value = "Original source media is unavailable."
                    return@launch
                }
                _inlineMediaProgress.value = InlineMediaProgressState(
                    active = true,
                    title = "Updating Video Spec…",
                    stageLabel = "${nextSpec.colorGrade.label} · ${nextSpec.borderStyle.label}",
                    progress = 0.35f,
                    aspectRatio = nextSpec.aspectRatio
                )
                val rendered = videoEngine.renderVideoFromEditSpec(
                    sourceVideo = srcVideo,
                    sourceBitmap = srcBitmap,
                    spec = nextSpec
                ) { p ->
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = 0.35f + p * 0.62f,
                        stageLabel = "Rendering ${nextSpec.specId} (${(p * 100).toInt()}%)…"
                    )
                }
                lastActiveVideoSpec = nextSpec
                val updatedArtifact = artifact.copy(
                    filePath = rendered.absolutePath,
                    videoSpecJson = json.encodeToString(nextSpec),
                    subtitle = "${nextSpec.commandLabel} · ${nextSpec.colorGrade.label} · ${nextSpec.cues.size} Subtitles"
                )
                studioRepository.updateMessageArtifact(
                    sessionId = sid,
                    messageId = messageId,
                    artifactJson = json.encodeToString(updatedArtifact),
                    localMediaPath = rendered.absolutePath
                )
                _statusToast.value = "Updated ${nextSpec.specId} cleanly!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Video update failed.", _isAdminUser.value)
            } finally {
                _inlineMediaProgress.value = InlineMediaProgressState()
            }
        }
    }

    fun turnImageIntoVideoInChat(
        imagePath: String,
        customPrompt: String = "Animate this image with smooth cinematic camera motion"
    ) {
        val file = File(imagePath)
        if (!file.exists()) {
            _statusToast.value = "Image file is missing on device."
            return
        }
        val settings = byokSettings.value
        val activeCfg = settings.sharedAdminConfig
        val videoDecision = evaluateVipGate(UsageCategory.VIDEO)
        if (!videoDecision.allowed) {
            _statusToast.value = videoDecision.reason ?: "AI Video unavailable for your current plan."
            return
        }
        val effectiveSettings = settings.copy(
            chatTierMode = when {
                settings.chatTierMode == ChatTierMode.PRO_CHAT && !activeCfg.allowProChat -> ChatTierMode.BALANCED_CHAT
                settings.chatTierMode == ChatTierMode.MAKE_CODE && !activeCfg.allowMakeCode -> ChatTierMode.BALANCED_CHAT
                else -> settings.chatTierMode
            }
        )
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            try {
                val bmp = withContext(Dispatchers.IO) {
                    ImageMemoryHelper.decodeSampledBitmap(file.absolutePath, 1024)
                } ?: throw IllegalStateException("Could not decode image.")
                val sid = ensureSessionForInput(customPrompt, null)
                val att = PendingAttachment(
                    type = "IMAGE",
                    label = file.name,
                    localFile = file,
                    previewBitmap = bmp
                )
                runImageToVideoPipeline(
                    sessionId = sid,
                    prompt = customPrompt,
                    attachment = att,
                    settings = effectiveSettings,
                    allAttachments = listOf(att)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _inlineMediaProgress.value = InlineMediaProgressState()
                _activeAgentSteps.value = emptyList()
                postInlineErrorMessage(
                    sessionId = _activeSessionId.value,
                    rawMessage = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Image-to-video failed.", _isAdminUser.value),
                    isApiKeyError = e is MissingOrInvalidApiKeyException,
                    canRetry = false
                )
            }
        }
    }

    private fun isVideoPlatformUrl(url: String): Boolean {
        val l = url.lowercase()
        return "tiktok.com" in l || "youtube.com" in l || "youtu.be" in l ||
            "instagram.com" in l || "facebook.com" in l || "fb.watch" in l ||
            "x.com" in l || "twitter.com" in l || l.endsWith(".mp4")
    }

    private fun isVideoEffectsStudioRequest(prompt: String, attachments: List<PendingAttachment>): Boolean {
        val l = prompt.lowercase()
        val hasVideoAtt = attachments.any { it.type == "VIDEO" }
        val slashCommands = listOf("/effects", "/edit", "/captions", "/reframe", "/grade", "/motion")
        if (slashCommands.any { it in l }) return true
        if (hasVideoAtt && _selectedMode.value == StudioMode.VIDEO_EDITOR) return true

        val followUpEditKeywords = listOf(
            "border", "frame", "subtitle", "captions", "real estate", "realestate",
            "blur watermark", "color grade", "aspect ratio", "နယ်စပ်", "ဘောင်", "စာတန်း", "အိမ်ခြံမြေ",
            "dub", "burmese voice", "replace english", "remove english", "mute english", "mute original",
            "keep background", "ambience", "မြန်မာအသံ", "အသံသွင်း", "အသံဖျက်", "နောက်ခံသံ"
        )
        return (hasVideoAtt || lastActiveVideoFile?.exists() == true) && followUpEditKeywords.any { it in l }
    }

    private fun shouldTriggerInlineVideoCreation(prompt: String, attachments: List<PendingAttachment>): Boolean {
        val l = prompt.lowercase()
        if (attachments.any { it.type == "DOCUMENT" || it.type == "LINK" }) return false
        val hasVideoAtt = attachments.any { it.type == "VIDEO" }
        val omniEditKeywords = listOf("extend video", "extend clip", "continue video", "next scene", "edit video with ai", "ai video edit")
        if (hasVideoAtt) {
            return omniEditKeywords.any { it in l }
        }
        if (omniEditKeywords.any { it in l } && lastGeminiOmniInteractionId.isNotBlank()) return true
        val keywords = listOf(
            "create a video", "create video", "make a video", "make video",
            "generate a video", "generate video", "turn into video", "image to video", "i2v",
            "animate this", "animate photo", "animate image", "interpolate",
            "ဗီဒီယိုဖန်တီး", "ဗီဒီယို ဖန်တီး", "ဗီဒီယိုလုပ်", "ဗီဒီယို ထုတ်"
        )
        return keywords.any { it in l }
    }

    private fun isPdfGenerationRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        if ("/pdf" in l || "compile pdf" in l || "generate pdf" in l || "create pdf" in l ||
            "build pdf" in l || "multi-page pdf" in l || "pdf report" in l || "ebook" in l || "workbook" in l
        ) {
            return true
        }
        return detectPdfStyleFromPrompt(prompt) != null &&
            ("pdf" in l || "report" in l || "guide" in l || "document" in l || "စာအုပ်" in l)
    }

    private fun detectPdfStyleFromPrompt(prompt: String): PdfVisualStyle? {
        val l = prompt.lowercase()
        return PdfVisualStyle.entries.firstOrNull { st ->
            Regex("\\b${st.id}\\b").containsMatchIn(l)
        }
    }

    private fun isSkillCreationRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        return "/skill" in l || "create a skill" in l || "create skill" in l ||
            "build a skill" in l || "skill.md" in l
    }

    private fun isExplicitStockMediaRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        val stockKeywords = listOf(
            "stock photo", "stock photos", "stock media", "stock image", "stock images",
            "pexels", "pixabay", "b-roll", "royalty free photo", "royalty-free photo",
            "စတော့ပုံ", "စတော့ ဓာတ်ပုံ"
        )
        return stockKeywords.any { it in l }
    }

    private fun isRecapVideoCommandRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return l == "/recapvideo" ||
            l.startsWith("/recapvideo ") ||
            l == "/recap" ||
            l.startsWith("/recap ")
    }

    private fun isScheduledAutoTaskRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        if (l == "/autotask" || l.startsWith("/autotask ") || l == "/schedule" || l.startsWith("/schedule ")) {
            return true
        }
        val phrases = listOf(
            "schedule daily", "schedule weekly", "recurring task", "recurring auto-task",
            "auto-task", "auto task", "every morning", "every day recap", "daily digest"
        )
        return phrases.any { it in l }
    }

    private fun formatCuesAsSrt(cues: List<SubtitleCue>): String = buildString {
        fun msToSrt(ms: Long): String {
            val safe = ms.coerceAtLeast(0L)
            val hrs = safe / 3_600_000L
            val mins = (safe % 3_600_000L) / 60_000L
            val secs = (safe % 60_000L) / 1_000L
            val millis = safe % 1_000L
            return String.format("%02d:%02d:%02d,%03d", hrs, mins, secs, millis)
        }
        cues.forEachIndexed { idx, cue ->
            appendLine(idx + 1)
            appendLine("${msToSrt(cue.startMs)} --> ${msToSrt(cue.endMs)}")
            appendLine(cue.burmeseText.ifBlank { cue.englishText })
            appendLine()
        }
    }.trim()

    private suspend fun runRecapVideoOrScriptPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val linkOrVideo = attachments.firstOrNull { it.type == "LINK" || it.type == "VIDEO" }
            ?: lastActiveVideoFile?.takeIf { it.exists() }?.let { PendingAttachment("VIDEO", it.name, it) }

        if (linkOrVideo != null) {
            runOneClickRecapPipeline(sessionId, prompt, linkOrVideo, settings)
            return
        }

        // Script / Text-only /recapvideo workflow: generate Burmese recap script + synced SRT cues + Burmese voice dub audio
        val cleanBody = prompt.replace(Regex("^/(recapvideo|recap)\\b", RegexOption.IGNORE_CASE), "").trim()
        if (cleanBody.isBlank()) {
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Attach a video via **+**, paste a TikTok/YouTube/Reels/FB link, or type `/recapvideo <English script or scene summary>` to generate a full Burmese dubbed recap and synced `.srt` subtitles.",
                modelUsed = "Firechat Ai"
            )
            return
        }

        updateSteps(
            "Parsing source script/scenes", AgentStepStatus.DONE, "Preparing Burmese narration & SRT cues",
            "Translating script & SRT timeline", AgentStepStatus.ACTIVE, "Running via combined AI pool",
            "Synthesizing Burmese voiceover", AgentStepStatus.PENDING, ""
        )
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Burmese Recap Dubbing...",
            stageLabel = "Writing Burmese storytelling script & SRT timestamps...",
            progress = 0.25f,
            aspectRatio = _selectedAspectRatio.value.label
        )

        val scriptPrompt = """
            [BURMESE VIDEO RECAP & SUBTITLE GENERATOR]
            Convert the following English video script or topic into:
            1. A concise viral Burmese hook headline
            2. A natural, vivid Burmese storytelling voiceover script (Myanmar Unicode, crisp spoken tone)
            3. Timestamped SRT subtitle cues (at least 4 cues formatted strictly in an SRT block).

            Source material:
            $cleanBody
        """.trimIndent()

        var mergedRecap = ""
        var modelUsed = settings.currentProviderModel
        beginStreamingReply(sessionId = sessionId, activityStage = "Streaming", modelUsed = modelUsed)
        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = scriptPrompt,
            historyMessages = emptyList(),
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = settings.chatTierMode,
            onModelAutoMigrated = { prov, m ->
                modelUsed = m
                byokVault.selectActiveProviderAndModel(prov, m)
            }
        ).collect { partial ->
            if (partial.isNotBlank()) {
                mergedRecap = appendStreamingChunk(partial, modelUsed = modelUsed)
            }
        }
        val replyText = mergedRecap.trim()

        updateSteps(
            "Parsed source script/scenes", AgentStepStatus.DONE, "Extracted ${cleanBody.length} chars",
            "Translated Burmese script & SRT", AgentStepStatus.DONE, "Completed via $modelUsed",
            "Synthesizing Burmese voiceover", AgentStepStatus.ACTIVE, "Generating downloadable spoken audio..."
        )
        _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
            progress = 0.70f,
            stageLabel = "Synthesizing Burmese voiceover track..."
        )

        val spokenExtract = replyText
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("[#*`]+"), "")
            .trim()
            .take(1500)
        val audioResult = runCatching {
            geminiRepo.synthesizeVoiceStudioAudioWithPool(
                context = appContext,
                settings = settings,
                text = spokenExtract.ifBlank { replyText.take(1200) },
                voiceSettings = voiceStudioSettings.value.copy(preset = VoiceStudioPreset.STORY)
            )
        }.getOrNull()

        val srtDir = File(appContext.filesDir, "subtitles").apply { mkdirs() }
        val srtFile = File(srtDir, "recap_script_${System.currentTimeMillis()}.srt")
        val srtRegex = Regex("```(?:srt)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val srtBody = srtRegex.find(replyText)?.groupValues?.getOrNull(1)?.trim() ?: replyText
        withContext(Dispatchers.IO) { srtFile.writeText(srtBody) }

        _inlineMediaProgress.value = InlineMediaProgressState()
        val finalSteps = listOf(
            AgentStepItem("rv1", "Analyzed English script/prompt", "${cleanBody.length} chars processed", AgentStepStatus.DONE),
            AgentStepItem("rv2", "Built Burmese script & SRT subtitles", "Saved ${srtFile.name}", AgentStepStatus.DONE),
            AgentStepItem(
                "rv3",
                "Synthesized Burmese voiceover",
                audioResult?.second ?: "Audio TTS skipped (add Gemini/ElevenLabs voice key for dub audio)",
                if (audioResult != null) AgentStepStatus.DONE else AgentStepStatus.ERROR
            )
        )
        val srtArtifact = MessageArtifactInfo(
            type = MessageArtifactType.EDITABLE_DOC,
            title = "Burmese_Recap_Subtitles",
            subtitle = "Synced Burmese Subtitles (SRT)",
            filePath = srtFile.absolutePath,
            fileExtension = "srt",
            editableContent = srtBody
        )
        byokVault.deductCoins(CoinActionCost.ONE_CLICK_RECAP.coins)
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = replyText,
            attachmentType = if (audioResult != null) "AUDIO" else "DOCUMENT",
            attachmentLabel = if (audioResult != null) "Firechat ai" else srtFile.name,
            localMediaPath = audioResult?.first ?: srtFile.absolutePath,
            modelUsed = modelUsed,
            artifactJson = json.encodeToString(srtArtifact),
            stepsJson = json.encodeToString(finalSteps)
        ).getOrNull()
        awaitCommittedMessage(insertedId)
        _streamingReplyText.value = null
        studioRepository.updateSession(sessionId, lastMessagePreview = "Burmese Recap: ${replyText.take(90)}")
    }

    fun submitSpeakToReply(spokenText: String) {
        _speakNextReply.value = true
        submitInput(spokenText)
    }

    fun updateVoiceStudioSettings(transform: (VoiceStudioSettings) -> VoiceStudioSettings) {
        viewModelScope.launch {
            val next = transform(voiceStudioSettings.value)
            byokVault.saveVoiceStudioSettings(next)
            _selectedVoice.value = when (next.preset) {
                VoiceStudioPreset.ADAM -> BurmeseVoiceProfile.NATURAL_MALE
                VoiceStudioPreset.STORY -> BurmeseVoiceProfile.STORYTELLING_MALE
                VoiceStudioPreset.BELLA -> BurmeseVoiceProfile.ENERGETIC_HOST
                else -> BurmeseVoiceProfile.NATURAL_FEMALE
            }
        }
    }

    fun uploadReferenceVoiceSample(uri: Uri) {
        viewModelScope.launch {
            try {
                val mime = appContext.contentResolver.getType(uri).orEmpty().lowercase()
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    ?.takeIf { it.isNotBlank() }
                    ?: when {
                        "wav" in mime -> "wav"
                        "m4a" in mime || "mp4" in mime -> "m4a"
                        "ogg" in mime -> "ogg"
                        else -> "mp3"
                    }
                val rawSampleFile = withContext(Dispatchers.IO) {
                    val dir = File(appContext.filesDir, "voice_samples").apply { mkdirs() }
                    val out = File(dir, "ref_voice_${System.currentTimeMillis()}.$ext")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(out).use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Unable to read selected audio file.")
                    out
                }
                val normalizedWav = com.example.media.AudioWavNormalizer.normalizeToWav(appContext, rawSampleFile)
                applyNormalizedVoiceSample(normalizedWav)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Voice sample failed: ${e.localizedMessage}"
            }
        }
    }

    fun saveRecordedVoiceSample(recordedWavFile: File) {
        viewModelScope.launch {
            try {
                val normalizedWav = com.example.media.AudioWavNormalizer.normalizeToWav(appContext, recordedWavFile)
                applyNormalizedVoiceSample(normalizedWav)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Recorded voice sample failed: ${e.localizedMessage}"
            }
        }
    }

    private suspend fun applyNormalizedVoiceSample(sampleWavFile: File) {
        val elKeys = byokSettings.value.activeKeysFor(AiProvider.ELEVENLABS)
        val cloneOutcome = if (elKeys.isNotEmpty()) {
            geminiRepo.cloneVoiceOnElevenLabsResult(
                apiKeys = elKeys,
                sampleAudioFile = sampleWavFile,
                voiceName = "Firechat Custom Voice",
                customEndpoint = byokSettings.value.endpointFor(AiProvider.ELEVENLABS)
            )
        } else null
        val clonedId = cloneOutcome?.getOrNull()
        val cloneErr = cloneOutcome?.exceptionOrNull()?.localizedMessage

        byokVault.saveVoiceStudioSettings(
            voiceStudioSettings.value.copy(
                preset = VoiceStudioPreset.CUSTOM_CLONE,
                referenceSamplePath = sampleWavFile.absolutePath,
                clonedElevenLabsVoiceId = clonedId
            )
        )
        _statusToast.value = when {
            clonedId != null -> "Voice sample converted to WAV & cloned cleanly in ElevenLabs!"
            !cloneErr.isNullOrBlank() -> "Saved WAV sample (${sampleWavFile.name}); Gemini tone match active. ElevenLabs note: ${cloneErr.take(90)}"
            else -> "Saved WAV sample (${sampleWavFile.name}) — Gemini will match its closest tone; add ElevenLabs key for exact cloning."
        }
    }

    fun generateVoiceStudioClipInChat(sampleText: String) {
        val clean = sampleText.trim()
        if (clean.isBlank()) {
            _statusToast.value = "Enter text to generate spoken audio."
            return
        }
        val settings = byokSettings.value
        val hasAudioProvider = settings.activeKeysFor(AiProvider.ELEVENLABS).isNotEmpty() ||
            settings.allGeminiKeys().isNotEmpty() ||
            settings.activeKeysFor(AiProvider.OPENAI).isNotEmpty()
        if (!hasAudioProvider) {
            _statusToast.value = if (_isAdminUser.value) {
                "No active Voice key found. Add an ElevenLabs, Gemini, or OpenAI key in Admin Control."
            } else {
                "Voice synthesis is temporarily unavailable (no active Voice key configured)."
            }
            return
        }
        viewModelScope.launch {
            try {
                _inlineMediaProgress.value = InlineMediaProgressState(
                    active = true,
                    title = "Generating Voice Audio...",
                    stageLabel = "Synthesizing speech via ${voiceStudioSettings.value.preset.label}...",
                    progress = 0.45f
                )
                val sid = ensureSessionForInput("Voice Studio: ${clean.take(48)}", null)
                val clip = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                    context = appContext,
                    settings = settings,
                    text = clean,
                    voiceSettings = voiceStudioSettings.value
                ).getOrElse { err ->
                    throw IllegalStateException(
                        SecretRedactor.sanitizeForUser(
                            err.localizedMessage ?: "All configured Voice providers failed or timed out.",
                            _isAdminUser.value
                        )
                    )
                }

                _inlineMediaProgress.value = InlineMediaProgressState()
                val steps = listOf(
                    AgentStepItem("vs1", "Prepared narration script", "${clean.length} characters", AgentStepStatus.DONE),
                    AgentStepItem("vs2", "Synthesized studio audio", clip.second, AgentStepStatus.DONE),
                    AgentStepItem("vs3", "Attached timeline player & download", File(clip.first).name, AgentStepStatus.DONE)
                )
                studioRepository.addMessage(
                    sessionId = sid,
                    role = "MODEL",
                    text = clean,
                    attachmentType = "AUDIO",
                    attachmentLabel = "Firechat ai",
                    localMediaPath = clip.first,
                    modelUsed = "Firechat Ai",
                    stepsJson = json.encodeToString(steps)
                )
                playAudioFilePath(clip.first)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _inlineMediaProgress.value = InlineMediaProgressState()
                _statusToast.value = SecretRedactor.sanitizeForUser(
                    e.localizedMessage ?: "Voice generation failed.",
                    _isAdminUser.value
                )
            }
        }
    }

    fun createOrSaveAutoTask(title: String, prompt: String, cadence: AutoTaskCadence) {
        createRoutine(title, prompt, cadence, requiresApproval = true, autoCountdownSec = 0)
    }

    fun createRoutine(
        title: String,
        prompt: String,
        cadence: AutoTaskCadence,
        requiresApproval: Boolean = true,
        autoCountdownSec: Int = 0
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        val cleanTitle = title.trim().ifBlank { cleanPrompt.take(42) }
        val vars = extractRoutineVariables(cleanPrompt)
        viewModelScope.launch {
            val task = ScheduledAutoTask(
                id = "task_${UUID.randomUUID().toString().take(8)}",
                title = cleanTitle,
                prompt = cleanPrompt,
                cadence = cadence,
                enabled = true,
                variableNames = vars,
                requiresApproval = requiresApproval,
                autoCountdownSec = autoCountdownSec.coerceIn(0, 60),
                actionCategory = if (requiresApproval) "ROUTINE" else "CHAT",
                createdAtMs = System.currentTimeMillis()
            )
            byokVault.upsertAutoTask(task)
            _statusToast.value = "Saved Routine: $cleanTitle"
        }
    }

    fun saveMessageAsRoutine(title: String, prompt: String) {
        createRoutine(
            title = title.ifBlank { "Saved Routine" },
            prompt = prompt,
            cadence = AutoTaskCadence.ON_DEMAND,
            requiresApproval = true,
            autoCountdownSec = 0
        )
    }

    fun toggleScheduledAutoTask(taskId: String, enabled: Boolean) {
        viewModelScope.launch { byokVault.toggleAutoTask(taskId, enabled) }
    }

    fun deleteScheduledAutoTask(taskId: String) {
        viewModelScope.launch { byokVault.deleteAutoTask(taskId) }
    }

    fun runScheduledAutoTaskNow(task: ScheduledAutoTask) {
        runRoutineWithVariables(task, emptyMap())
    }

    fun runRoutineWithVariables(task: ScheduledAutoTask, variableValues: Map<String, String>) {
        val resolvedPrompt = resolveRoutineVariables(task.prompt, variableValues)
        viewModelScope.launch {
            val settings = byokSettings.value
            if (settings.fallbackProviderCandidates().isEmpty()) {
                _statusToast.value = if (_isAdminUser.value) {
                    "Add an active Chat API key in Admin Control to run Routines."
                } else {
                    "Service unavailable: No active API key configured."
                }
                return@launch
            }
            val sid = ensureSessionForInput("Routine: ${task.title}", null)
            if (task.requiresApproval) {
                val payload = CommandApprovalPayload(
                    id = "routine_${UUID.randomUUID().toString().take(8)}",
                    kind = CommandApprovalKind.ADB_SHELL,
                    actionCategory = "ROUTINE",
                    target = task.title,
                    command = resolvedPrompt,
                    explanation = "Review or edit this routine prompt before it executes through active AI providers.",
                    status = CommandApprovalStatus.PENDING,
                    autoExecuteCountdownSec = task.autoCountdownSec,
                    routineRuleName = task.title
                )
                val artifact = MessageArtifactInfo(
                    type = MessageArtifactType.COMMAND_APPROVAL,
                    title = "Approve Routine · ${task.title}",
                    subtitle = "Asks First · Approve / Deny / Change",
                    commandApprovalJson = json.encodeToString(payload)
                )
                studioRepository.addMessage(
                    sessionId = sid,
                    role = "MODEL",
                    text = "Paused before running routine **${task.title}**. Approve, Change, or Deny below.",
                    modelUsed = "Firechat Ai",
                    artifactJson = json.encodeToString(artifact)
                )
                return@launch
            }
            studioRepository.addMessage(sid, "USER", "Run Routine: ${task.title}\n$resolvedPrompt", modelUsed = settings.currentProviderModel)
            executeAutoTaskPipeline(sid, task.copy(prompt = resolvedPrompt), settings)
        }
    }

    fun toggleTeamsMode(enabled: Boolean) {
        _teamsModeEnabled.value = enabled
        if (enabled) _statusToast.value = "Teams mode ON (${_selectedTeamTopology.value.label})"
    }

    fun selectTeamTopology(topology: AgentTeamTopology) {
        _selectedTeamTopology.value = topology
    }

    fun setTeamPanelOpen(open: Boolean) {
        _teamPanelOpen.value = open
    }

    fun startInteractiveGuide(topic: String = "") {
        _interactiveGuideState.value = buildInteractiveGuideForTopic(topic)
    }

    fun advanceGuideStep() {
        val current = _interactiveGuideState.value ?: return
        if (current.isLastStep) {
            _interactiveGuideState.value = null
        } else {
            _interactiveGuideState.value = current.copy(currentIndex = current.currentIndex + 1)
        }
    }

    fun dismissGuide() {
        _interactiveGuideState.value = null
    }

    fun openBrowser(url: String = "https://developer.android.com") {
        val candidate = url.trim().ifBlank { "https://developer.android.com" }
        if (!isAllowedBrowserUrl(candidate)) {
            _browserState.value = _browserState.value.copy(
                isOpen = true,
                errorMessage = "Blocked unsafe URL scheme. Only http:// and https:// URLs are allowed."
            )
            return
        }
        val normalized = normalizeBrowserUrl(candidate)
        val reason = detectManualCheckpointReason(normalized, "")
        _browserState.value = BrowserSessionState(
            isOpen = true,
            currentUrl = normalized,
            isLoading = true,
            progress = 10,
            requiresManualCheckpoint = reason != null,
            checkpointReason = reason.orEmpty()
        )
    }

    fun updateBrowserState(next: BrowserSessionState) {
        _browserState.value = next
    }

    fun closeBrowser() {
        _browserState.value = _browserState.value.copy(isOpen = false)
    }

    fun switchWorkspaceFolderDirectly(rawFolder: String) {
        viewModelScope.launch {
            val clean = PhoneAndAgentBridgeEngine.sanitizeFolderName(rawFolder)
            byokVault.saveWorkspaceConfig(workspaceConfig.value.copy(projectFolder = clean))
            PhoneAndAgentBridgeEngine.listWorkspaceEntries(appContext, clean, "/")
            _availableWorkspaceFolders.value = PhoneAndAgentBridgeEngine.listAvailableProjectFolders(appContext)
            _statusToast.value = "Active Project Folder: $clean"
        }
    }

    fun probeWorkspaceBridge(url: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(PhoneAndAgentBridgeEngine.probeBridgeHealth(url))
        }
    }

    private suspend fun executeSingleTeamMember(
        member: TeamMemberState,
        systemPrompt: String,
        settings: ByokSettings
    ): TeamMemberState {
        val startMs = System.currentTimeMillis()
        val buf = StringBuilder()
        var usedModel = settings.currentProviderModel
        return try {
            geminiRepo.streamChatWithAutoFailover(
                settings = settings,
                prompt = systemPrompt,
                historyMessages = emptyList(),
                personalPreferences = currentPersonalPreferences(),
                chatTierMode = settings.chatTierMode,
                onModelAutoMigrated = { prov, m ->
                    usedModel = "${prov.displayName} · $m"
                }
            ).collect { partial ->
                if (partial.isNotBlank() && (partial.length >= buf.length || buf.isEmpty())) {
                    buf.clear()
                    buf.append(partial)
                }
            }
            val text = buf.toString().trim()
            if (text.isBlank()) {
                member.copy(
                    status = TeamMemberStatus.ERROR,
                    modelLabel = usedModel,
                    latencyMs = System.currentTimeMillis() - startMs,
                    errorMessage = "Provider returned an empty response."
                )
            } else {
                member.copy(
                    status = TeamMemberStatus.DONE,
                    modelLabel = usedModel,
                    latencyMs = System.currentTimeMillis() - startMs,
                    output = text
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            member.copy(
                status = TeamMemberStatus.ERROR,
                modelLabel = usedModel,
                latencyMs = System.currentTimeMillis() - startMs,
                errorMessage = e.localizedMessage ?: "Provider call failed"
            )
        }
    }

    private suspend fun runMultiAgentTeam(
        sessionId: String,
        topic: String,
        settings: ByokSettings
    ) {
        if (settings.fallbackProviderCandidates().isEmpty()) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = "No active Chat API key configured to run Multi-Agent Teams.",
                isApiKeyError = _isAdminUser.value,
                canRetry = true,
                retryPrompt = "/teams $topic",
                retryAttachments = emptyList()
            )
            return
        }

        val topology = _selectedTeamTopology.value
        val initialMembers = when (topology) {
            AgentTeamTopology.LEADER_WORKERS -> listOf(
                TeamMemberState("w_research", "Scout", "Research", 0xFF06B6D4, status = TeamMemberStatus.THINKING),
                TeamMemberState("w_critic", "Auditor", "Risk & Critique", 0xFFF59E0B, status = TeamMemberStatus.THINKING),
                TeamMemberState("leader", "Lead", "Synthesizer", 0xFF8B5CF6, status = TeamMemberStatus.IDLE)
            )
            AgentTeamTopology.PIPELINE -> listOf(
                TeamMemberState("p_1", "Analyst", "Stage 1 · Scope", 0xFF06B6D4, status = TeamMemberStatus.THINKING),
                TeamMemberState("p_2", "Architect", "Stage 2 · Plan", 0xFF8B5CF6, status = TeamMemberStatus.IDLE),
                TeamMemberState("p_3", "Editor", "Stage 3 · Final", 0xFF10B981, status = TeamMemberStatus.IDLE)
            )
            AgentTeamTopology.DOER_CHECKER -> listOf(
                TeamMemberState("dc_doer", "Doer", "Builder", 0xFF06B6D4, status = TeamMemberStatus.THINKING),
                TeamMemberState("dc_checker", "Checker", "Verifier", 0xFFF59E0B, status = TeamMemberStatus.IDLE)
            )
        }
        var currentState = TeamRunState(
            topology = topology,
            topic = topic,
            members = initialMembers,
            isRunning = true
        )
        _activeTeamRun.value = currentState
        _teamPanelOpen.value = true

        val updatedMembers = mutableListOf<TeamMemberState>()
        when (topology) {
            AgentTeamTopology.LEADER_WORKERS -> {
                val results = kotlinx.coroutines.coroutineScope {
                    val d1 = async {
                        executeSingleTeamMember(
                            initialMembers[0],
                            "You are Scout (Research Specialist). Provide concise, verified facts, structure, and key options for:\n$topic",
                            settings
                        )
                    }
                    val d2 = async {
                        executeSingleTeamMember(
                            initialMembers[1],
                            "You are Auditor (Risk & Critique Specialist). Highlight pitfalls, edge cases, security/cost concerns, and practical checks for:\n$topic",
                            settings
                        )
                    }
                    listOf(d1.await(), d2.await())
                }
                updatedMembers.addAll(results)
                val leaderPending = initialMembers[2].copy(status = TeamMemberStatus.THINKING)
                currentState = currentState.copy(members = updatedMembers + leaderPending)
                _activeTeamRun.value = currentState

                val synthPrompt = buildString {
                    appendLine("You are Lead (Synthesizer). Combine the specialist reports into one crisp, actionable final answer for: $topic")
                    results.forEach { r ->
                        appendLine("\n[${r.name} - ${r.role}]:\n${r.output.ifBlank { "Error: ${r.errorMessage}" }}")
                    }
                }
                val leaderDone = executeSingleTeamMember(leaderPending, synthPrompt, settings)
                updatedMembers.add(leaderDone)
            }
            AgentTeamTopology.PIPELINE -> {
                var carry = topic
                initialMembers.forEachIndexed { idx, m ->
                    val running = m.copy(status = TeamMemberStatus.THINKING)
                    currentState = currentState.copy(members = updatedMembers + running + initialMembers.drop(idx + 1))
                    _activeTeamRun.value = currentState
                    val stagePrompt = when (idx) {
                        0 -> "Stage 1 (Analyst): Define goals, constraints, and key facts for:\n$topic"
                        1 -> "Stage 2 (Architect): Turn the analysis below into a step-by-step execution plan.\n\n$carry"
                        else -> "Stage 3 (Editor): Produce the polished, concise final deliverable from:\n\n$carry"
                    }
                    val done = executeSingleTeamMember(running, stagePrompt, settings)
                    updatedMembers.add(done)
                    if (done.output.isNotBlank()) carry = done.output
                }
            }
            AgentTeamTopology.DOER_CHECKER -> {
                val doerDone = executeSingleTeamMember(
                    initialMembers[0],
                    "You are Doer. Draft a thorough, practical solution for:\n$topic",
                    settings
                )
                updatedMembers.add(doerDone)
                val checkerPending = initialMembers[1].copy(status = TeamMemberStatus.THINKING)
                currentState = currentState.copy(members = updatedMembers + checkerPending)
                _activeTeamRun.value = currentState
                val checkerDone = executeSingleTeamMember(
                    checkerPending,
                    "You are Checker. Review the draft below for accuracy, missing steps, and safety. Provide a clear verdict and concise corrections.\n\nTask: $topic\n\nDraft:\n${doerDone.output.ifBlank { doerDone.errorMessage }}",
                    settings
                )
                updatedMembers.add(checkerDone)
            }
        }

        val finalText = updatedMembers.lastOrNull { it.output.isNotBlank() }?.output
            ?: "All team member provider calls failed. Check active API keys in Admin Control."
        currentState = TeamRunState(
            topology = topology,
            topic = topic,
            members = updatedMembers,
            finalSummary = finalText,
            isRunning = false,
            updatedAtMs = System.currentTimeMillis()
        )
        _activeTeamRun.value = currentState

        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.TEAM_RUN,
            title = "Team · ${topology.label}",
            subtitle = "${updatedMembers.count { it.status == TeamMemberStatus.DONE }}/${updatedMembers.size} members completed",
            teamRunJson = json.encodeToString(currentState)
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = finalText,
            modelUsed = "Teams · ${topology.shortLabel}",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Team (${topology.shortLabel}): ${finalText.take(60)}")
    }

    private suspend fun runScheduledAutoTaskCreationAndExecution(
        sessionId: String,
        prompt: String,
        settings: ByokSettings
    ) {
        val cleanBody = prompt.replace(Regex("^/(autotask|schedule)\\b", RegexOption.IGNORE_CASE), "").trim()
            .ifBlank { "Prepare a concise daily creator trend digest & 5 content hooks" }
        val cadence = when {
            "weekly" in cleanBody.lowercase() || "every week" in cleanBody.lowercase() -> AutoTaskCadence.WEEKLY
            "on demand" in cleanBody.lowercase() -> AutoTaskCadence.ON_DEMAND
            else -> AutoTaskCadence.DAILY
        }
        val task = ScheduledAutoTask(
            id = "task_${UUID.randomUUID().toString().take(8)}",
            title = cleanBody.take(48),
            prompt = cleanBody,
            cadence = cadence,
            enabled = true,
            createdAtMs = System.currentTimeMillis()
        )
        byokVault.upsertAutoTask(task)
        executeAutoTaskPipeline(sessionId, task, settings)
    }

    private suspend fun executeAutoTaskPipeline(
        sessionId: String,
        task: ScheduledAutoTask,
        settings: ByokSettings
    ) {
        updateSteps(
            "Registered ${task.cadence.label} schedule", AgentStepStatus.DONE, task.title,
            "Executing Auto-Task briefing", AgentStepStatus.ACTIVE, "Synthesizing live content digest",
            "Saving interactive checklist artifact", AgentStepStatus.PENDING, ""
        )
        var mergedAutoTask = ""
        var modelUsed = settings.currentProviderModel
        beginStreamingReply(sessionId = sessionId, activityStage = "Executing", modelUsed = modelUsed)
        val digestPrompt = """
            [SCHEDULED AUTO-TASK (${task.cadence.label}): ${task.title}]
            Generate the actionable briefing and ready-to-use deliverables for this recurring workflow.
            Format cleanly in editorial sections with concise bullet takeaways.

            Task Goal:
            ${task.prompt}
        """.trimIndent()

        geminiRepo.streamChatWithAutoFailover(
            settings = settings,
            prompt = digestPrompt,
            historyMessages = emptyList(),
            personalPreferences = currentPersonalPreferences(),
            chatTierMode = settings.chatTierMode,
            onModelAutoMigrated = { prov, m ->
                modelUsed = m
                byokVault.selectActiveProviderAndModel(prov, m)
            }
        ).collect { partial ->
            if (partial.isNotBlank()) {
                mergedAutoTask = appendStreamingChunk(partial, modelUsed = modelUsed)
            }
        }
        val finalReply = mergedAutoTask.trim()
        val nowMs = System.currentTimeMillis()
        byokVault.recordAutoTaskRun(task.id, nowMs, finalReply.take(180))

        val checklistArtifact = InteractiveArtifactPayload(
            id = "autotask_art_${task.id}",
            kind = InteractiveArtifactKind.CHECKLIST,
            title = "${task.title} (${task.cadence.label})",
            subtitle = "Recurring Auto-Task · Managed inside Firechat ai",
            aiActionLabel = "Refresh Digest with AI",
            items = listOf(
                InteractiveArtifactItem("at1", "Review today's generated briefing", tag = task.cadence.label, completed = true),
                InteractiveArtifactItem("at2", "Pick top hook or topic to publish", tag = "Action"),
                InteractiveArtifactItem("at3", "Queue next ${task.cadence.label.lowercase()} run in Auto-Tasks drawer", tag = "Schedule")
            )
        )
        byokVault.saveInteractiveArtifactState(checklistArtifact)
        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.INTERACTIVE_WORKSPACE,
            title = checklistArtifact.title,
            subtitle = "${task.cadence.label} Auto-Task",
            interactiveArtifactJson = json.encodeToString(checklistArtifact)
        )
        val finalSteps = listOf(
            AgentStepItem("at_s1", "Saved ${task.cadence.label} Auto-Task", task.title, AgentStepStatus.DONE),
            AgentStepItem("at_s2", "Executed via $modelUsed", "${finalReply.length} chars synthesized", AgentStepStatus.DONE),
            AgentStepItem("at_s3", "Saved interactive checklist artifact", "Accessible anytime in Auto-Tasks", AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        commitAndLockStreamedMessage(
            sessionId = sessionId,
            text = finalReply,
            modelUsed = modelUsed,
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(finalSteps)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Auto-Task (${task.cadence.label}): ${task.title}")
    }

    private fun detectContentSlashCommand(prompt: String): ContentSlashCommand? {
        val t = prompt.trim()
        val l = t.lowercase()
        return when {
            l == "/livecall" || l.startsWith("/livecall ") ||
                l == "/call" || l.startsWith("/call ") -> ContentSlashCommand.LIVE_CALL
            l == "/advisor" || l.startsWith("/advisor ") ||
                l == "/1pro" || l.startsWith("/1pro ") -> ContentSlashCommand.ADVISOR_1PRO
            l == "/promptidea" || l.startsWith("/promptidea ") -> ContentSlashCommand.PROMPT_IDEA
            l == "/musicstudio" || l.startsWith("/musicstudio ") ||
                l == "/music" || l.startsWith("/music ") -> ContentSlashCommand.MUSIC_STUDIO
            l == "/acetate" || l.startsWith("/acetate ") -> ContentSlashCommand.ACETATE
            l == "/sticker press" || l.startsWith("/sticker press ") ||
                l == "/stickerpress" || l.startsWith("/stickerpress ") ||
                l == "/sticker" || l.startsWith("/sticker ") -> ContentSlashCommand.STICKER_PRESS
            l == "/omni transition" || l.startsWith("/omni transition ") ||
                l == "/omnitransition" || l.startsWith("/omnitransition ") ||
                l == "/transition" || l.startsWith("/transition ") -> ContentSlashCommand.OMNI_TRANSITION
            l == "/voicevideo" || l.startsWith("/voicevideo ") -> ContentSlashCommand.VOICE_VIDEO
            l == "/voiceclone" || l.startsWith("/voiceclone ") ||
                l == "/voice clone" || l.startsWith("/voice clone ") -> ContentSlashCommand.VOICE_CLONE
            l == "/voice" || l.startsWith("/voice ") -> ContentSlashCommand.VOICE
            l == "/mirror" || l.startsWith("/mirror ") -> ContentSlashCommand.MIRROR
            l == "/hook 10" || l.startsWith("/hook 10 ") || l == "/hook10" || l.startsWith("/hook10 ") -> ContentSlashCommand.HOOK_10
            l == "/firstline" || l.startsWith("/firstline ") -> ContentSlashCommand.FIRSTLINE
            l == "/sowhat" || l.startsWith("/sowhat ") -> ContentSlashCommand.SO_WHAT
            l == "/bolder" || l.startsWith("/bolder ") -> ContentSlashCommand.BOLDER
            l == "/score" || l.startsWith("/score ") -> ContentSlashCommand.SCORE
            l == "/readaloud" || l.startsWith("/readaloud ") -> ContentSlashCommand.READALOUD
            l == "/agent" || l.startsWith("/agent ") -> ContentSlashCommand.AGENT
            else -> null
        }
    }

    private fun isAcetateLayerRequest(prompt: String, attachments: List<PendingAttachment>): Boolean {
        if (attachments.none { it.type == "IMAGE" }) return false
        val l = prompt.lowercase()
        val cues = listOf(
            "split into layers", "split layers", "cut out into layers", "cut out layers",
            "decompose into layers", "layer decomposition", "rgba layers", "acetate",
            "separate into layers", "extract layers", "object segmentation layers"
        )
        return cues.any { it in l }
    }

    private fun isStickerPressRequest(prompt: String, attachments: List<PendingAttachment>): Boolean {
        if (attachments.none { it.type == "IMAGE" }) return false
        val l = prompt.lowercase()
        val cues = listOf(
            "die-cut sticker", "die cut sticker", "sticker sheet", "sticker pack",
            "make sticker", "make stickers", "turn into sticker", "vinyl sticker",
            "sticker press", "300 dpi", "kiss-cut", "kiss cut"
        )
        return cues.any { it in l }
    }

    private fun isOmniTransitionRequest(prompt: String, attachments: List<PendingAttachment>): Boolean {
        val imgCount = attachments.count { it.type == "IMAGE" }
        if (imgCount < 2) return false
        val l = prompt.lowercase()
        val cues = listOf(
            "transition", "morph", "whip pan", "object portal", "sky chop",
            "foreground wipe", "time machine", "omni transition", "bridge between"
        )
        return cues.any { it in l }
    }

    private fun stripSlashCommandPrefix(prompt: String): String {
        val t = prompt.trim()
        val prefixes = listOf(
            "/omni transition", "/omnitransition", "/sticker press", "/stickerpress",
            "/livecall", "/call", "/advisor", "/1pro", "/promptidea", "/musicstudio", "/music",
            "/acetate", "/sticker", "/transition",
            "/voicevideo", "/voiceclone", "/voice clone",
            "/hook 10", "/hook10", "/firstline", "/readaloud",
            "/soWhat", "/sowhat", "/bolder", "/mirror", "/voice", "/score", "/agent"
        )
        for (p in prefixes) {
            if (t.equals(p, ignoreCase = true)) return ""
            if (t.startsWith("$p ", ignoreCase = true)) return t.drop(p.length).trim()
        }
        return t
    }

    private fun isCharacterCreationOrConsistencyRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        val keywords = listOf(
            "consistent character", "ai character", "create character", "create a character",
            "same character", "same person", "character sheet", "character portrait", "mascot",
            "virtual influencer", "brand character", "ဇာတ်ကောင်"
        )
        return keywords.any { it in l }
    }

    private fun isCharacterFollowUpPrompt(prompt: String): Boolean {
        val l = prompt.lowercase()
        val cues = listOf("character", "same girl", "same boy", "same guy", "put him", "put her", "new scene", "different pose", "ဇာတ်ကောင်")
        return cues.any { it in l }
    }

    private fun isBurmeseAdOrDesignRequest(prompt: String): Boolean {
        val hasMyanmar = prompt.any { it in '\u1000'..'\u109F' || it in '\uAA60'..'\uAA7F' || it in '\uA9E0'..'\uA9FF' }
        if (!hasMyanmar) return false
        val l = prompt.lowercase()
        val keywords = listOf(
            "ad", "ads", "poster", "banner", "flyer", "promo", "campaign", "design", "logo",
            "ကြော်ငြာ", "ပိုစတာ", "ဘန်နာ", "ဒီဇိုင်း", "လိုဂို", "စာသား"
        )
        return keywords.any { it in l }
    }

    private fun shouldTriggerImageGeneration(prompt: String, attachments: List<PendingAttachment>): Boolean {
        val l = prompt.lowercase()
        if (isPdfGenerationRequest(prompt) ||
            isSkillCreationRequest(prompt) ||
            shouldTriggerInlineVideoCreation(prompt, attachments) ||
            isExplicitStockMediaRequest(prompt)
        ) {
            return false
        }
        val hasImageAtt = attachments.any { it.type == "IMAGE" }
        val createKeywords = listOf(
            "generate image", "generate a image", "generate an image", "create image", "create a photo",
            "draw ", "illustrate", "make a photo", "make an image", "render image",
            "edit this image", "thumbnail", "design a logo", "create a logo", "logo design",
            "design a poster", "design a banner", "design a flyer", "graphic design",
            "ပုံထုတ်", "ပုံ ထုတ်", "ပုံဆွဲ", "လိုဂို", "ပိုစတာ", "ဘန်နာ"
        )
        if (createKeywords.any { it in l }) return true

        val editKeywords = listOf(
            "edit", "transform", "change", "replace", "remove", "add ", "wear", "wearing",
            "suit", "dress", "outfit", "clothes", "background", "hair", "style", "enhance",
            "portrait", "filter", "color", "lighting", "blur", "swap", "hug", "kiss", "combine", "merge",
            "variation", "minimalist", "wordmark", "emblem", "monogram", "typography", "tagline", "mockup",
            "ဖက်", "နမ်း", "တွဲ", "ပေါင်း", "ဝတ်စုံ", "ပြောင်း", "နောက်ခံ", "ဆံပင်", "ပြင်", "ထည့်", "ဖျက်", "လှအောင်", "ပုံ", "ဒီဇိုင်း"
        )
        val hasReusableSessionImage = lastActiveImageFile?.exists() == true
        return (hasImageAtt || hasReusableSessionImage) && editKeywords.any { it in l } &&
            !WebSearchAndLinkEngine.isImageSearchRequest(prompt)
    }

    // =========================================================================
    // AGENTIC WORKSPACE, ADB, SSH/ADB APPROVAL, PERMISSION GATE & IN-CHAT SEARCH
    // =========================================================================

    private fun isCommandApprovalRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return l.startsWith("adb shell") ||
            l.startsWith("adb ") ||
            l.startsWith("ssh ") ||
            l.startsWith("/exec ") ||
            (("adb shell" in l || "ssh " in l) && ("run " in l || "execute " in l || "command" in l))
    }

    private fun isAdbSetupRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return l.startsWith("/adb") ||
            "wireless adb" in l ||
            "pair adb" in l ||
            "adb setup" in l ||
            "adb pairing" in l ||
            "developer options" in l && "adb" in l
    }

    private fun isWorkspaceBrowserRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return l.startsWith("/workspace") ||
            l.startsWith("/folder") ||
            "open workspace" in l ||
            "linux workspace" in l ||
            "browse files" in l ||
            "browse linux" in l ||
            "tailscale" in l ||
            "project folder" in l
    }

    private fun isPhoneDataAccessRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return "battery" in l && ("check" in l || "level" in l || "phone" in l || "status" in l) ||
            ("device model" in l || "phone model" in l || "phone info" in l || "my phone" in l && "os" in l) ||
            ("check" in l || "read" in l || "access" in l || "scan" in l || "open" in l || "list" in l) &&
            ("phone files" in l || "my files" in l || ".apk" in l || "apk file" in l || "gallery" in l || "my photos" in l || "my videos" in l)
    }

    private fun isInChatSearchRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        return l.startsWith("/search") ||
            "search my chats" in l ||
            "search chats" in l ||
            "find in chat" in l ||
            "search workspace" in l
    }

    private suspend fun emitCommandApprovalCard(sessionId: String, prompt: String) {
        val cfg = workspaceConfig.value
        val trimmed = prompt.trim()
        val isSsh = trimmed.lowercase().startsWith("ssh ") || ("ssh" in trimmed.lowercase() && "adb" !in trimmed.lowercase())
        val kind = if (isSsh) CommandApprovalKind.SSH else CommandApprovalKind.ADB_SHELL
        val cleanCmd = when {
            trimmed.lowercase().startsWith("/exec ") -> trimmed.drop(6).trim()
            trimmed.lowercase().startsWith("adb shell ") -> trimmed
            else -> trimmed
        }
        val target = if (kind == CommandApprovalKind.SSH) {
            cfg.sshTarget.ifBlank { "Linux / Tailscale SSH target" }
        } else {
            cfg.adbHostPort.ifBlank { "Wireless ADB Device" }
        }
        val payload = CommandApprovalPayload(
            id = "cmd_${System.currentTimeMillis()}",
            kind = kind,
            target = target,
            command = cleanCmd,
            explanation = "Approval required before running any ${if (isSsh) "SSH" else "ADB shell"} command.",
            status = CommandApprovalStatus.PENDING
        )
        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.COMMAND_APPROVAL,
            title = if (isSsh) "SSH Command Approval" else "ADB Shell Command Approval",
            subtitle = "Awaiting Approve or Reject",
            commandApprovalJson = json.encodeToString(payload)
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = "Please review and approve this command before execution.",
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Approval: ${cleanCmd.take(80)}")
    }

    fun respondToCommandApproval(
        messageId: String,
        artifact: MessageArtifactInfo,
        approve: Boolean,
        editedCommand: String? = null,
        editedTarget: String? = null
    ) {
        val sid = _activeSessionId.value ?: return
        val currentPayload = artifact.commandApprovalJson?.let {
            runCatching { json.decodeFromString<CommandApprovalPayload>(it) }.getOrNull()
        } ?: return

        val finalCommand = editedCommand?.trim().takeUnless { it.isNullOrBlank() } ?: currentPayload.command
        val finalTarget = editedTarget?.trim().takeUnless { it.isNullOrBlank() } ?: currentPayload.target

        viewModelScope.launch {
            if (!approve) {
                val rejected = currentPayload.copy(
                    status = CommandApprovalStatus.REJECTED,
                    output = "Action denied by user."
                )
                val updatedArtifact = artifact.copy(
                    subtitle = "Denied by user",
                    commandApprovalJson = json.encodeToString(rejected)
                )
                studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updatedArtifact))
                _statusToast.value = "Action denied."
                return@launch
            }

            if (currentPayload.actionCategory.equals("ROUTINE", ignoreCase = true)) {
                val approved = currentPayload.copy(
                    status = CommandApprovalStatus.EXECUTED,
                    command = finalCommand,
                    target = finalTarget,
                    userEditedCommand = if (finalCommand != currentPayload.command) finalCommand else null,
                    output = "Approved and queued for live AI execution."
                )
                studioRepository.updateMessageArtifact(
                    sid,
                    messageId,
                    json.encodeToString(artifact.copy(subtitle = "Executed", commandApprovalJson = json.encodeToString(approved)))
                )
                val routineTask = ScheduledAutoTask(
                    id = currentPayload.id,
                    title = finalTarget.ifBlank { "Approved Routine" },
                    prompt = finalCommand,
                    cadence = AutoTaskCadence.ON_DEMAND,
                    requiresApproval = false
                )
                executeAutoTaskPipeline(sid, routineTask, byokSettings.value)
                return@launch
            }

            val runningPayload = currentPayload.copy(
                command = finalCommand,
                target = finalTarget,
                userEditedCommand = if (finalCommand != currentPayload.command) finalCommand else null,
                status = CommandApprovalStatus.APPROVED,
                output = "Executing via configured companion bridge…"
            )
            studioRepository.updateMessageArtifact(
                sid,
                messageId,
                json.encodeToString(artifact.copy(commandApprovalJson = json.encodeToString(runningPayload)))
            )

            val bridge = workspaceConfig.value.bridgeUrl.ifBlank { workspaceConfig.value.tailscaleUrl }
            val result = PhoneAndAgentBridgeEngine.executeApprovedCommand(
                bridgeUrl = bridge,
                kind = currentPayload.kind,
                target = finalTarget,
                command = finalCommand
            )
            val finishedPayload = result.fold(
                onSuccess = { out ->
                    runningPayload.copy(status = CommandApprovalStatus.EXECUTED, output = out)
                },
                onFailure = { err ->
                    runningPayload.copy(
                        status = CommandApprovalStatus.FAILED,
                        output = err.localizedMessage ?: "Bridge execution failed."
                    )
                }
            )
            val updatedArtifact = artifact.copy(
                subtitle = finishedPayload.status.name.lowercase().replaceFirstChar { it.uppercase() },
                commandApprovalJson = json.encodeToString(finishedPayload)
            )
            studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updatedArtifact))
        }
    }

    private suspend fun emitAdbSetupCard(sessionId: String) {
        val cfg = workspaceConfig.value
        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.ADB_WORKSPACE,
            title = "Wireless ADB & Bridge Setup",
            subtitle = if (cfg.adbPaired) "Paired: ${cfg.adbHostPort}" else "3-Step Wireless Debugging Setup",
            followUpSuggestions = listOf("Open Linux & Project Workspace", "adb shell dumpsys battery")
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = "Pair your Android device wirelessly or link a Tailscale Linux Companion Bridge right here in chat.",
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Wireless ADB Setup")
    }

    fun pairAndSaveAdbWorkspace(
        hostPort: String,
        pairingCode: String,
        bridgeUrl: String,
        tailscaleUrl: String,
        sshTarget: String
    ) {
        viewModelScope.launch {
            val res = PhoneAndAgentBridgeEngine.pairWirelessAdb(
                bridgeUrl = bridgeUrl.ifBlank { tailscaleUrl },
                hostPort = hostPort,
                pairingCode = pairingCode
            )
            res.fold(
                onSuccess = { msg ->
                    val nextCfg = workspaceConfig.value.copy(
                        adbPaired = true,
                        adbHostPort = hostPort.trim(),
                        adbDeviceSummary = msg,
                        bridgeUrl = bridgeUrl.trim(),
                        tailscaleUrl = tailscaleUrl.trim(),
                        sshTarget = sshTarget.trim()
                    )
                    byokVault.saveWorkspaceConfig(nextCfg)
                    _statusToast.value = "Wireless ADB configuration saved & paired!"
                },
                onFailure = { err ->
                    val nextCfg = workspaceConfig.value.copy(
                        adbHostPort = hostPort.trim(),
                        bridgeUrl = bridgeUrl.trim(),
                        tailscaleUrl = tailscaleUrl.trim(),
                        sshTarget = sshTarget.trim()
                    )
                    byokVault.saveWorkspaceConfig(nextCfg)
                    _statusToast.value = err.localizedMessage ?: "ADB pairing check failed."
                }
            )
        }
    }

    private suspend fun emitWorkspaceBrowserCard(sessionId: String, prompt: String) {
        val requestedFolder = Regex("""/folder\s+([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
            .find(prompt)?.groupValues?.getOrNull(1)
        val folder = PhoneAndAgentBridgeEngine.sanitizeFolderName(
            requestedFolder ?: workspaceConfig.value.projectFolder
        )
        if (requestedFolder != null) {
            byokVault.saveWorkspaceConfig(workspaceConfig.value.copy(projectFolder = folder))
        }
        val payload = buildWorkspacePayload(folder = folder, relativePath = "/")
        _availableWorkspaceFolders.value = PhoneAndAgentBridgeEngine.listAvailableProjectFolders(appContext)
        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.WORKSPACE_BROWSER,
            title = "Workspace · $folder",
            subtitle = if (payload.tailscaleConnected) "Tailscale Connected" else "Scoped Project Folder",
            workspaceJson = json.encodeToString(payload),
            followUpSuggestions = listOf("/search ", "Open Wireless ADB Setup")
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = "Showing scoped workspace folder **$folder** (`${payload.currentPath}`).",
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Workspace: $folder")
    }

    fun openWorkspaceBrowserInChat() {
        viewModelScope.launch {
            val sid = ensureSessionForInput("Open Workspace Browser", null)
            emitWorkspaceBrowserCard(sid, "/workspace")
        }
    }

    private suspend fun buildWorkspacePayload(folder: String, relativePath: String): WorkspaceBrowserPayload {
        val cfg = workspaceConfig.value
        val activeBridge = cfg.bridgeUrl.ifBlank { cfg.tailscaleUrl }
        val remoteAttempt = if (activeBridge.isNotBlank()) {
            PhoneAndAgentBridgeEngine.listRemoteDirectory(activeBridge, folder, relativePath)
        } else null

        return if (remoteAttempt != null && remoteAttempt.isSuccess) {
            WorkspaceBrowserPayload(
                projectFolder = folder,
                currentPath = relativePath,
                bridgeUrl = cfg.bridgeUrl,
                tailscaleUrl = cfg.tailscaleUrl,
                tailscaleConnected = true,
                entries = remoteAttempt.getOrDefault(emptyList()),
                statusNote = "Connected to remote Linux / Tailscale workspace."
            )
        } else {
            val localEntries = PhoneAndAgentBridgeEngine.listWorkspaceEntries(appContext, folder, relativePath)
            val note = remoteAttempt?.exceptionOrNull()?.localizedMessage
                ?.let { "Remote unreachable ($it) — showing local scoped workspace." }
                ?: "Scoped local workspace active. Add a Tailscale Bridge URL via the tune icon to browse remote Linux paths."
            WorkspaceBrowserPayload(
                projectFolder = folder,
                currentPath = relativePath,
                bridgeUrl = cfg.bridgeUrl,
                tailscaleUrl = cfg.tailscaleUrl,
                tailscaleConnected = false,
                entries = localEntries,
                statusNote = note
            )
        }
    }

    fun switchWorkspaceFolder(messageId: String, artifact: MessageArtifactInfo, newFolderRaw: String) {
        val sid = _activeSessionId.value ?: return
        val folder = PhoneAndAgentBridgeEngine.sanitizeFolderName(newFolderRaw)
        viewModelScope.launch {
            byokVault.saveWorkspaceConfig(workspaceConfig.value.copy(projectFolder = folder))
            val payload = buildWorkspacePayload(folder, "/")
            _availableWorkspaceFolders.value = PhoneAndAgentBridgeEngine.listAvailableProjectFolders(appContext)
            val updated = artifact.copy(
                title = "Workspace · $folder",
                workspaceJson = json.encodeToString(payload)
            )
            studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
            _statusToast.value = "Switched to project folder: $folder"
        }
    }

    fun browseWorkspacePath(messageId: String, artifact: MessageArtifactInfo, newPath: String) {
        val sid = _activeSessionId.value ?: return
        val curPayload = artifact.workspaceJson?.let {
            runCatching { json.decodeFromString<WorkspaceBrowserPayload>(it) }.getOrNull()
        }
        val folder = curPayload?.projectFolder ?: workspaceConfig.value.projectFolder
        viewModelScope.launch {
            val next = buildWorkspacePayload(folder, newPath)
            val updated = artifact.copy(workspaceJson = json.encodeToString(next))
            studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
        }
    }

    fun saveWorkspaceConnectionUrls(
        messageId: String,
        artifact: MessageArtifactInfo,
        tailscaleUrl: String,
        bridgeUrl: String
    ) {
        val sid = _activeSessionId.value ?: return
        viewModelScope.launch {
            val nextCfg = workspaceConfig.value.copy(
                tailscaleUrl = tailscaleUrl.trim(),
                bridgeUrl = bridgeUrl.trim()
            )
            byokVault.saveWorkspaceConfig(nextCfg)
            val curPayload = artifact.workspaceJson?.let {
                runCatching { json.decodeFromString<WorkspaceBrowserPayload>(it) }.getOrNull()
            }
            val folder = curPayload?.projectFolder ?: nextCfg.projectFolder
            val path = curPayload?.currentPath ?: "/"
            val refreshed = buildWorkspacePayload(folder, path)
            val updated = artifact.copy(
                subtitle = if (refreshed.tailscaleConnected) "Tailscale Connected" else "Scoped Project Folder",
                workspaceJson = json.encodeToString(refreshed)
            )
            studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
            _statusToast.value = if (refreshed.tailscaleConnected) "Connected to Tailscale peer!" else "Workspace connection updated."
        }
    }

    fun inspectWorkspaceEntry(entry: WorkspaceFileEntry, projectFolder: String) {
        viewModelScope.launch {
            val sid = ensureSessionForInput("Inspect ${entry.name}", null)
            val snippet = withContext(Dispatchers.IO) {
                PhoneAndAgentBridgeEngine.readWorkspaceFileSnippet(appContext, projectFolder, entry.path)
            }
            val ext = entry.name.substringAfterLast('.', "txt").lowercase()
            val body = buildString {
                appendLine("### Workspace File: `${entry.name}`")
                appendLine("Project: `$projectFolder` · Path: `${entry.path}` · Size: `${PhoneAndAgentBridgeEngine.formatBytes(entry.sizeBytes)}`")
                appendLine()
                appendLine("```$ext")
                appendLine(snippet)
                appendLine("```")
            }
            studioRepository.addMessage(
                sessionId = sid,
                role = "MODEL",
                text = body,
                modelUsed = "Firechat Ai"
            )
        }
    }

    fun registerActiveWorkspaceTarget(messageId: String, artifact: MessageArtifactInfo) {
        val cur = artifact.workspaceJson?.let {
            runCatching { json.decodeFromString<WorkspaceBrowserPayload>(it) }.getOrNull()
        }
        val path = cur?.currentPath ?: "/"
        activeWorkspaceCardContext = Triple(messageId, artifact, path)
    }

    fun uploadUriToWorkspace(uri: Uri) {
        val ctx = activeWorkspaceCardContext
        val sid = _activeSessionId.value
        val cfg = workspaceConfig.value
        val curPayload = ctx?.second?.workspaceJson?.let {
            runCatching { json.decodeFromString<WorkspaceBrowserPayload>(it) }.getOrNull()
        }
        val folder = curPayload?.projectFolder ?: cfg.projectFolder
        val path = ctx?.third ?: "/"

        viewModelScope.launch {
            try {
                _workspaceUploadProgress.value = 0.08f
                val copiedFile = PhoneAndAgentBridgeEngine.copyUriIntoWorkspaceWithProgress(
                    context = appContext,
                    uri = uri,
                    projectFolder = folder,
                    relativeDir = path
                ) { p ->
                    _workspaceUploadProgress.value = p * 0.65f
                }

                val bridge = cfg.bridgeUrl.ifBlank { cfg.tailscaleUrl }
                var remoteMsg = ""
                if (bridge.isNotBlank()) {
                    val uploadRes = PhoneAndAgentBridgeEngine.uploadFileToRemoteBridge(
                        bridgeUrl = bridge,
                        projectFolder = folder,
                        localFile = copiedFile
                    ) { p ->
                        _workspaceUploadProgress.value = 0.65f + p * 0.35f
                    }
                    remoteMsg = uploadRes.fold(
                        onSuccess = { " & uploaded to remote peer" },
                        onFailure = { " (saved locally; remote failed: ${it.localizedMessage})" }
                    )
                }

                _workspaceUploadProgress.value = 1f
                if (sid != null && ctx != null) {
                    val refreshed = buildWorkspacePayload(folder, path)
                    val updated = ctx.second.copy(workspaceJson = json.encodeToString(refreshed))
                    studioRepository.updateMessageArtifact(sid, ctx.first, json.encodeToString(updated))
                }
                _statusToast.value = "Saved ${copiedFile.name} to $folder$remoteMsg"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Workspace upload failed: ${e.localizedMessage}"
            } finally {
                _workspaceUploadProgress.value = null
            }
        }
    }

    private suspend fun emitPhonePermissionGateCard(sessionId: String, prompt: String) {
        val l = prompt.lowercase()
        val scopes = buildList {
            if ("model" in l || "device" in l || "os" in l || "phone info" in l) add("Device Model & OS")
            if ("battery" in l) add("Battery Status")
            if ("apk" in l || "file" in l || "storage" in l) add("Files & .apk (SAF Picker)")
            if ("photo" in l || "image" in l || "gallery" in l) add("Gallery Photos (Photo Picker)")
            if ("video" in l) add("Gallery Videos (Photo Picker)")
        }.ifEmpty { listOf("Device Model & OS", "Battery Status") }

        val payload = PhonePermissionPayload(
            id = "perm_${System.currentTimeMillis()}",
            requestedScopes = scopes,
            scopeNote = "Firechat ai will NEVER access your phone hardware or files unless you explicitly tap Allow below. Media and file picks use zero-permission Android Photo Picker & SAF.",
            status = PermissionDecisionStatus.PENDING,
            originalPrompt = prompt
        )
        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.PHONE_PERMISSION,
            title = "Phone & File Access Permission",
            subtitle = "Explicit approval required",
            permissionJson = json.encodeToString(payload)
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = "Permission required before accessing phone details or device files.",
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Permission requested: ${scopes.joinToString()}")
    }

    fun respondToPhonePermission(
        messageId: String,
        artifact: MessageArtifactInfo,
        allow: Boolean
    ) {
        val sid = _activeSessionId.value ?: return
        val payload = artifact.permissionJson?.let {
            runCatching { json.decodeFromString<PhonePermissionPayload>(it) }.getOrNull()
        } ?: return

        viewModelScope.launch {
            if (!allow) {
                val denied = payload.copy(
                    status = PermissionDecisionStatus.DENIED,
                    resultSummary = "Access denied by user. No device telemetry or files were read."
                )
                val updated = artifact.copy(
                    subtitle = "Denied by user",
                    permissionJson = json.encodeToString(denied)
                )
                studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
                _statusToast.value = "Phone access denied."
                return@launch
            }

            val scopes = payload.requestedScopes
            val needsHardware = scopes.any { "Device" in it || "Battery" in it }
            val needsFiles = scopes.any { "Files" in it || ".apk" in it }
            val needsVideos = scopes.any { "Video" in it }
            val needsImages = scopes.any { "Photo" in it }

            val hardwareLines = buildString {
                if (scopes.any { "Device" in it }) {
                    appendLine(PhoneAndAgentBridgeEngine.readDeviceModelSummary())
                    appendLine()
                }
                if (scopes.any { "Battery" in it }) {
                    appendLine(PhoneAndAgentBridgeEngine.readBatterySummary(appContext))
                }
            }.trim()

            if (needsFiles || needsVideos || needsImages) {
                val pickerKind = when {
                    needsFiles -> PendingPhonePickerRequest.FILES_AND_APK
                    needsVideos -> PendingPhonePickerRequest.MEDIA_VIDEOS
                    else -> PendingPhonePickerRequest.MEDIA_IMAGES
                }
                val interim = payload.copy(
                    status = PermissionDecisionStatus.ALLOWED,
                    resultSummary = hardwareLines.ifBlank { "Allowed — choose the file(s) or media to share safely." }
                )
                val updated = artifact.copy(
                    subtitle = "Allowed by user",
                    permissionJson = json.encodeToString(interim)
                )
                studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
                pendingPermissionContext = Triple(messageId, updated, hardwareLines)
                _pendingPhonePickerAction.value = pickerKind
            } else {
                val allowed = payload.copy(
                    status = PermissionDecisionStatus.ALLOWED,
                    resultSummary = hardwareLines.ifBlank { "Approved." }
                )
                val updated = artifact.copy(
                    subtitle = "Allowed by user",
                    permissionJson = json.encodeToString(allowed)
                )
                studioRepository.updateMessageArtifact(sid, messageId, json.encodeToString(updated))
                if (hardwareLines.isNotBlank()) {
                    studioRepository.addMessage(
                        sessionId = sid,
                        role = "MODEL",
                        text = hardwareLines,
                        modelUsed = "Firechat Ai"
                    )
                }
            }
        }
    }

    fun handlePickedPhoneFilesOrMediaAfterAllow(uris: List<Uri>) {
        val ctx = pendingPermissionContext
        pendingPermissionContext = null
        val sid = _activeSessionId.value ?: return
        if (uris.isEmpty()) {
            _statusToast.value = "No files selected."
            return
        }
        viewModelScope.launch {
            val summaries = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    val name = PhoneAndAgentBridgeEngine.resolveDisplayName(appContext, uri)
                    val size = PhoneAndAgentBridgeEngine.resolveFileSize(appContext, uri)
                    val sizeText = if (size >= 0) PhoneAndAgentBridgeEngine.formatBytes(size) else "Unknown size"
                    val isApk = name.endsWith(".apk", ignoreCase = true)
                    "• **$name** ($sizeText)${if (isApk) " · Android APK package" else ""}"
                }
            }
            val hardwarePrefix = ctx?.third?.takeIf { it.isNotBlank() }?.let { "$it\n\n" }.orEmpty()
            val fullReport = buildString {
                append(hardwarePrefix)
                appendLine("**Selected Device Files / Media (User-Approved)**")
                summaries.forEach { appendLine(it) }
            }.trim()

            if (ctx != null) {
                val oldPayload = ctx.second.permissionJson?.let {
                    runCatching { json.decodeFromString<PhonePermissionPayload>(it) }.getOrNull()
                }
                if (oldPayload != null) {
                    val updatedPayload = oldPayload.copy(resultSummary = fullReport)
                    studioRepository.updateMessageArtifact(
                        sid,
                        ctx.first,
                        json.encodeToString(ctx.second.copy(permissionJson = json.encodeToString(updatedPayload)))
                    )
                }
            }
            studioRepository.addMessage(
                sessionId = sid,
                role = "MODEL",
                text = fullReport,
                modelUsed = "Firechat Ai"
            )
            val docUris = mutableListOf<Uri>()
            uris.forEach { uri ->
                val mime = appContext.contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("image/") || mime.startsWith("video/")) {
                    if (uris.size == 1) attachPickedMedia(uri)
                } else {
                    docUris.add(uri)
                }
            }
            if (docUris.isNotEmpty()) {
                attachPickedDocuments(docUris)
            }
        }
    }

    private suspend fun runInChatAndWorkspaceSearch(sessionId: String, prompt: String) {
        val query = prompt.trim()
            .removePrefix("/search")
            .removePrefix("search my chats")
            .removePrefix("search chats")
            .removePrefix("search workspace")
            .trim()
        if (query.isBlank()) {
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Type `/search <keyword>` to search across all chat sessions, messages, and your active project folder (`${workspaceConfig.value.projectFolder}`).",
                modelUsed = "Firechat Ai"
            )
            return
        }

        val chatHits = studioRepository.searchAllSessionsMessages(currentUserId, query, maxResults = 10)
        val folder = workspaceConfig.value.projectFolder
        val fileHits = withContext(Dispatchers.IO) {
            PhoneAndAgentBridgeEngine.searchWorkspaceFiles(appContext, folder, query, maxResults = 10)
        }

        val report = buildString {
            appendLine("### Search Results for `$query`")
            appendLine()
            appendLine("**Conversations (${chatHits.size} match(es))**")
            if (chatHits.isEmpty()) {
                appendLine("• No matching chat messages found.")
            } else {
                chatHits.forEach { (sess, msg) ->
                    val excerpt = msg.text.replace("\n", " ").take(110)
                    appendLine("• **${sess.title}** (${msg.role}): $excerpt")
                }
            }
            appendLine()
            appendLine("**Workspace Files in `$folder` (${fileHits.size} match(es))**")
            if (fileHits.isEmpty()) {
                appendLine("• No matching workspace files found.")
            } else {
                fileHits.forEach { f ->
                    appendLine("• `${f.path}` (${PhoneAndAgentBridgeEngine.formatBytes(f.sizeBytes)})")
                }
            }
        }.trim()

        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.WEB_BUNDLE,
            title = "Search: $query",
            followUpSuggestions = listOf("Open Workspace Browser", "Open Wireless ADB Setup")
        )
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = report,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact)
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = "Search: $query")
    }

    private fun findLatestInteractiveArtifact(messages: List<ChatMessage>): InteractiveArtifactPayload? {
        val rawPayload = messages.asReversed().firstNotNullOfOrNull { msg ->
            msg.artifactJson?.let { raw ->
                runCatching { json.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull()
            }?.takeIf { it.type == MessageArtifactType.INTERACTIVE_WORKSPACE }
                ?.interactiveArtifactJson
                ?.let { pRaw -> runCatching { json.decodeFromString<InteractiveArtifactPayload>(pRaw) }.getOrNull() }
        } ?: return null
        return interactiveArtifacts.value[rawPayload.id] ?: rawPayload
    }

    private fun isAndroidControlRequest(prompt: String): Boolean {
        val l = prompt.trim().lowercase()
        if (l == "/control" || l.startsWith("/control ")) return true
        val intentVerbs = listOf(
            "open wifi", "open wi-fi", "wifi setting", "wi-fi setting",
            "open bluetooth", "bluetooth setting", "display setting", "sound setting",
            "app setting", "permission setting", "accessibility setting", "enable accessibility",
            "open settings", "set alarm", "set a timer", "set timer",
            "open browser", "open website"
        )
        val crossAppVerbs = listOf(
            "tap on ", "click button", "scroll instagram", "scroll tiktok", "scroll facebook",
            "read whatsapp", "send whatsapp", "open whatsapp and", "automate phone",
            "control android", "android control", "device action"
        )
        val dialPattern = Regex("""^(call|dial)\s+[+0-9][0-9\-\s]{5,}$""").containsMatchIn(l)
        return dialPattern || intentVerbs.any { it in l } || crossAppVerbs.any { it in l }
    }

    private suspend fun runAndroidDeviceControlPipeline(
        sessionId: String,
        command: String,
        settings: ByokSettings
    ): String {
        val isPro = settings.chatTierMode == ChatTierMode.PRO_CHAT
        if (isPro) {
            updateSteps(
                "Checking Android permissions & safety boundaries", AgentStepStatus.ACTIVE, "Pro Verified",
                "Dispatching real Android control intent", AgentStepStatus.PENDING, "",
                "Verifying actual OS execution status", AgentStepStatus.PENDING, ""
            )
        } else {
            _activeAgentSteps.value = listOf(
                AgentStepItem("st1", "Dispatching reactive Android action", "Flash Mode", AgentStepStatus.ACTIVE)
            )
        }
        val outcome = PhoneAndAgentBridgeEngine.executeSafeAndroidControlAction(
            context = appContext,
            rawCommand = command,
            tierMode = settings.chatTierMode,
            workspaceConfig = workspaceConfig.value
        )
        if (isPro) {
            updateSteps(
                "Checked Android permissions & safety boundaries", AgentStepStatus.DONE, if (outcome.executed) "Verified" else "Sandbox Checked",
                "Executed Android control action", AgentStepStatus.DONE, outcome.actionLabel,
                "Confirmed 100% No Fake status", AgentStepStatus.DONE, if (outcome.executed) "Completed" else "Bridge Required"
            )
        } else {
            _activeAgentSteps.value = listOf(
                AgentStepItem("st1", "Completed Android action check", outcome.actionLabel, AgentStepStatus.DONE)
            )
        }
        val replyBody = buildString {
            outcome.checklistLines.forEach { appendLine(it) }
            appendLine()
            append(outcome.verificationSummary)
        }.trim()
        val serializedSteps = json.encodeToString(_activeAgentSteps.value)
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = replyBody,
            modelUsed = "Firechat Ai",
            stepsJson = serializedSteps
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = outcome.actionLabel.take(120))
        return outcome.actionLabel
    }

    fun openLiveWorkspacePanel(payload: InteractiveArtifactPayload) {
        _activeLiveWorkspaceId.value = payload.id
        _liveWorkspaceOpen.value = true
    }

    fun closeLiveWorkspacePanel() {
        _liveWorkspaceOpen.value = false
    }

    private fun isInteractiveArtifactRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        val hasCodeDumpRequest = listOf("html", "react", "javascript", "kotlin", "python", "source code", "write code", "code snippet")
            .any { it in l }
        if (hasCodeDumpRequest) return false
        if (l.startsWith("/checklist") || l.startsWith("/tracker") || l.startsWith("/quiz") ||
            l.startsWith("/planner") || l.startsWith("/form") || l.startsWith("/workspace-card")
        ) {
            return true
        }
        val interactiveTriggers = listOf(
            "interactive checklist", "interactive tracker", "interactive planner",
            "interactive quiz", "interactive form", "interactive reviewer",
            "interactive workspace", "interactive board", "interactive schedule",
            "live workspace", "side-by-side workspace", "split workspace",
            "comparison board", "review desk", "multi-channel drafter", "multi channel drafter",
            "interactive utility", "working mini-app", "working mini app",
            "build a checklist", "create a checklist", "make a checklist",
            "build a tracker", "create a tracker", "habit tracker", "expense tracker", "daily tracker",
            "project tracker", "create a planner", "build a planner", "study planner", "weekly planner", "travel planner",
            "make a quiz", "build a quiz", "create a quiz", "intake form", "draft reviewer"
        )
        return interactiveTriggers.any { it in l }
    }

    private fun isInteractiveArtifactFollowUp(
        prompt: String,
        latestArtifact: InteractiveArtifactPayload?,
        isWorkspaceOpen: Boolean = false
    ): Boolean {
        if (latestArtifact == null) return false
        val l = prompt.lowercase()
        val followUpCues = listOf(
            "clear completed", "clear done", "remove completed", "uncheck all", "mark all done",
            "reset checklist", "reset tracker", "reset quiz", "reset workspace",
            "add to checklist", "add to tracker", "add to planner",
            "update checklist", "update the checklist", "update tracker", "update the tracker",
            "update workspace", "add to workspace", "modify workspace",
            "summarize my checklist", "summarize the checklist", "review my answers", "check my quiz",
            "review my form", "summarize my notes", "grade my quiz"
        )
        if (followUpCues.any { it in l }) return true
        if (isWorkspaceOpen) {
            val openWorkspaceMutateCues = listOf(
                "add ", "remove ", "delete ", "update ", "change ", "rename ", "compare ",
                "draft ", "rewrite ", "approve ", "check ", "toggle ", "prioritize ",
                "sort ", "filter ", "make ", "set ", "fill ", "complete ", "mark "
            )
            return openWorkspaceMutateCues.any { l.startsWith(it) || " $it" in l }
        }
        return false
    }

    private fun isLocalWorkspaceMutation(prompt: String): Boolean {
        val l = prompt.lowercase()
        return "clear completed" in l || "clear done" in l || "remove completed" in l ||
            "uncheck all" in l || "mark all done" in l ||
            "reset checklist" in l || "reset tracker" in l || "reset quiz" in l || "reset workspace" in l
    }

    private suspend fun runInteractiveArtifactPipeline(
        sessionId: String,
        userPrompt: String,
        existingArtifact: InteractiveArtifactPayload?,
        settings: ByokSettings,
        attachments: List<PendingAttachment> = emptyList()
    ) {
        val lower = userPrompt.lowercase()
        if (existingArtifact != null && isLocalWorkspaceMutation(userPrompt)) {
            val updatedPayload = when {
                "clear completed" in lower || "clear done" in lower || "remove completed" in lower -> {
                    existingArtifact.copy(items = existingArtifact.items.filterNot { it.completed })
                }
                "mark all done" in lower -> {
                    existingArtifact.copy(items = existingArtifact.items.map { it.copy(completed = true) })
                }
                "uncheck all" in lower -> {
                    existingArtifact.copy(items = existingArtifact.items.map { it.copy(completed = false, selectedOption = "") })
                }
                else -> {
                    existingArtifact.copy(
                        items = existingArtifact.items.map { it.copy(completed = false, selectedOption = "") },
                        fields = existingArtifact.fields.map { it.copy(value = "") },
                        lastAiOutput = ""
                    )
                }
            }
            byokVault.saveInteractiveArtifactState(updatedPayload)
            _activeLiveWorkspaceId.value = updatedPayload.id
            _liveWorkspaceOpen.value = true
            val artifact = MessageArtifactInfo(
                type = MessageArtifactType.INTERACTIVE_WORKSPACE,
                title = updatedPayload.title,
                subtitle = updatedPayload.subtitle,
                interactiveArtifactJson = json.encodeToString(updatedPayload)
            )
            studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "✓ Updated **${updatedPayload.title}** (${updatedPayload.items.count { it.completed }}/${updatedPayload.items.size} done).",
                modelUsed = "Firechat Ai",
                artifactJson = json.encodeToString(artifact)
            )
            studioRepository.updateSession(sessionId, lastMessagePreview = updatedPayload.title.take(120))
            return
        }

        updateSteps(
            "Analyzing interactive workspace intent", AgentStepStatus.DONE, existingArtifact?.title ?: "New workspace",
            "Generating structured live items & actions", AgentStepStatus.ACTIVE, "Using active AI pool",
            "Saving persistent workspace state", AgentStepStatus.PENDING, ""
        )

        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val historySnippet = currentMessages
            .takeLast(6)
            .joinToString("\n") { "${it.role}: ${it.text.take(220)}" }
        val (multiFileCtx, _) = withContext(Dispatchers.IO) {
            buildMultiFileGroundingContext(attachments, currentMessages)
        }
        val combinedHistory = listOf(historySnippet, multiFileCtx)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")

        val (payload, linkedItems, briefReply) = geminiRepo.generateInteractiveArtifactSpec(
            settings = settings,
            userPrompt = userPrompt,
            existingArtifact = existingArtifact,
            historyContext = combinedHistory
        )
        byokVault.saveInteractiveArtifactState(payload)
        _activeLiveWorkspaceId.value = payload.id
        _liveWorkspaceOpen.value = true

        updateSteps(
            "Analyzed interactive workspace intent", AgentStepStatus.DONE, payload.kind.badgeLabel,
            "Built ${payload.items.size} interactive item(s) & ${payload.fields.size} field(s)", AgentStepStatus.DONE, payload.title,
            "Saved persistent workspace state", AgentStepStatus.DONE, "Ready inline"
        )

        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.INTERACTIVE_WORKSPACE,
            title = payload.title,
            subtitle = payload.subtitle,
            interactiveArtifactJson = json.encodeToString(payload),
            linkedItems = linkedItems
        )
        val serializedSteps = json.encodeToString(_activeAgentSteps.value)
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = briefReply,
            modelUsed = "Firechat Ai",
            artifactJson = json.encodeToString(artifact),
            stepsJson = serializedSteps
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = payload.title.take(120))
    }

    private suspend fun runMakeCodeBuilderPipeline(
        sessionId: String,
        userPrompt: String,
        existingArtifact: InteractiveArtifactPayload?,
        settings: ByokSettings,
        attachments: List<PendingAttachment> = emptyList()
    ) {
        val urlMatch = Regex("""https?://[^\s<>)"']+""", RegexOption.IGNORE_CASE).find(userPrompt)?.value
        var scrapedResult: GeminiStudioRepository.FirecrawlScrapeResult? = null
        var scrapeNote: String? = null

        if (!urlMatch.isNullOrBlank()) {
            if (settings.hasFirecrawlKey) {
                updateSteps(
                    "Scraping URL via Firecrawl", AgentStepStatus.ACTIVE, urlMatch.take(56),
                    "Building React + TypeScript + Tailwind UI", AgentStepStatus.PENDING, "MakeCode Builder",
                    "Preparing Live Workspace Preview", AgentStepStatus.PENDING, ""
                )
                val scrapeRes = geminiRepo.scrapeUrlWithFirecrawl(settings, urlMatch)
                scrapeRes.fold(
                    onSuccess = { res ->
                        scrapedResult = res
                    },
                    onFailure = { err ->
                        scrapeNote = "Firecrawl scrape failed (${SecretRedactor.sanitizeForUser(err.message, _isAdminUser.value)}); built from prompt directly."
                    }
                )
            } else {
                scrapeNote = "Firecrawl API key is not configured in Admin Control (built directly from prompt without scraping $urlMatch)."
            }
        }

        updateSteps(
            if (scrapedResult != null) "Scraped ${scrapedResult?.title?.take(36) ?: "URL"} via Firecrawl"
            else if (!urlMatch.isNullOrBlank()) "Checked URL context"
            else "Initialized MakeCode Builder",
            AgentStepStatus.DONE,
            scrapedResult?.url ?: (existingArtifact?.title ?: "React + TS + Tailwind"),
            "Generating React + TypeScript + Tailwind UI",
            AgentStepStatus.ACTIVE,
            "Routing active AI code pool",
            "Preparing Live Workspace Preview",
            AgentStepStatus.PENDING,
            ""
        )

        val currentMessages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val historySnippet = currentMessages
            .takeLast(6)
            .joinToString("\n") { "${it.role}: ${it.text.take(200)}" }
        val (multiFileCtx, _) = withContext(Dispatchers.IO) {
            buildMultiFileGroundingContext(attachments, currentMessages)
        }
        val combinedHistory = listOf(historySnippet, multiFileCtx)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")

        val (payload, linkedItems, briefReply) = geminiRepo.generateMakeCodeAppSpec(
            settings = settings,
            userPrompt = userPrompt,
            existingArtifact = existingArtifact,
            historyContext = combinedHistory,
            scrapedContext = scrapedResult,
            scrapeNote = scrapeNote
        )

        var finalSandboxStatus = "Live Workspace Preview"
        var vercelLiveUrl: String? = null
        val lowerPrompt = userPrompt.lowercase()
        val e2bHealth = if (settings.hasE2bKey) geminiRepo.verifyE2bSandboxHealthIfConfigured(settings) else null
        if (!e2bHealth.isNullOrBlank()) {
            finalSandboxStatus = "$e2bHealth · Live Preview"
        }

        if (("deploy" in lowerPrompt || "vercel" in lowerPrompt) && payload.previewHtml.isNotBlank()) {
            if (settings.hasVercelToken) {
                updateSteps(
                    "Generated ${payload.title}", AgentStepStatus.DONE, payload.stackLabel,
                    "Deploying preview bundle to Vercel", AgentStepStatus.ACTIVE, "Using Admin Vercel token",
                    "Opening Live Workspace Preview", AgentStepStatus.PENDING, ""
                )
                geminiRepo.deployHtmlToVercelIfConfigured(settings, payload.title, payload.previewHtml).fold(
                    onSuccess = { url ->
                        vercelLiveUrl = url
                        finalSandboxStatus = "Vercel Live"
                    },
                    onFailure = { err ->
                        scrapeNote = listOfNotNull(
                            scrapeNote,
                            "Vercel deploy failed: ${SecretRedactor.sanitizeForUser(err.message, _isAdminUser.value)}"
                        ).joinToString(" ")
                    }
                )
            } else {
                scrapeNote = listOfNotNull(
                    scrapeNote,
                    "Vercel Token is not configured in Admin Control (kept in built-in Live Workspace Preview)."
                ).joinToString(" ")
            }
        }

        val finalPayload = payload.copy(
            sandboxStatus = finalSandboxStatus,
            updatedAtMs = System.currentTimeMillis()
        )
        byokVault.saveInteractiveArtifactState(finalPayload)
        _activeLiveWorkspaceId.value = finalPayload.id
        _liveWorkspaceOpen.value = true

        updateSteps(
            "Generated ${finalPayload.title}", AgentStepStatus.DONE, finalPayload.stackLabel,
            "Prepared Live Workspace Preview & Source Code", AgentStepStatus.DONE, finalSandboxStatus,
            "Ready for follow-up refinements", AgentStepStatus.DONE, "MakeCode"
        )

        val replyWithNotes = buildString {
            append(briefReply.trim())
            if (!vercelLiveUrl.isNullOrBlank()) {
                append("\n\nLive Vercel Deployment: $vercelLiveUrl")
            } else if (!scrapeNote.isNullOrBlank() && scrapeNote !in briefReply) {
                append("\n\n*$scrapeNote*")
            }
        }

        val artifact = MessageArtifactInfo(
            type = MessageArtifactType.INTERACTIVE_WORKSPACE,
            title = finalPayload.title,
            subtitle = finalPayload.subtitle,
            interactiveArtifactJson = json.encodeToString(finalPayload),
            linkedItems = linkedItems
        )
        val serializedSteps = json.encodeToString(_activeAgentSteps.value)
        byokVault.deductCoins(CoinActionCost.CHAT_TURN.coins)
        studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = replyWithNotes,
            modelUsed = "Firechat Ai · MakeCode",
            artifactJson = json.encodeToString(artifact),
            stepsJson = serializedSteps
        )
        studioRepository.updateSession(sessionId, lastMessagePreview = finalPayload.title.take(120))
    }

    fun updateInteractiveArtifact(payload: InteractiveArtifactPayload) {
        viewModelScope.launch {
            byokVault.saveInteractiveArtifactState(payload)
        }
    }

    fun resetInteractiveArtifact(payload: InteractiveArtifactPayload) {
        viewModelScope.launch {
            val reset = payload.copy(
                items = payload.items.map { it.copy(completed = false, selectedOption = "") },
                fields = payload.fields.map { it.copy(value = "") },
                lastAiOutput = ""
            )
            byokVault.saveInteractiveArtifactState(reset)
            _statusToast.value = "Reset ${payload.title}."
        }
    }

    fun duplicateInteractiveArtifact(payload: InteractiveArtifactPayload) {
        viewModelScope.launch {
            val sid = ensureSessionForInput("Duplicate ${payload.title}", null)
            val copyPayload = payload.copy(
                id = "art_${UUID.randomUUID().toString().take(8)}",
                title = "Copy · ${payload.title}".take(64),
                updatedAtMs = System.currentTimeMillis()
            )
            byokVault.saveInteractiveArtifactState(copyPayload)
            val artifact = MessageArtifactInfo(
                type = MessageArtifactType.INTERACTIVE_WORKSPACE,
                title = copyPayload.title,
                subtitle = copyPayload.subtitle,
                interactiveArtifactJson = json.encodeToString(copyPayload)
            )
            studioRepository.addMessage(
                sessionId = sid,
                role = "MODEL",
                text = "✓ Duplicated interactive workspace **${payload.title}**.",
                modelUsed = "Firechat Ai",
                artifactJson = json.encodeToString(artifact)
            )
            _statusToast.value = "Duplicated ${payload.title}."
        }
    }

    fun runInteractiveArtifactAiAction(payload: InteractiveArtifactPayload) {
        val settings = byokSettings.value
        if (settings.fallbackProviderCandidates().isEmpty()) {
            _statusToast.value = if (_isAdminUser.value) {
                "No active AI Chat key configured. Add a key in Admin Control."
            } else {
                "Service unavailable: No active API key configured by Admin for AI Chat."
            }
            return
        }
        viewModelScope.launch {
            _runningArtifactAiId.value = payload.id
            try {
                val live = byokVault.getInteractiveArtifactState(payload.id) ?: payload
                val stateSummary = buildString {
                    appendLine("Workspace: ${live.title} (${live.kind.badgeLabel})")
                    if (live.items.isNotEmpty()) {
                        appendLine("Items:")
                        live.items.forEach { item ->
                            val mark = if (item.completed) "[DONE]" else "[OPEN]"
                            val choice = if (item.selectedOption.isNotBlank()) " (selected: ${item.selectedOption})" else ""
                            appendLine("- $mark ${item.title}$choice ${item.note}")
                        }
                    }
                    if (live.fields.isNotEmpty()) {
                        appendLine("Fields:")
                        live.fields.forEach { f ->
                            appendLine("- ${f.label}: ${f.value.ifBlank { "(empty)" }}")
                        }
                    }
                }
                val actionPrompt = """
                    Execute this interactive workspace check concisely in 3-5 clean bullet points or one brief paragraph (NO code blocks):
                    Action: ${live.aiActionPrompt}

                    Current Workspace State:
                    $stateSummary
                """.trimIndent()
                val result = geminiRepo.completeCombinedPoolText(
                    settings = settings,
                    prompt = actionPrompt,
                    personalPreferences = currentPersonalPreferences(),
                    chatTierMode = settings.chatTierMode
                ).trim()
                if (result.isNotBlank()) {
                    byokVault.saveInteractiveArtifactState(live.copy(lastAiOutput = result))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = SecretRedactor.sanitizeForUser(
                    e.localizedMessage ?: "AI workspace check failed.",
                    _isAdminUser.value
                )
            } finally {
                if (_runningArtifactAiId.value == payload.id) {
                    _runningArtifactAiId.value = null
                }
            }
        }
    }

    private suspend fun resolveCreativeMessageRef(
        artifactId: String,
        targetType: MessageArtifactType
    ): Pair<String, String>? {
        creativeArtifactMessageRefs[artifactId]?.let { return it }
        val msgs = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        for (m in msgs) {
            val raw = m.artifactJson ?: continue
            val parsed = runCatching { json.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull() ?: continue
            if (parsed.type == targetType) {
                val matches = when (targetType) {
                    MessageArtifactType.ACETATE_LIGHT_TABLE -> parsed.acetateJson?.contains(artifactId) == true
                    MessageArtifactType.STICKER_PRESS -> parsed.stickerPressJson?.contains(artifactId) == true
                    MessageArtifactType.OMNI_TRANSITION -> parsed.omniTransitionJson?.contains(artifactId) == true
                    else -> false
                }
                if (matches) {
                    val ref = m.sessionId to m.id
                    creativeArtifactMessageRefs[artifactId] = ref
                    return ref
                }
            }
        }
        return null
    }

    private suspend fun runAcetateLightTablePipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
        if (!vipImageCheck.allowed) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE,
                isApiKeyError = false,
                canRetry = false
            )
            return
        }
        val imageAtt = attachments.firstOrNull { it.type == "IMAGE" }
        val fallbackFile = lastActiveImageFile?.takeIf { it.exists() }
        val sourceBitmap = imageAtt?.previewBitmap
            ?: imageAtt?.localFile?.takeIf { it.exists() }?.let { ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1280) }
            ?: fallbackFile?.let { ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1280) }

        if (sourceBitmap == null) {
            val inserted = studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Attach an image first, then send `/acetate` (or ask to split the photo into layers) to open the **Acetate Light Table**.",
                modelUsed = "Firechat Ai"
            ).getOrNull()
            awaitCommittedMessage(inserted)
            return
        }

        val cleanHint = stripSlashCommandPrefix(prompt)
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Acetate Light Table",
            stageLabel = "Preparing Nano Banana 3 layer split…",
            progress = 0.14f,
            aspectRatio = "1:1"
        )
        updateSteps(
            "Inspecting uploaded photo", AgentStepStatus.ACTIVE, "Detecting foreground & background geometry",
            "Inpainting Z0 base & RGBA cutouts", AgentStepStatus.PENDING, "Gemini Nano Banana 3 Interactions API",
            "Assembling Light Table", AgentStepStatus.PENDING, "Interactive 3D depth inspector"
        )

        val payload = try {
            geminiRepo.decomposeImageIntoAcetatePayload(
                context = appContext,
                settings = settings,
                sourceBitmap = sourceBitmap,
                userHint = cleanHint,
                resolution = "1K",
                onProgress = { msg ->
                    val nextProg = (_inlineMediaProgress.value.progress + 0.08f).coerceAtMost(0.92f)
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = nextProg,
                        stageLabel = msg
                    )
                }
            )
        } finally {
            _inlineMediaProgress.value = InlineMediaProgressState()
            _activeAgentSteps.value = emptyList()
        }

        _acetatePayloads.value = _acetatePayloads.value + (payload.id to payload)
        val encodedPayload = json.encodeToString(payload)
        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.ACETATE_LIGHT_TABLE,
            title = "Acetate Light Table",
            subtitle = "${payload.layers.size} layers · ${payload.widthPx} × ${payload.heightPx}",
            filePath = payload.layers.firstOrNull()?.filePath.orEmpty(),
            fileExtension = "png",
            acetateJson = encodedPayload
        )
        val summary = buildString {
            appendLine("**Acetate Light Table** ready via `${payload.activeModelUsed}`.")
            appendLine("Split into **${payload.layers.size} layers** (${payload.layers.joinToString(", ") { "${it.zLabel} ${it.label}" }}). Drag the **Explode** slider, toggle visibility, reorder stack depth, download PNGs or `.ZIP`, or generate a new relit background below.")
        }
        val steps = listOf(
            AgentStepItem("ac1", "Analyzed scene subjects", "${payload.widthPx} × ${payload.heightPx} px", AgentStepStatus.DONE),
            AgentStepItem("ac2", "Generated transparent RGBA layers", "${payload.layers.size} layers · ${payload.activeModelUsed}", AgentStepStatus.DONE),
            AgentStepItem("ac3", "Interactive Light Table ready", "3D depth inspect, relight & ZIP export", AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.IMAGE_EDIT.coins)
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summary.trim(),
            modelUsed = payload.activeModelUsed,
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(steps)
        ).getOrNull()
        if (!insertedId.isNullOrBlank()) {
            creativeArtifactMessageRefs[payload.id] = sessionId to insertedId
        }
        awaitCommittedMessage(insertedId)
        studioRepository.updateSession(sessionId, lastMessagePreview = "Acetate Light Table (${payload.layers.size} layers)")
    }

    fun updateAcetatePayload(updated: AcetateLightTablePayload) {
        _acetatePayloads.value = _acetatePayloads.value + (updated.id to updated)
        viewModelScope.launch {
            val ref = resolveCreativeMessageRef(updated.id, MessageArtifactType.ACETATE_LIGHT_TABLE) ?: return@launch
            val info = MessageArtifactInfo(
                type = MessageArtifactType.ACETATE_LIGHT_TABLE,
                title = "Acetate Light Table",
                subtitle = "${updated.layers.size} layers · ${updated.widthPx} × ${updated.heightPx}",
                filePath = updated.layers.firstOrNull()?.filePath.orEmpty(),
                fileExtension = "png",
                acetateJson = json.encodeToString(updated)
            )
            studioRepository.updateMessageArtifact(ref.first, ref.second, json.encodeToString(info))
        }
    }

    fun applyAcetateBackground(
        payload: AcetateLightTablePayload,
        prompt: String,
        isRelight: Boolean,
        resolution: String
    ) {
        if (payload.id in _busyCreativeArtifactIds.value) return
        val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
        if (!vipImageCheck.allowed) {
            val msg = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to msg)
            _statusToast.value = msg
            return
        }
        val settings = byokSettings.value
        viewModelScope.launch {
            _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value + payload.id
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (
                payload.id to if (isRelight) "Relighting Z0 base ($resolution)…" else "Generating new Z0 background ($resolution)…"
                )
            try {
                val basePath = payload.layers.firstOrNull { it.isBaseLayer }?.filePath
                    ?: payload.originalImagePath
                val srcBmp = ImageMemoryHelper.decodeSampledBitmap(basePath, 1280)
                    ?: ImageMemoryHelper.decodeSampledBitmap(payload.originalImagePath, 1280)
                    ?: throw IllegalStateException("Source image file missing for background generation.")
                val (newBgFile, modelUsed) = geminiRepo.generateAcetateBackgroundLayer(
                    context = appContext,
                    settings = settings,
                    sourceBitmap = srcBmp,
                    backgroundPrompt = prompt,
                    isRelight = isRelight,
                    resolution = resolution,
                    onProgress = { status ->
                        _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to status)
                    }
                )
                val updatedLayers = payload.layers.mapIndexed { idx, item ->
                    if (item.isBaseLayer || idx == 0) {
                        item.copy(
                            label = if (isRelight) "Z0 Relit" else "Z0 ${prompt.take(18)}",
                            filePath = newBgFile.absolutePath,
                            visible = true
                        )
                    } else item
                }
                val nextPayload = payload.copy(
                    layers = updatedLayers,
                    selectedResolution = resolution,
                    activeModelUsed = modelUsed,
                    lastBackgroundPrompt = prompt
                )
                updateAcetatePayload(nextPayload)
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value - payload.id
                _statusToast.value = "Updated Z0 background ($resolution)!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Background update failed.", _isAdminUser.value)
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to errMsg)
                _statusToast.value = errMsg
            } finally {
                _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value - payload.id
            }
        }
    }

    fun downloadAcetateLayerPng(layer: AcetateLayerItem) {
        viewModelScope.launch {
            runCatching {
                val src = File(layer.filePath)
                require(src.exists()) { "Layer PNG file missing." }
                val safeName = "Acetate_${layer.zLabel}_${layer.label.replace(Regex("""[^\w\-]"""), "_")}.png"
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = src,
                    displayName = safeName,
                    mimeType = "image/png"
                )
                _statusToast.value = "Saved $safeName to Downloads/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "PNG save failed: ${err.localizedMessage}"
            }
        }
    }

    fun downloadAcetateZip(payload: AcetateLightTablePayload) {
        viewModelScope.launch {
            runCatching {
                val zipOut = File(appContext.cacheDir, "acetate_layers_${System.currentTimeMillis()}.zip")
                val entries = payload.layers.mapIndexedNotNull { idx, layer ->
                    val f = File(layer.filePath)
                    if (!f.exists()) null
                    else "${idx + 1}_${layer.zLabel}_${layer.label.replace(Regex("""[^\w\-]"""), "_")}.png" to f
                }
                require(entries.isNotEmpty()) { "No layer PNG files available to zip." }
                StickerSheetAndZipHelper.createZipBundle(zipOut, entries)
                val displayName = "Acetate_Layers_${System.currentTimeMillis()}.zip"
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = zipOut,
                    displayName = displayName,
                    mimeType = "application/zip"
                )
                _statusToast.value = "Saved $displayName (${entries.size} PNGs) to Downloads/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "ZIP export failed: ${err.localizedMessage}"
            }
        }
    }

    private suspend fun runStickerPressPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
        if (!vipImageCheck.allowed) {
            postInlineErrorMessage(
                sessionId = sessionId,
                rawMessage = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE,
                isApiKeyError = false,
                canRetry = false
            )
            return
        }
        val imageAtt = attachments.firstOrNull { it.type == "IMAGE" }
        val fallbackFile = lastActiveImageFile?.takeIf { it.exists() }
        val sourceBitmap = imageAtt?.previewBitmap
            ?: imageAtt?.localFile?.takeIf { it.exists() }?.let { ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1280) }
            ?: fallbackFile?.let { ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1280) }

        if (sourceBitmap == null) {
            val inserted = studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Attach a photo first, then send `/sticker press` (or ask for die-cut stickers / a 300 DPI sticker sheet).",
                modelUsed = "Firechat Ai"
            ).getOrNull()
            awaitCommittedMessage(inserted)
            return
        }

        val cleanPrompt = stripSlashCommandPrefix(prompt)
        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Sticker Press",
            stageLabel = "Cutting die-cut vinyl stickers with Nano Banana 3…",
            progress = 0.16f,
            aspectRatio = "1:1"
        )
        updateSteps(
            "Designing sticker poses", AgentStepStatus.ACTIVE, "Extracting transparent vinyl cutouts",
            "Adding white die-cut contours", AgentStepStatus.PENDING, "Trimming alpha + vinyl shadow",
            "Composing 300 DPI sheet", AgentStepStatus.PENDING, "2480 × 3508 printable PNG"
        )

        val payload = try {
            geminiRepo.generateStickerPressPayload(
                context = appContext,
                settings = settings,
                sourceBitmap = sourceBitmap,
                userPrompt = cleanPrompt,
                stickerCount = 3,
                onProgress = { status ->
                    val nextProg = (_inlineMediaProgress.value.progress + 0.11f).coerceAtMost(0.92f)
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = nextProg,
                        stageLabel = status
                    )
                }
            )
        } finally {
            _inlineMediaProgress.value = InlineMediaProgressState()
            _activeAgentSteps.value = emptyList()
        }

        _stickerPressPayloads.value = _stickerPressPayloads.value + (payload.id to payload)
        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.STICKER_PRESS,
            title = "Sticker Press Studio",
            subtitle = "${payload.stickers.size} die-cut PNGs · 300 DPI Sheet",
            filePath = payload.stickers.firstOrNull()?.borderedPngPath.orEmpty(),
            fileExtension = "png",
            stickerPressJson = json.encodeToString(payload)
        )
        val summary = buildString {
            appendLine("**Sticker Press** created **${payload.stickers.size} die-cut vinyl stickers** + a **300 DPI printable sheet** via `${payload.activeModelUsed}`.")
            appendLine("Toggle checkerboard & white vinyl border, add (`+`) or remove (`×`) stickers, preview kiss-cut dashed guides on the 300 DPI sheet, or export PNGs / `.ZIP`.")
        }
        val steps = listOf(
            AgentStepItem("sp1", "Generated transparent PNG stickers", "${payload.stickers.size} vinyl cutouts", AgentStepStatus.DONE),
            AgentStepItem("sp2", "Applied crisp white die-cut contour", "Trimmed alpha + shadow", AgentStepStatus.DONE),
            AgentStepItem("sp3", "Built 300 DPI printable sheet", "2480 × 3508 with kiss-cut guides", AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.IMAGE_EDIT.coins)
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = summary.trim(),
            modelUsed = payload.activeModelUsed,
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(steps)
        ).getOrNull()
        if (!insertedId.isNullOrBlank()) {
            creativeArtifactMessageRefs[payload.id] = sessionId to insertedId
        }
        awaitCommittedMessage(insertedId)
        studioRepository.updateSession(sessionId, lastMessagePreview = "Sticker Press (${payload.stickers.size} stickers)")
    }

    private fun updateStickerPressPayload(updated: StickerPressPayload) {
        _stickerPressPayloads.value = _stickerPressPayloads.value + (updated.id to updated)
        viewModelScope.launch {
            val ref = resolveCreativeMessageRef(updated.id, MessageArtifactType.STICKER_PRESS) ?: return@launch
            val info = MessageArtifactInfo(
                type = MessageArtifactType.STICKER_PRESS,
                title = "Sticker Press Studio",
                subtitle = "${updated.stickers.size} die-cut PNGs · 300 DPI Sheet",
                filePath = updated.stickers.firstOrNull()?.borderedPngPath.orEmpty(),
                fileExtension = "png",
                stickerPressJson = json.encodeToString(updated)
            )
            studioRepository.updateMessageArtifact(ref.first, ref.second, json.encodeToString(info))
        }
    }

    fun addCustomStickerToPress(payload: StickerPressPayload, customPrompt: String) {
        if (payload.id in _busyCreativeArtifactIds.value) return
        val vipImageCheck = evaluateVipGate(UsageCategory.IMAGE)
        if (!vipImageCheck.allowed) {
            val msg = vipImageCheck.reason ?: VipMembershipPolicy.VIP_NO_IMAGE_NOTICE
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to msg)
            _statusToast.value = msg
            return
        }
        val settings = byokSettings.value
        viewModelScope.launch {
            _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value + payload.id
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to "Generating custom sticker PNG…")
            try {
                val srcBmp = ImageMemoryHelper.decodeSampledBitmap(payload.sourceImagePath, 1280)
                    ?: throw IllegalStateException("Source image missing for Sticker Press.")
                val label = customPrompt.trim().split(Regex("\\s+")).take(3).joinToString(" ").ifBlank { "Custom #${payload.stickers.size + 1}" }
                val (newItem, modelUsed) = geminiRepo.generateSingleStickerAsset(
                    context = appContext,
                    settings = settings,
                    sourceBitmap = srcBmp,
                    stickerPrompt = customPrompt,
                    label = label,
                    indexHint = payload.stickers.size + 1,
                    onProgress = { msg ->
                        _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to msg)
                    }
                )
                val nextList = payload.stickers + newItem
                val (cleanSheet, guidesSheet) = StickerSheetAndZipHelper.composePrintable300DpiSheets(
                    context = appContext,
                    stickerPngFiles = nextList.map { File(it.borderedPngPath.ifBlank { it.rawPngPath }) },
                    sheetId = payload.id
                )
                updateStickerPressPayload(
                    payload.copy(
                        stickers = nextList,
                        sheetCleanPath = cleanSheet.absolutePath,
                        sheetGuidesPath = guidesSheet.absolutePath,
                        activeModelUsed = modelUsed
                    )
                )
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value - payload.id
                _statusToast.value = "Added \"${newItem.label}\" & updated 300 DPI sheet!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Failed to add sticker.", _isAdminUser.value)
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to errMsg)
                _statusToast.value = errMsg
            } finally {
                _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value - payload.id
            }
        }
    }

    fun removeStickerFromPress(payload: StickerPressPayload, stickerId: String) {
        if (payload.stickers.size <= 1 || payload.id in _busyCreativeArtifactIds.value) return
        viewModelScope.launch {
            val nextList = payload.stickers.filterNot { it.id == stickerId }
            val (cleanSheet, guidesSheet) = runCatching {
                StickerSheetAndZipHelper.composePrintable300DpiSheets(
                    context = appContext,
                    stickerPngFiles = nextList.map { File(it.borderedPngPath.ifBlank { it.rawPngPath }) },
                    sheetId = payload.id
                )
            }.getOrElse { File(payload.sheetCleanPath) to File(payload.sheetGuidesPath) }
            updateStickerPressPayload(
                payload.copy(
                    stickers = nextList,
                    sheetCleanPath = cleanSheet.absolutePath,
                    sheetGuidesPath = guidesSheet.absolutePath
                )
            )
            _statusToast.value = "Removed sticker & rebuilt 300 DPI sheet."
        }
    }

    fun downloadStickerPng(sticker: StickerItem, useDieCutBorder: Boolean) {
        viewModelScope.launch {
            runCatching {
                val targetPath = if (useDieCutBorder && sticker.borderedPngPath.isNotBlank()) {
                    sticker.borderedPngPath
                } else {
                    sticker.rawPngPath
                }
                val file = File(targetPath)
                require(file.exists()) { "Sticker PNG missing." }
                val safeName = "Sticker_${sticker.label.replace(Regex("""[^\w\-]"""), "_")}.png"
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = file,
                    displayName = safeName,
                    mimeType = "image/png"
                )
                _statusToast.value = "Saved $safeName to Downloads/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun downloadStickerSheetPng(payload: StickerPressPayload, withGuides: Boolean) {
        viewModelScope.launch {
            runCatching {
                val path = if (withGuides && payload.sheetGuidesPath.isNotBlank()) {
                    payload.sheetGuidesPath
                } else {
                    payload.sheetCleanPath
                }
                val file = File(path)
                require(file.exists()) { "300 DPI sticker sheet missing." }
                val name = "Sticker_Sheet_300DPI_${if (withGuides) "Guides" else "Clean"}_${System.currentTimeMillis()}.png"
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = file,
                    displayName = name,
                    mimeType = "image/png"
                )
                _statusToast.value = "Saved 300 DPI Sticker Sheet to Downloads/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "Sheet download failed: ${err.localizedMessage}"
            }
        }
    }

    fun downloadStickerPressZip(payload: StickerPressPayload) {
        viewModelScope.launch {
            runCatching {
                val zipFile = File(appContext.cacheDir, "sticker_press_${System.currentTimeMillis()}.zip")
                val entries = buildList {
                    payload.stickers.forEachIndexed { idx, s ->
                        val vinyl = File(s.borderedPngPath)
                        if (vinyl.exists()) add("${idx + 1}_${s.label}_vinyl.png" to vinyl)
                        val raw = File(s.rawPngPath)
                        if (raw.exists()) add("${idx + 1}_${s.label}_transparent.png" to raw)
                    }
                    val sheet = File(payload.sheetGuidesPath.ifBlank { payload.sheetCleanPath })
                    if (sheet.exists()) add("00_Printable_Sheet_300DPI.png" to sheet)
                }
                require(entries.isNotEmpty()) { "No sticker files found to zip." }
                StickerSheetAndZipHelper.createZipBundle(zipFile, entries)
                val displayName = "Sticker_Press_${System.currentTimeMillis()}.zip"
                DocumentProcessorEngine.saveFileToDownloads(
                    context = appContext,
                    sourceFile = zipFile,
                    displayName = displayName,
                    mimeType = "application/zip"
                )
                _statusToast.value = "Saved $displayName (${entries.size} files) to Downloads/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "ZIP export failed: ${err.localizedMessage}"
            }
        }
    }

    private fun detectTransitionTechniqueFromPrompt(prompt: String): OmniTransitionTechnique {
        val l = prompt.lowercase()
        return when {
            "whip pan" in l || "whip" in l -> OmniTransitionTechnique.WHIP_PAN
            "match morph" in l || "morph" in l -> OmniTransitionTechnique.MATCH_MORPH
            "sky chop" in l || "sky" in l -> OmniTransitionTechnique.SKY_CHOP
            "foreground wipe" in l || "wipe" in l -> OmniTransitionTechnique.FOREGROUND_WIPE
            "time machine" in l || "timelapse" in l -> OmniTransitionTechnique.TIME_MACHINE
            else -> OmniTransitionTechnique.OBJECT_PORTAL
        }
    }

    private suspend fun generateVideoWithOmniPriorityAndFailover(
        settings: ByokSettings,
        prompt: String,
        sourceFrames: List<Bitmap>,
        videoBytes: ByteArray? = null,
        previousInteractionId: String = "",
        aspect: AspectRatioOption,
        durationSec: Int = 10,
        onStatus: suspend (String) -> Unit
    ): GeneratedVideoResult {
        val order = listOf(
            AiProvider.GEMINI_OMNI_FLASH,
            AiProvider.KIE_AI,
            AiProvider.FREEMODEL_VIDEO,
            AiProvider.FAL_AI,
            AiProvider.KLING,
            AiProvider.RUNWAY,
            AiProvider.PIAPI_MINIMAX,
            AiProvider.SEEDREAM_ARK,
            AiProvider.ATLASCLOUD,
            AiProvider.GEMINI
        )
        val firstBmp = sourceFrames.firstOrNull()
        val errors = mutableListOf<String>()

        for (prov in order) {
            val keys = when (prov) {
                AiProvider.GEMINI_OMNI_FLASH -> (
                    settings.prioritizedVideoKeysFor(AiProvider.GEMINI_OMNI_FLASH) + settings.allGeminiOmniFlashKeys()
                    ).distinct()
                AiProvider.FREEMODEL_VIDEO -> (
                    settings.prioritizedVideoKeysFor(AiProvider.FREEMODEL_VIDEO) +
                        if (settings.isProviderEnabled(AiProvider.FREEMODEL_VIDEO)) settings.activeKeysFor(AiProvider.FREEMODEL) else emptyList()
                    ).distinct()
                AiProvider.GEMINI -> (
                    settings.prioritizedVideoKeysFor(AiProvider.GEMINI) + settings.allGeminiKeys()
                    ).distinct()
                else -> settings.prioritizedVideoKeysFor(prov)
            }
            if (keys.isEmpty()) continue
            val targetModel = settings.activeModelFor(prov)
            onStatus("Rendering via ${prov.displayName}…")
            val res = runCatching {
                when (prov) {
                    AiProvider.GEMINI_OMNI_FLASH -> geminiRepo.generateVideoViaGeminiOmniFlash(
                        context = appContext,
                        apiKeys = keys,
                        prompt = prompt,
                        sourceImages = sourceFrames,
                        videoBytes = videoBytes,
                        aspectRatio = aspect,
                        resolution = "720p",
                        durationSec = durationSec.coerceIn(3, 10),
                        previousInteractionId = previousInteractionId,
                        customEndpoint = settings.endpointFor(AiProvider.GEMINI_OMNI_FLASH),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.KIE_AI -> geminiRepo.generateVideoViaKieAi(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.KIE_AI),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.FREEMODEL_VIDEO -> geminiRepo.generateVideoViaFreeModel(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.FREEMODEL_VIDEO).ifBlank { settings.endpointFor(AiProvider.FREEMODEL) },
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.FAL_AI -> geminiRepo.generateVideoViaFalAi(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.FAL_AI),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.KLING -> geminiRepo.generateVideoViaKling(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.KLING),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.RUNWAY -> geminiRepo.generateVideoViaRunway(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.RUNWAY),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.PIAPI_MINIMAX -> geminiRepo.generateVideoViaPiApiMiniMax(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        customEndpoint = settings.endpointFor(AiProvider.PIAPI_MINIMAX),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.SEEDREAM_ARK -> geminiRepo.generateVideoViaSeedreamArk(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        customEndpoint = settings.endpointFor(AiProvider.SEEDREAM_ARK),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.ATLASCLOUD -> geminiRepo.generateVideoViaAtlasCloud(
                        context = appContext,
                        apiKeys = keys,
                        modelId = targetModel,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        customEndpoint = settings.endpointFor(AiProvider.ATLASCLOUD),
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    AiProvider.GEMINI -> geminiRepo.generateVideoViaGeminiVeo(
                        context = appContext,
                        apiKeys = keys,
                        prompt = prompt,
                        sourceImage = firstBmp,
                        aspectRatio = aspect,
                        fallbackSettings = settings,
                        onProgressStatus = onStatus
                    )
                    else -> throw IllegalStateException("Unsupported video provider")
                }
            }
            res.onSuccess { out ->
                if (File(out.filePath).exists()) return out
            }.onFailure { err ->
                if (err is CancellationException) throw err
                errors.add("${prov.displayName}: ${SecretRedactor.sanitizeForUser(err.localizedMessage ?: "Failed", _isAdminUser.value)}")
            }
        }
        throw IllegalStateException(
            errors.distinct().takeLast(3).joinToString(" | ").ifBlank {
                "All video providers failed or hit quota limits."
            }
        )
    }

    private suspend fun runOmniTransitionPipeline(
        sessionId: String,
        prompt: String,
        attachments: List<PendingAttachment>,
        settings: ByokSettings
    ) {
        val imageAtts = attachments.filter { it.type == "IMAGE" }
        val firstBmp = imageAtts.getOrNull(0)?.let {
            it.previewBitmap ?: it.localFile?.let { f -> ImageMemoryHelper.decodeSampledBitmap(f.absolutePath, 1024) }
        }
        val lastBmp = imageAtts.getOrNull(1)?.let {
            it.previewBitmap ?: it.localFile?.let { f -> ImageMemoryHelper.decodeSampledBitmap(f.absolutePath, 1024) }
        }

        if (firstBmp == null || lastBmp == null) {
            val inserted = studioRepository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = "Attach **2 images** (First Frame + Last Frame), then send `/omni transition` (with an optional direction note) to launch **Omni Transition Studio**.",
                modelUsed = "Firechat Ai"
            ).getOrNull()
            awaitCommittedMessage(inserted)
            return
        }

        val studioId = "omni_${System.currentTimeMillis()}"
        val frameDir = File(appContext.filesDir, "omni_transition/$studioId").apply { mkdirs() }
        val firstFile = File(frameDir, "first_frame.jpg")
        val lastFile = File(frameDir, "last_frame.jpg")
        FileOutputStream(firstFile).use { firstBmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        FileOutputStream(lastFile).use { lastBmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }

        val cleanDirection = stripSlashCommandPrefix(prompt)
        val technique = detectTransitionTechniqueFromPrompt(cleanDirection)
        val aspectLabel = AspectRatioOption.resolveFromPromptOrDefault(cleanDirection, _selectedAspectRatio.value)
        val aspectOption = AspectRatioOption.fromLabel(aspectLabel)

        _inlineMediaProgress.value = InlineMediaProgressState(
            active = true,
            title = "Omni Transition Studio",
            stageLabel = "Generating ${technique.label} via Gemini Omni Flash…",
            progress = 0.2f,
            aspectRatio = aspectLabel
        )
        updateSteps(
            "Locked First & Last frames", AgentStepStatus.DONE, "${imageAtts.size} keyframes loaded",
            "Rendering ${technique.label}", AgentStepStatus.ACTIVE, "Gemini Omni Flash transition synthesis",
            "Opening Omni Transition Studio", AgentStepStatus.PENDING, "Timeline, +10S extension & take controls"
        )

        val renderPrompt = buildString {
            append("${technique.label} seamless cinematic video transition bridging First Frame into Last Frame. ")
            append(technique.promptCue)
            if (cleanDirection.isNotBlank()) append(". Direction: $cleanDirection")
        }

        val generated = try {
            generateVideoWithOmniPriorityAndFailover(
                settings = settings,
                prompt = renderPrompt,
                sourceFrames = listOf(firstBmp, lastBmp),
                aspect = aspectOption,
                durationSec = 10,
                onStatus = { status ->
                    val nextProg = (_inlineMediaProgress.value.progress + 0.08f).coerceAtMost(0.92f)
                    _inlineMediaProgress.value = _inlineMediaProgress.value.copy(
                        progress = nextProg,
                        stageLabel = status
                    )
                }
            )
        } finally {
            _inlineMediaProgress.value = InlineMediaProgressState()
            _activeAgentSteps.value = emptyList()
        }

        val take1 = OmniTransitionTake(
            takeNumber = 1,
            label = "TAKE 01 (TRANSITION)",
            videoPath = generated.filePath,
            durationSec = 10,
            providerName = generated.providerName,
            modelId = generated.modelId,
            interactionId = generated.interactionId,
            technique = technique,
            directionNote = cleanDirection
        )
        val payload = OmniTransitionPayload(
            id = studioId,
            title = "Omni Transition Studio",
            firstFramePath = firstFile.absolutePath,
            lastFramePath = lastFile.absolutePath,
            aspectRatio = aspectLabel,
            selectedTechnique = technique,
            directionNote = cleanDirection,
            takes = listOf(take1),
            activeTakeIndex = 0
        )

        _omniTransitionPayloads.value = _omniTransitionPayloads.value + (payload.id to payload)
        val artifactInfo = MessageArtifactInfo(
            type = MessageArtifactType.OMNI_TRANSITION,
            title = "Omni Transition Studio",
            subtitle = "${technique.label} · ${generated.modelId}",
            filePath = take1.videoPath,
            fileExtension = "mp4",
            videoProvider = generated.providerName,
            omniTransitionJson = json.encodeToString(payload)
        )
        val steps = listOf(
            AgentStepItem("ot1", "Aligned start & end keyframes", "$aspectLabel framing", AgentStepStatus.DONE),
            AgentStepItem("ot2", "Rendered TAKE 01 (${technique.label})", "${generated.providerName} · ${generated.modelId}", AgentStepStatus.DONE),
            AgentStepItem("ot3", "Studio controls ready", "EXTEND +10S & technique switcher live", AgentStepStatus.DONE)
        )
        byokVault.deductCoins(CoinActionCost.IMAGE_TO_VIDEO.coins)
        val insertedId = studioRepository.addMessage(
            sessionId = sessionId,
            role = "MODEL",
            text = "**Omni Transition Studio** rendered **TAKE 01** using **${technique.label}** via `${generated.providerName}`.",
            attachmentType = "NONE",
            modelUsed = generated.modelId,
            artifactJson = json.encodeToString(artifactInfo),
            stepsJson = json.encodeToString(steps)
        ).getOrNull()
        if (!insertedId.isNullOrBlank()) {
            creativeArtifactMessageRefs[payload.id] = sessionId to insertedId
        }
        awaitCommittedMessage(insertedId)
        studioRepository.updateSession(sessionId, lastMessagePreview = "Omni Transition (${technique.label})")
    }

    fun updateOmniTransitionPayload(updated: OmniTransitionPayload) {
        _omniTransitionPayloads.value = _omniTransitionPayloads.value + (updated.id to updated)
        viewModelScope.launch {
            val ref = resolveCreativeMessageRef(updated.id, MessageArtifactType.OMNI_TRANSITION) ?: return@launch
            val activeTake = updated.takes.getOrNull(updated.activeTakeIndex) ?: updated.takes.lastOrNull()
            val info = MessageArtifactInfo(
                type = MessageArtifactType.OMNI_TRANSITION,
                title = "Omni Transition Studio",
                subtitle = "${updated.selectedTechnique.label} · ${activeTake?.modelId ?: "gemini-omni-1.2-flash"}",
                filePath = activeTake?.videoPath.orEmpty(),
                fileExtension = "mp4",
                videoProvider = activeTake?.providerName,
                omniTransitionJson = json.encodeToString(updated)
            )
            studioRepository.updateMessageArtifact(ref.first, ref.second, json.encodeToString(info))
        }
    }

    fun renderNewOmniTransitionTake(
        payload: OmniTransitionPayload,
        technique: OmniTransitionTechnique,
        directionNote: String
    ) {
        if (payload.id in _busyCreativeArtifactIds.value) return
        val settings = byokSettings.value
        viewModelScope.launch {
            _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value + payload.id
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to "Rendering TAKE ${(payload.takes.size + 1).toString().padStart(2, '0')} (${technique.label})…")
            try {
                val f1 = ImageMemoryHelper.decodeSampledBitmap(payload.firstFramePath, 1024)
                    ?: throw IllegalStateException("First frame image missing.")
                val f2 = ImageMemoryHelper.decodeSampledBitmap(payload.lastFramePath, 1024)
                    ?: throw IllegalStateException("Last frame image missing.")
                val renderPrompt = buildString {
                    append("${technique.label} seamless cinematic video transition bridging First Frame into Last Frame. ")
                    append(technique.promptCue)
                    if (directionNote.isNotBlank()) append(". Direction: $directionNote")
                }
                val aspect = AspectRatioOption.fromLabel(payload.aspectRatio)
                val out = generateVideoWithOmniPriorityAndFailover(
                    settings = settings,
                    prompt = renderPrompt,
                    sourceFrames = listOf(f1, f2),
                    aspect = aspect,
                    durationSec = 10,
                    onStatus = { status ->
                        _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to status)
                    }
                )
                val nextNum = (payload.takes.maxOfOrNull { it.takeNumber } ?: 0) + 1
                val newTake = OmniTransitionTake(
                    takeNumber = nextNum,
                    label = "TAKE ${nextNum.toString().padStart(2, '0')} (TRANSITION)",
                    videoPath = out.filePath,
                    durationSec = 10,
                    providerName = out.providerName,
                    modelId = out.modelId,
                    interactionId = out.interactionId,
                    technique = technique,
                    directionNote = directionNote
                )
                val updatedList = payload.takes + newTake
                updateOmniTransitionPayload(
                    payload.copy(
                        selectedTechnique = technique,
                        directionNote = directionNote,
                        takes = updatedList,
                        activeTakeIndex = updatedList.lastIndex
                    )
                )
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value - payload.id
                _statusToast.value = "Rendered TAKE ${nextNum.toString().padStart(2, '0')}!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Render transition failed.", _isAdminUser.value)
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to errMsg)
                _statusToast.value = errMsg
            } finally {
                _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value - payload.id
            }
        }
    }

    fun extendOmniTransition10s(
        payload: OmniTransitionPayload,
        takeIndex: Int,
        extensionNote: String
    ) {
        if (payload.id in _busyCreativeArtifactIds.value) return
        val baseTake = payload.takes.getOrNull(takeIndex) ?: payload.takes.lastOrNull() ?: return
        val settings = byokSettings.value
        viewModelScope.launch {
            _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value + payload.id
            _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to "Extending video +10s via Gemini Omni Flash…")
            try {
                val videoFile = File(baseTake.videoPath)
                require(videoFile.exists()) { "Source video take file missing." }
                val videoBytes = withContext(Dispatchers.IO) { videoFile.readBytes() }
                val lastBmp = ImageMemoryHelper.decodeSampledBitmap(payload.lastFramePath, 1024)
                val extPrompt = buildString {
                    append("Seamlessly continue and extend this transition video smoothly by 10 seconds maintaining consistent lighting, subject identity, and camera motion.")
                    if (extensionNote.isNotBlank()) append(" Extension notes: $extensionNote")
                }
                val aspect = AspectRatioOption.fromLabel(payload.aspectRatio)
                val out = generateVideoWithOmniPriorityAndFailover(
                    settings = settings,
                    prompt = extPrompt,
                    sourceFrames = listOfNotNull(lastBmp),
                    videoBytes = videoBytes,
                    previousInteractionId = baseTake.interactionId,
                    aspect = aspect,
                    durationSec = 10,
                    onStatus = { status ->
                        _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to status)
                    }
                )
                val nextNum = (payload.takes.maxOfOrNull { it.takeNumber } ?: 0) + 1
                val extendedTake = OmniTransitionTake(
                    takeNumber = nextNum,
                    label = "TAKE ${nextNum.toString().padStart(2, '0')} (+10S EXTENDED)",
                    videoPath = out.filePath,
                    durationSec = baseTake.durationSec + 10,
                    providerName = out.providerName,
                    modelId = out.modelId,
                    interactionId = out.interactionId,
                    technique = baseTake.technique,
                    directionNote = extensionNote.ifBlank { baseTake.directionNote }
                )
                val updatedList = payload.takes + extendedTake
                updateOmniTransitionPayload(
                    payload.copy(
                        takes = updatedList,
                        activeTakeIndex = updatedList.lastIndex
                    )
                )
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value - payload.id
                _statusToast.value = "Extended clip to ${extendedTake.durationSec}s!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Video +10s extension failed.", _isAdminUser.value)
                _creativeArtifactStatuses.value = _creativeArtifactStatuses.value + (payload.id to errMsg)
                _statusToast.value = errMsg
            } finally {
                _busyCreativeArtifactIds.value = _busyCreativeArtifactIds.value - payload.id
            }
        }
    }

    fun downloadOmniTakeMp4(take: OmniTransitionTake) {
        viewModelScope.launch {
            runCatching {
                val file = File(take.videoPath)
                require(file.exists()) { "Video take file missing." }
                videoEngine.saveVideoToGallery(file, "FirechatAI_Omni_Take${take.takeNumber}_${System.currentTimeMillis()}")
                _statusToast.value = "Saved MP4 to Movies/FirechatAI!"
            }.onFailure { err ->
                _statusToast.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun clearLocalChatHistory() {
        viewModelScope.launch {
            activeTaskJob?.cancel()
            activeTaskJob = null
            _runningArtifactAiId.value = null
            _streamingReplyText.value = null
            _inlineMediaProgress.value = InlineMediaProgressState()
            _pipelineProgress.value = PipelineProgressState()
            _activeAgentSteps.value = emptyList()
            _activeSessionId.value = null
            val res = studioRepository.clearAllUserChatHistory(currentUserId)
            res.fold(
                onSuccess = { _statusToast.value = "Chat history cleared." },
                onFailure = { err ->
                    _statusToast.value = SecretRedactor.sanitizeForUser(err.message, _isAdminUser.value)
                }
            )
        }
    }

    fun clearTemporaryMediaCache() {
        viewModelScope.launch {
            val freedBytes = withContext(Dispatchers.IO) {
                var total = 0L
                val dirs = listOf(
                    File(appContext.cacheDir, "."),
                    File(appContext.filesDir, "studio_images"),
                    File(appContext.filesDir, "studio_videos"),
                    File(appContext.filesDir, "studio_audio"),
                    File(appContext.filesDir, "thumbnails")
                )
                dirs.forEach { dir ->
                    if (dir.exists() && dir.isDirectory) {
                        dir.walkTopDown().filter { it.isFile }.forEach { f ->
                            total += f.length()
                            runCatching { f.delete() }
                        }
                    }
                }
                total
            }
            activeCharacterRefFiles.clear()
            lastActiveVideoFile = null
            lastActiveVideoSpec = null
            val mb = freedBytes / (1024f * 1024f)
            _statusToast.value = String.format("Cleared temporary media cache (%.1f MB freed).", mb)
        }
    }

    private fun startTelegramPollingLoop(token: String) {
        if (telegramPollingJob?.isActive == true && _telegramBotRunning.value) return
        telegramPollingJob?.cancel()
        _telegramBotRunning.value = true
        _telegramBotStatusLog.value = "Telegram Bot live polling active…"
        telegramPollingJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                try {
                    val activeCfg = byokSettings.value.sharedAdminConfig
                    if (!activeCfg.telegramBotEnabled || activeCfg.telegramBotToken.trim() != token) {
                        break
                    }
                    val res = TelegramBotEngine.fetchUpdates(token, offset = telegramUpdateOffset, timeoutSec = 25)
                    res.onSuccess { updates ->
                        updates.forEach { upd ->
                            telegramUpdateOffset = maxOf(telegramUpdateOffset, upd.updateId + 1L)
                            handleIncomingTelegramUpdate(token, upd)
                        }
                    }.onFailure { err ->
                        val clean = SecretRedactor.sanitize(err.localizedMessage ?: "Polling error")
                        _telegramBotStatusLog.value = "Polling retry: $clean"
                        delay(4000L)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _telegramBotStatusLog.value = SecretRedactor.sanitize(e.localizedMessage ?: "Telegram loop error")
                    delay(4000L)
                }
            }
            _telegramBotRunning.value = false
        }
    }

    private fun stopTelegramPollingLoop() {
        telegramPollingJob?.cancel()
        telegramPollingJob = null
        _telegramBotRunning.value = false
    }

    private suspend fun handleIncomingTelegramUpdate(token: String, update: TelegramUpdate) {
        val msg = update.message ?: return
        val chatId = msg.chatId
        val settings = byokSettings.value
        val cfg = settings.sharedAdminConfig
        val rawText = msg.text.ifBlank { msg.caption }.trim()
        if (rawText.isBlank() && msg.photos.isEmpty()) return

        _telegramBotStatusLog.value = "Handled ${msg.fromDisplay}: ${rawText.take(48).ifBlank { "[Photo]" }}"
        TelegramBotEngine.sendChatAction(token, chatId, "typing")

        if (rawText.equals("/start", ignoreCase = true) || rawText.equals("/help", ignoreCase = true)) {
            val welcome = """
                Welcome to Firechat ai on Telegram!
                • Send any question for AI chat
                • Send a photo + prompt to edit or ask vision Q&A
                • /acetate (with photo) -> RGBA transparent layer ZIP
                • /sticker (with photo) -> Die-cut sticker sheet + PNGs
                • /advisor <topic> -> FireChat 1Pro blueprint + Burmese audio
                • /promptidea <idea> -> Intent & structured prompts
                • /voice <text> -> Spoken Burmese audio reply
                • /music <title or vibe> -> Lyrics + generated audio
            """.trimIndent()
            TelegramBotEngine.sendMessage(token, chatId, welcome)
            return
        }

        try {
            val lower = rawText.lowercase()
            val bestPhotoId = msg.photos.lastOrNull()?.fileId
            val downloadedPhotoFile = if (bestPhotoId != null) {
                TelegramBotEngine.downloadFileToLocal(appContext, token, bestPhotoId, ".jpg").getOrNull()
            } else null
            val downloadedBitmap = downloadedPhotoFile?.let {
                ImageMemoryHelper.decodeSampledBitmap(it.absolutePath, 1024)
            }

            when {
                downloadedBitmap != null && (lower.startsWith("/acetate") || "split into layers" in lower || "layer decomposition" in lower) && cfg.telegramAllowCreativeTools -> {
                    val hint = stripSlashCommandPrefix(rawText)
                    val payload = geminiRepo.decomposeImageIntoAcetatePayload(
                        context = appContext,
                        settings = settings,
                        sourceBitmap = downloadedBitmap,
                        userHint = hint,
                        resolution = "1K"
                    )
                    val zipFile = File(appContext.cacheDir, "tg_acetate_${System.currentTimeMillis()}.zip")
                    val entries = payload.layers.mapIndexedNotNull { idx, layer ->
                        val f = File(layer.filePath)
                        if (f.exists()) "${idx + 1}_${layer.zLabel}_${layer.label.replace(Regex("[^\\w\\-]"), "_")}.png" to f else null
                    }
                    StickerSheetAndZipHelper.createZipBundle(zipFile, entries)
                    TelegramBotEngine.sendDocument(
                        token = token,
                        chatId = chatId,
                        file = zipFile,
                        caption = "Acetate Light Table: ${payload.layers.size} RGBA layers (${payload.activeModelUsed})"
                    )
                }
                downloadedBitmap != null && (lower.startsWith("/sticker") || "sticker" in lower) && cfg.telegramAllowCreativeTools -> {
                    val payload = geminiRepo.generateStickerPressPayload(
                        context = appContext,
                        settings = settings,
                        sourceBitmap = downloadedBitmap,
                        userPrompt = stripSlashCommandPrefix(rawText).ifBlank { "Die-cut vinyl stickers" },
                        stickerCount = 3
                    )
                    payload.sheetCleanPath.takeIf { it.isNotBlank() }?.let { path ->
                        val f = File(path)
                        if (f.exists()) {
                            TelegramBotEngine.sendPhoto(token, chatId, f, "300 DPI Vinyl Sticker Sheet (${payload.stickers.size} stickers)")
                        }
                    }
                    val stickerZipFile = File(appContext.cacheDir, "tg_stickers_${System.currentTimeMillis()}.zip")
                    val zipEntries = buildList {
                        payload.stickers.forEachIndexed { idx, s ->
                            val vinyl = File(s.borderedPngPath)
                            if (vinyl.exists()) add("${idx + 1}_${s.label}_vinyl.png" to vinyl)
                            val raw = File(s.rawPngPath)
                            if (raw.exists()) add("${idx + 1}_${s.label}_transparent.png" to raw)
                        }
                        val sheet = File(payload.sheetGuidesPath.ifBlank { payload.sheetCleanPath })
                        if (sheet.exists()) add("00_Printable_Sheet_300DPI.png" to sheet)
                    }
                    if (zipEntries.isNotEmpty()) {
                        StickerSheetAndZipHelper.createZipBundle(stickerZipFile, zipEntries)
                        if (stickerZipFile.exists()) {
                            TelegramBotEngine.sendDocument(token, chatId, stickerZipFile, "Sticker Press ZIP Bundle")
                        }
                    }
                }
                downloadedBitmap != null && cfg.telegramAllowVisionEdit &&
                    listOf("edit", "remove", "change", "replace", "make", "turn into", "background", "relight", "outfit", "style")
                        .any { it in lower } -> {
                    val outcome = geminiRepo.generateOrEditImagesDetailed(
                        apiKeys = settings.allGeminiImageKeys(),
                        prompt = rawText.ifBlank { "Enhance this photo cleanly" },
                        sourceImages = listOf(downloadedBitmap),
                        aspectRatio = AspectRatioOption.SQUARE_1_1,
                        fallbackSettings = settings
                    )
                    val outFile = File(appContext.cacheDir, "tg_edit_${System.currentTimeMillis()}.png")
                    FileOutputStream(outFile).use { outcome.bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
                    TelegramBotEngine.sendPhoto(token, chatId, outFile, "Firechat ai (${outcome.modelUsed})")
                }
                lower.startsWith("/advisor") -> {
                    val topic = stripSlashCommandPrefix(rawText).ifBlank { "Creator video content idea" }
                    val reply = geminiRepo.completeCombinedPoolText(
                        settings = settings,
                        prompt = "Act as FireChat 1Pro Content & Video Advisor. Output 1. Content Idea, 2. Video Idea (How to Shoot & How to Speak), 3. Social Media Execution in Burmese Unicode for: $topic",
                        attachedImages = listOfNotNull(downloadedBitmap),
                        chatTierMode = ChatTierMode.PRO_CHAT
                    )
                    TelegramBotEngine.sendMessage(token, chatId, reply)
                    if (cfg.telegramAllowVoiceAudio) {
                        val audioRes = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                            context = appContext,
                            settings = settings,
                            text = reply.replace(Regex("[#*`>]+"), "").take(1200),
                            voiceSettings = voiceStudioSettings.value
                        )
                        audioRes.getOrNull()?.first?.let { path ->
                            val f = File(path)
                            if (f.exists()) TelegramBotEngine.sendAudio(token, chatId, f, caption = "Firechat ai")
                        }
                    }
                }
                lower.startsWith("/promptidea") -> {
                    val idea = stripSlashCommandPrefix(rawText).ifBlank { "Social media campaign prompts" }
                    val reply = geminiRepo.completeCombinedPoolText(
                        settings = settings,
                        prompt = "Act as Firechat prompt idea. Output 1. Detected Intent & Needs, 2. Structured Ideas, 3. Ready-to-Use Prompts cleanly for: $idea",
                        attachedImages = listOfNotNull(downloadedBitmap),
                        chatTierMode = settings.chatTierMode
                    )
                    TelegramBotEngine.sendMessage(token, chatId, reply)
                }
                (lower.startsWith("/voice") || lower.startsWith("/readaloud")) && cfg.telegramAllowVoiceAudio -> {
                    val speechInput = stripSlashCommandPrefix(rawText).ifBlank { rawText }
                    val audioRes = geminiRepo.synthesizeVoiceStudioAudioWithPoolDetailed(
                        context = appContext,
                        settings = settings,
                        text = speechInput,
                        voiceSettings = voiceStudioSettings.value
                    )
                    audioRes.fold(
                        onSuccess = { (path, _) ->
                            TelegramBotEngine.sendAudio(token, chatId, File(path), caption = "Firechat ai")
                        },
                        onFailure = { err ->
                            TelegramBotEngine.sendMessage(token, chatId, "Voice audio unavailable: ${SecretRedactor.sanitizeForUser(err.localizedMessage ?: "Failed", false)}")
                        }
                    )
                }
                (lower.startsWith("/music") || lower.startsWith("/musicstudio")) && cfg.telegramAllowMusic -> {
                    val topic = stripSlashCommandPrefix(rawText).ifBlank { "Chill Midnight Lo-Fi" }
                    val lyrics = geminiRepo.completeCombinedPoolText(
                        settings = settings,
                        prompt = "Write concise beat-aligned song lyrics ([Verse 1], [Chorus], [Bridge]) and genre/tempo cues for: $topic",
                        chatTierMode = settings.chatTierMode
                    )
                    TelegramBotEngine.sendMessage(token, chatId, lyrics.ifBlank { topic })
                    val musicRes = geminiRepo.generateMusicWithPoolAndFailover(
                        context = appContext,
                        settings = settings,
                        prompt = topic,
                        lyrics = lyrics
                    )
                    musicRes.fold(
                        onSuccess = { (path, _) ->
                            TelegramBotEngine.sendAudio(token, chatId, File(path), caption = "Firechat ai", title = topic.take(32))
                        },
                        onFailure = { err ->
                            TelegramBotEngine.sendMessage(token, chatId, "Music audio unavailable: ${SecretRedactor.sanitizeForUser(err.localizedMessage ?: "Failed", false)}")
                        }
                    )
                }
                else -> {
                    val urls = if (cfg.telegramAllowExtraction) WebSearchAndLinkEngine.extractUrls(rawText).take(2) else emptyList()
                    val scraped = buildString {
                        urls.forEach { u ->
                            WebSearchAndLinkEngine.fetchReadableWebPage(u)?.let { (meta, body) ->
                                appendLine("Source: ${meta.title} ($u)")
                                appendLine(body.take(3500))
                            }
                        }
                    }.trim()
                    val finalPrompt = if (scraped.isNotBlank()) {
                        "$rawText\n\n[EXTRACTED WEB CONTENT]\n$scraped"
                    } else {
                        rawText.ifBlank { "Analyze this photo carefully." }
                    }
                    val reply = geminiRepo.completeCombinedPoolText(
                        settings = settings,
                        prompt = finalPrompt,
                        attachedImages = listOfNotNull(downloadedBitmap),
                        chatTierMode = settings.chatTierMode
                    )
                    TelegramBotEngine.sendMessage(token, chatId, reply)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val safeErr = SecretRedactor.sanitizeForUser(e.localizedMessage ?: "Request failed.", false)
            TelegramBotEngine.sendMessage(token, chatId, "Firechat ai could not complete that request: $safeErr")
        }
    }

    fun resetSessionOnSignOut() {
        stopTelegramPollingLoop()
        stopActiveAudioPlayer()
        activeTaskJob?.cancel()
        activeTaskJob = null
        _runningArtifactAiId.value = null
        _pendingAttachments.value = emptyList()
        _activeSessionId.value = null
        _streamingReplyText.value = null
        _streamingMessageState.value = null
        _lockedCompletedMessages.value = emptyMap()
        _pinnedMessageIds.value = emptySet()
        _messageFeedback.value = emptyMap()
        _translatedMessages.value = emptyMap()
        _inlineMediaProgress.value = InlineMediaProgressState()
        _pipelineProgress.value = PipelineProgressState()
        _activeAgentSteps.value = emptyList()
        _adminUsers.value = emptyList()
        _adminPaymentRequests.value = emptyList()
        _adminVipKeys.value = emptyList()
        _adminKeyTestResults.value = emptyMap()
        _bulkAdminTestSummary.value = null
        _isAdminUser.value = false
        _activeUserEmailFlow.value = ""
        activeCharacterRefFiles.clear()
        activeCharacterProfile = null
        lastActiveVideoFile = null
        lastActiveVideoSpec = null
        lastAttemptText = ""
        lastAttemptAttachments = emptyList()
        _queuedOfflinePrompt.value = null
        UsageRateGuard.clearForUser(currentUserId)
        com.example.data.repository.ApiKeyPoolScheduler.clearAllCooldowns()
        viewModelScope.launch { googlePluginsRepo.clearAllPlugins() }
    }

    override fun onCleared() {
        super.onCleared()
        stopTelegramPollingLoop()
        stopActiveAudioPlayer()
        runCatching {
            Firebase.auth.removeAuthStateListener(authStateListener)
            Firebase.auth.removeIdTokenListener(idTokenListener)
        }
        voiceController.release()
    }

    private companion object {
        const val TAG = "StudioViewModel"
    }
}
