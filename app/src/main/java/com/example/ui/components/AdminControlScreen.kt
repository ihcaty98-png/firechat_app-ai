package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminUserSummary
import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.ByokSettings
import com.example.data.model.McpAuthType
import com.example.data.model.McpConnectionStatus
import com.example.data.model.McpServerConfig
import com.example.data.model.MyanmarPaymentConfig
import com.example.data.model.SharedAdminConfig
import com.example.data.model.VipEntitlement
import com.example.data.repository.GoogleWorkspacePluginsRepository
import com.example.data.model.VipKeyRecord
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipPaymentRequest
import com.example.data.model.VipPaymentRequestStatus
import com.example.data.model.VipPlanConfig
import com.example.data.model.VipTier
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val AdminVaultAccent = Color(0xFF7C3AED)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlScreen(
    currentUserEmail: String,
    currentSettings: ByokSettings,
    adminUsers: List<AdminUserSummary>,
    isLoadingUsers: Boolean,
    keyTestResults: Map<String, Pair<Boolean, String>>,
    testingKeyId: String?,
    isTestingAllKeys: Boolean = false,
    bulkTestSummary: String? = null,
    fetchedModelsByProvider: Map<String, List<String>> = emptyMap(),
    modelFetchStatus: Map<String, Pair<Boolean, String>> = emptyMap(),
    fetchingModelsProvider: String? = null,
    testingMcpServerId: String? = null,
    mcpServerTestStatuses: Map<String, Triple<McpConnectionStatus, String, List<String>>> = emptyMap(),
    telegramBotRunning: Boolean = false,
    telegramBotStatusLog: String = "",
    adminPaymentRequests: List<VipPaymentRequest> = emptyList(),
    adminVipKeys: List<VipKeyRecord> = emptyList(),
    adminActiveVipAccounts: List<VipEntitlement> = emptyList(),
    isLoadingVipAdmin: Boolean = false,
    vipActionInFlight: Boolean = false,
    onRefreshVipAdmin: () -> Unit = {},
    onReviewPaymentRequest: (requestId: String, approve: Boolean, adminNote: String, durationDaysOverride: Int?) -> Unit = { _, _, _, _ -> },
    onGenerateVipKey: (tier: VipTier, durationDays: Int, note: String, onResult: (VipKeyRecord?, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onRevokeVipKey: (keyCode: String) -> Unit = {},
    onDirectActivateUserVip: (uid: String, tier: VipTier, durationDays: Int, note: String) -> Unit = { _, _, _, _ -> },
    onDirectActivateUserVipByEmail: (email: String, tier: VipTier, durationDays: Int, note: String) -> Unit = { _, _, _, _ -> },
    onFetchModelsForProvider: (provider: AiProvider, apiKey: String, endpointUrl: String) -> Unit = { _, _, _ -> },
    onTestSharedKey: (testId: String, provider: AiProvider, apiKey: String, endpointUrl: String, testCapability: String, selectedModel: String) -> Unit,
    onTestAllKeys: (pools: Map<String, List<ApiKeyEntry>>, endpoints: Map<String, String>) -> Unit = { _, _ -> },
    onTestRuncrateMcp: (url: String, token: String) -> Unit,
    onTestAdminMcpServer: (McpServerConfig) -> Unit = {},
    onTestTelegramBot: (token: String) -> Unit = {},
    onCreateCustomAgent: (agentId: String, baseAgent: String, systemInstruction: String, agentsMd: String, repoUrl: String) -> Unit = { _, _, _, _, _ -> },
    onRefreshUsers: () -> Unit,
    onSaveAdminConfig: (SharedAdminConfig, closeAfterSave: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val normalizedAdminEmail = currentUserEmail.trim().lowercase()
        .ifBlank { SharedAdminConfig.ADMIN_EMAIL }
    val isStrictAdmin = SharedAdminConfig.isAdminEmail(currentUserEmail)
    if (!isStrictAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to chat")
                        }
                    },
                    title = { Text("Admin Control") }
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Admin Control is locked strictly to authorized Admin accounts.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        return
    }

    val existingConfig = currentSettings.sharedAdminConfig
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Vault, 1 = Governance, 2 = VIP & Pay, 3 = Users

    var allowZeroKeyUserAccess by remember(existingConfig.allowZeroKeyUserAccess) {
        mutableStateOf(existingConfig.allowZeroKeyUserAccess)
    }
    var allowProChat by remember(existingConfig.allowProChat) {
        mutableStateOf(existingConfig.allowProChat)
    }
    var allowMakeCode by remember(existingConfig.allowMakeCode) {
        mutableStateOf(existingConfig.allowMakeCode)
    }
    var allowImageGeneration by remember(existingConfig.allowImageGeneration) {
        mutableStateOf(existingConfig.allowImageGeneration)
    }
    var allowBurmeseRecap by remember(existingConfig.allowBurmeseRecap) {
        mutableStateOf(existingConfig.allowBurmeseRecap)
    }
    var allowVideoWorkflows by remember(existingConfig.allowVideoWorkflows) {
        mutableStateOf(existingConfig.allowVideoWorkflows)
    }
    var makeCodeInstructions by remember(existingConfig.makeCodeInstructions) {
        mutableStateOf(existingConfig.makeCodeInstructions)
    }
    val composeContext = LocalContext.current
    val defaultProjectOAuthClientId = remember(composeContext) {
        runCatching {
            composeContext.getString(R.string.default_web_client_id)
        }.getOrDefault("")
    }
    var googleWorkspaceOAuthClientId by remember(existingConfig.googleWorkspaceOAuthClientId, defaultProjectOAuthClientId) {
        mutableStateOf(existingConfig.googleWorkspaceOAuthClientId.ifBlank { defaultProjectOAuthClientId })
    }
    var googleWorkspaceRedirectUri by remember(existingConfig.googleWorkspaceRedirectUri) {
        mutableStateOf(
            GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(existingConfig.googleWorkspaceRedirectUri)
        )
    }
    var autoModelRoutingEnabled by remember(existingConfig.autoModelRoutingEnabled) {
        mutableStateOf(existingConfig.autoModelRoutingEnabled)
    }

    var sharedRuncrateEnabled by remember(existingConfig.sharedRuncrateEnabled) {
        mutableStateOf(existingConfig.sharedRuncrateEnabled)
    }
    var sharedRuncrateUrl by remember(existingConfig.sharedRuncrateUrl) {
        mutableStateOf(existingConfig.sharedRuncrateUrl.ifBlank { McpServerConfig.RUNCRATE_URL })
    }
    var sharedRuncrateToken by remember(existingConfig.sharedRuncrateToken) {
        mutableStateOf(existingConfig.sharedRuncrateToken)
    }
    var showRuncrateToken by remember { mutableStateOf(false) }

    var loginBackgroundVideoUrl by remember(existingConfig.loginBackgroundVideoUrl) {
        mutableStateOf(existingConfig.loginBackgroundVideoUrl)
    }
    var telegramBotToken by remember(existingConfig.telegramBotToken) {
        mutableStateOf(existingConfig.telegramBotToken)
    }
    var showTelegramToken by remember { mutableStateOf(false) }
    var telegramBotEnabled by remember(existingConfig.telegramBotEnabled) {
        mutableStateOf(existingConfig.telegramBotEnabled)
    }
    var telegramBotUsername by remember(existingConfig.telegramBotUsername) {
        mutableStateOf(existingConfig.telegramBotUsername)
    }
    var telegramAllowVisionEdit by remember(existingConfig.telegramAllowVisionEdit) {
        mutableStateOf(existingConfig.telegramAllowVisionEdit)
    }
    var telegramAllowCreativeTools by remember(existingConfig.telegramAllowCreativeTools) {
        mutableStateOf(existingConfig.telegramAllowCreativeTools)
    }
    var telegramAllowExtraction by remember(existingConfig.telegramAllowExtraction) {
        mutableStateOf(existingConfig.telegramAllowExtraction)
    }
    var telegramAllowVoiceAudio by remember(existingConfig.telegramAllowVoiceAudio) {
        mutableStateOf(existingConfig.telegramAllowVoiceAudio)
    }
    var telegramAllowMusic by remember(existingConfig.telegramAllowMusic) {
        mutableStateOf(existingConfig.telegramAllowMusic)
    }

    val loginVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val outDir = File(composeContext.filesDir, "login_bg").apply { mkdirs() }
                val outFile = File(outDir, "login_bg_${System.currentTimeMillis()}.mp4")
                composeContext.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (outFile.exists() && outFile.length() > 0L) {
                    loginBackgroundVideoUrl = outFile.absolutePath
                }
            }
        }
    }

    val providerEndpointsState = remember(existingConfig.providerEndpoints) {
        mutableStateMapOf<String, String>().apply {
            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                put(prov.name, existingConfig.providerEndpoints[prov.name].orEmpty())
            }
        }
    }
    val enabledProvidersState = remember(existingConfig.enabledProviders) {
        mutableStateMapOf<String, Boolean>().apply {
            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                put(prov.name, existingConfig.enabledProviders[prov.name] ?: true)
            }
        }
    }
    val sharedPoolsState = remember(existingConfig.sharedKeyPools) {
        mutableStateMapOf<String, List<ApiKeyEntry>>().apply {
            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                put(prov.name, existingConfig.sharedKeyPools[prov.name].orEmpty())
            }
        }
    }
    val modelOverridesState = remember(existingConfig.defaultModelOverrides) {
        mutableStateMapOf<String, String>().apply {
            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                put(prov.name, existingConfig.defaultModelOverrides[prov.name].orEmpty())
            }
        }
    }
    val customModelsState = remember(existingConfig.customModelsByProvider) {
        mutableStateMapOf<String, List<String>>().apply {
            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                put(prov.name, existingConfig.customModelsByProvider[prov.name].orEmpty())
            }
        }
    }
    var preferredImageProvider by remember(existingConfig.preferredImageProvider) {
        mutableStateOf(existingConfig.preferredImageProvider)
    }
    var preferredImageKeyId by remember(existingConfig.preferredImageKeyId) {
        mutableStateOf(existingConfig.preferredImageKeyId)
    }
    var preferredImageModel by remember(existingConfig.preferredImageModel) {
        mutableStateOf(existingConfig.preferredImageModel)
    }
    var preferredVideoProvider by remember(existingConfig.preferredVideoProvider) {
        mutableStateOf(existingConfig.preferredVideoProvider)
    }
    var preferredVideoKeyId by remember(existingConfig.preferredVideoKeyId) {
        mutableStateOf(existingConfig.preferredVideoKeyId)
    }
    var preferredVideoModel by remember(existingConfig.preferredVideoModel) {
        mutableStateOf(existingConfig.preferredVideoModel)
    }
    val sharedMcpServersState = remember(existingConfig.sharedMcpServers) {
        mutableStateListOf<McpServerConfig>().apply {
            addAll(existingConfig.sharedMcpServers)
        }
    }
    var geminiAgentId by remember(existingConfig.geminiAgentId) {
        mutableStateOf(existingConfig.geminiAgentId.ifBlank { AiProvider.GEMINI_AGENT.defaultModel })
    }
    var geminiAgentBaseAgent by remember(existingConfig.geminiAgentBaseAgent) {
        mutableStateOf(existingConfig.geminiAgentBaseAgent.ifBlank { AiProvider.GEMINI_AGENT.defaultModel })
    }
    var geminiAgentSystemInstruction by remember(existingConfig.geminiAgentSystemInstruction) {
        mutableStateOf(existingConfig.geminiAgentSystemInstruction)
    }
    var geminiAgentWorkspaceMarkdown by remember(existingConfig.geminiAgentWorkspaceMarkdown) {
        mutableStateOf(existingConfig.geminiAgentWorkspaceMarkdown)
    }
    var geminiAgentRepoUrl by remember(existingConfig.geminiAgentRepoUrl) {
        mutableStateOf(existingConfig.geminiAgentRepoUrl)
    }
    val vipPlansState = remember(existingConfig.vipPlans) {
        mutableStateMapOf<VipTier, VipPlanConfig>().apply {
            VipMembershipPolicy.sanitizePlans(existingConfig.vipPlans).forEach { plan ->
                put(plan.tier, plan)
            }
        }
    }
    var myanmarPaymentState by remember(existingConfig.myanmarPaymentConfig) {
        mutableStateOf(existingConfig.myanmarPaymentConfig)
    }

    val primaryChatProviders = remember {
        listOf(
            AiProvider.GEMINI,
            AiProvider.GEMINI_AGENT,
            AiProvider.FREEMODEL,
            AiProvider.OPENAI,
            AiProvider.ANTHROPIC,
            AiProvider.DEEPSEEK,
            AiProvider.APINEX,
            AiProvider.OPENROUTER,
            AiProvider.GROQ,
            AiProvider.KILO,
            AiProvider.CLOUDFLARE,
            AiProvider.Z_AI,
            AiProvider.KIMI
        )
    }
    val extraChatProviders = remember {
        listOf(AiProvider.GROK)
    }
    val imageProviders = remember {
        listOf(AiProvider.GEMINI_NANO_BANANA, AiProvider.NANO_BANANA, AiProvider.SEEDREAM_ARK, AiProvider.FAL_AI)
    }
    val videoProviders = remember {
        listOf(
            AiProvider.KIE_AI,
            AiProvider.GEMINI_OMNI_FLASH,
            AiProvider.FREEMODEL_VIDEO,
            AiProvider.KLING,
            AiProvider.RUNWAY,
            AiProvider.PIAPI_MINIMAX,
            AiProvider.ATLASCLOUD
        )
    }
    val voiceProviders = remember {
        listOf(AiProvider.ELEVENLABS, AiProvider.MINIMAX_MUSIC)
    }
    val searchStorageProviders = remember {
        listOf(AiProvider.SEARCH_API, AiProvider.SUPABASE)
    }
    val stockProviders = remember {
        listOf(AiProvider.PEXELS, AiProvider.PIXABAY)
    }
    val makeCodeProviders = remember {
        listOf(AiProvider.FIRECRAWL, AiProvider.E2B, AiProvider.VERCEL)
    }

    fun activeKeyCountFor(providers: List<AiProvider>): Int = providers.sumOf { prov ->
        if (enabledProvidersState[prov.name] != false) {
            sharedPoolsState[prov.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() }
        } else 0
    }

    val allVaultProviders = remember {
        (primaryChatProviders + extraChatProviders + makeCodeProviders + imageProviders + videoProviders + voiceProviders + searchStorageProviders + stockProviders).distinct()
    }
    val enabledProvidersCount = allVaultProviders.count { enabledProvidersState[it.name] != false }
    val chatActiveCount = activeKeyCountFor(primaryChatProviders + extraChatProviders)
    val imageActiveCount = activeKeyCountFor(imageProviders)
    val videoActiveCount = activeKeyCountFor(videoProviders)
    val voiceActiveCount = activeKeyCountFor(voiceProviders)
    val searchStorageActiveCount = activeKeyCountFor(searchStorageProviders)
    val stockActiveCount = activeKeyCountFor(stockProviders)
    val makeCodeActiveCount = activeKeyCountFor(makeCodeProviders)
    val hasBuiltinGeminiKey = ByokSettings.builtinGeminiKeyOrNull() != null
    val builtinGeminiCount = if (hasBuiltinGeminiKey &&
        enabledProvidersState[AiProvider.GEMINI.name] != false
    ) 1 else 0
    val totalVaultKeys = chatActiveCount + imageActiveCount + videoActiveCount + voiceActiveCount + searchStorageActiveCount + stockActiveCount + makeCodeActiveCount
    val totalEffectiveKeys = totalVaultKeys + builtinGeminiCount
    val poolIsActive = allowZeroKeyUserAccess && totalEffectiveKeys > 0

    var chatSectionExpanded by remember { mutableStateOf(true) }
    var moreChatExpanded by remember { mutableStateOf(false) }
    var makeCodeSectionExpanded by remember { mutableStateOf(true) }
    var imageSectionExpanded by remember { mutableStateOf(true) }
    var videoSectionExpanded by remember { mutableStateOf(true) }
    var voiceSectionExpanded by remember { mutableStateOf(true) }
    var searchStorageSectionExpanded by remember { mutableStateOf(true) }
    var stockSectionExpanded by remember { mutableStateOf(true) }
    var expandedProvider by remember { mutableStateOf<AiProvider?>(AiProvider.GEMINI) }

    val draftKeyInputs = remember { mutableStateMapOf<String, String>() }
    val draftKeyLabels = remember { mutableStateMapOf<String, String>() }

    fun flushAllPendingDraftKeys() {
        draftKeyInputs.forEach { (provName, rawText) ->
            val prov = AiProvider.entries.firstOrNull { it.name == provName } ?: return@forEach
            val parsedTokens = parseAdminPastedKeys(rawText)
            if (parsedTokens.isNotEmpty()) {
                val existing = sharedPoolsState[provName].orEmpty()
                val labelBase = draftKeyLabels[provName].orEmpty().trim()
                val additions = parsedTokens
                    .filter { tok -> existing.none { it.apiKey.trim() == tok } }
                    .mapIndexed { idx, tok ->
                        ApiKeyEntry(
                            id = UUID.randomUUID().toString().take(8),
                            label = if (labelBase.isNotBlank()) {
                                if (parsedTokens.size > 1) "$labelBase #${idx + 1}" else labelBase
                            } else {
                                "${prov.displayName} #${existing.size + idx + 1}"
                            },
                            apiKey = tok,
                            enabled = true
                        )
                    }
                if (additions.isNotEmpty()) {
                    sharedPoolsState[provName] = existing + additions
                }
                draftKeyInputs[provName] = ""
                draftKeyLabels[provName] = ""
            }
        }
    }

    var bulkImportText by remember { mutableStateOf("") }
    var bulkSelectedFallbackProvider by remember { mutableStateOf<AiProvider?>(null) }
    var bulkImportFeedback by remember { mutableStateOf<String?>(null) }

    fun buildCurrentAdminConfig(): SharedAdminConfig = SharedAdminConfig(
        allowZeroKeyUserAccess = allowZeroKeyUserAccess,
        allowProChat = allowProChat,
        allowMakeCode = allowMakeCode,
        allowImageGeneration = allowImageGeneration,
        allowBurmeseRecap = allowBurmeseRecap,
        allowVideoWorkflows = allowVideoWorkflows,
        makeCodeInstructions = makeCodeInstructions.trim().take(2500),
        sharedRuncrateEnabled = sharedRuncrateEnabled,
        sharedRuncrateUrl = sharedRuncrateUrl.trim(),
        sharedRuncrateToken = sharedRuncrateToken.trim(),
        providerEndpoints = providerEndpointsState.mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() },
        enabledProviders = enabledProvidersState.toMap(),
        sharedKeyPools = sharedPoolsState.toMap(),
        defaultModelOverrides = modelOverridesState.mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() },
        customModelsByProvider = customModelsState.mapValues { (_, list) ->
            list.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }.filterValues { it.isNotEmpty() },
        preferredImageProvider = preferredImageProvider.trim(),
        preferredImageKeyId = preferredImageKeyId.trim(),
        preferredImageModel = preferredImageModel.trim(),
        preferredVideoProvider = preferredVideoProvider.trim(),
        preferredVideoKeyId = preferredVideoKeyId.trim(),
        preferredVideoModel = preferredVideoModel.trim(),
        sharedMcpServers = sharedMcpServersState.toList(),
        geminiAgentId = geminiAgentId.trim().ifBlank { AiProvider.GEMINI_AGENT.defaultModel },
        geminiAgentBaseAgent = geminiAgentBaseAgent.trim().ifBlank { AiProvider.GEMINI_AGENT.defaultModel },
        geminiAgentSystemInstruction = geminiAgentSystemInstruction.trim().take(2500),
        geminiAgentWorkspaceMarkdown = geminiAgentWorkspaceMarkdown.trim().take(4000),
        geminiAgentRepoUrl = geminiAgentRepoUrl.trim().take(400),
        googleWorkspaceOAuthClientId = googleWorkspaceOAuthClientId.trim().take(240),
        googleWorkspaceRedirectUri = GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(googleWorkspaceRedirectUri),
        autoModelRoutingEnabled = autoModelRoutingEnabled,
        loginBackgroundVideoUrl = loginBackgroundVideoUrl.trim().take(1024),
        telegramBotToken = telegramBotToken.trim().take(256),
        telegramBotEnabled = telegramBotEnabled,
        telegramBotUsername = telegramBotUsername.trim().take(128),
        telegramAllowVisionEdit = telegramAllowVisionEdit,
        telegramAllowCreativeTools = telegramAllowCreativeTools,
        telegramAllowExtraction = telegramAllowExtraction,
        telegramAllowVoiceAudio = telegramAllowVoiceAudio,
        telegramAllowMusic = telegramAllowMusic,
        vipPlans = VipTier.entries.map { tier ->
            (vipPlansState[tier] ?: VipMembershipPolicy.planFor(tier, emptyList())).sanitized()
        },
        myanmarPaymentConfig = myanmarPaymentState,
        updatedByEmail = normalizedAdminEmail,
        updatedAtMs = System.currentTimeMillis()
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
                            .testTag("admin_back_button")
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
                            text = "Admin Control",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EmeraldSuccess.copy(alpha = 0.13f),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("admin_verified_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Verified Admin",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = normalizedAdminEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$totalEffectiveKeys active key(s) in pool",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (poolIsActive) EmeraldSuccess else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (allowZeroKeyUserAccess) {
                                "Zero-key user access enabled"
                            } else {
                                "Shared user pool paused"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            flushAllPendingDraftKeys()
                            onSaveAdminConfig(buildCurrentAdminConfig(), true)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_admin_config_button")
                    ) {
                        Text("Save & Publish", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live Shared Pool Summary & Account Health Card
                LiveSharedPoolSummaryCard(
                    adminEmail = normalizedAdminEmail,
                    poolIsActive = poolIsActive,
                    allowZeroKeyUserAccess = allowZeroKeyUserAccess,
                    hasBuiltinGeminiKey = hasBuiltinGeminiKey && enabledProvidersState[AiProvider.GEMINI.name] != false,
                    enabledProvidersCount = enabledProvidersCount,
                    totalProvidersCount = allVaultProviders.size,
                    syncedUsersCount = adminUsers.size,
                    chatCount = chatActiveCount + builtinGeminiCount,
                    imageCount = imageActiveCount,
                    videoCount = videoActiveCount,
                    voiceCount = voiceActiveCount,
                    searchDbCount = searchStorageActiveCount,
                    stockCount = stockActiveCount,
                    makeCodeCount = makeCodeActiveCount,
                    totalKeys = totalEffectiveKeys,
                    isTestingAllKeys = isTestingAllKeys,
                    bulkTestSummary = bulkTestSummary,
                    onTestAllKeys = {
                        onTestAllKeys(sharedPoolsState.toMap(), providerEndpointsState.toMap())
                    },
                    onToggleZeroKey = { allowZeroKeyUserAccess = it }
                )

                // Segmented View Switcher
                val pendingReqCount = adminPaymentRequests.count {
                    VipPaymentRequestStatus.fromRaw(it.status) == VipPaymentRequestStatus.PENDING
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminSectionPillTab(
                        label = "Vault",
                        icon = Icons.Rounded.Key,
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier.testTag("admin_tab_vault")
                    )
                    AdminSectionPillTab(
                        label = "Governance",
                        icon = Icons.Rounded.ToggleOn,
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier.testTag("admin_tab_governance")
                    )
                    AdminSectionPillTab(
                        label = if (pendingReqCount > 0) "VIP ($pendingReqCount)" else "VIP & Pay",
                        icon = Icons.Rounded.Payments,
                        selected = activeTab == 2,
                        onClick = {
                            activeTab = 2
                            onRefreshVipAdmin()
                        },
                        modifier = Modifier.testTag("admin_tab_vip")
                    )
                    AdminSectionPillTab(
                        label = "Users (${adminUsers.size})",
                        icon = Icons.Rounded.Group,
                        selected = activeTab == 3,
                        onClick = {
                            activeTab = 3
                            onRefreshUsers()
                        },
                        modifier = Modifier.testTag("admin_tab_users")
                    )
                }

                when (activeTab) {
                    0 -> {
                        BulkKeyPoolImportCard(
                            rawText = bulkImportText,
                            onRawTextChange = { bulkImportText = it },
                            selectedFallbackProvider = bulkSelectedFallbackProvider,
                            onSelectFallbackProvider = { bulkSelectedFallbackProvider = it },
                            selectableProviders = allVaultProviders,
                            feedbackMessage = bulkImportFeedback,
                            onImportAll = {
                                val tokens = parseAdminPastedKeys(bulkImportText)
                                if (tokens.isEmpty()) {
                                    bulkImportFeedback = "Paste at least one valid API key (1 per line or comma-separated)."
                                } else {
                                    val perProviderAdded = linkedMapOf<AiProvider, Int>()
                                    var skippedDuplicates = 0
                                    tokens.forEach { tok ->
                                        val targetProv = bulkSelectedFallbackProvider
                                            ?: ByokSettings.detectProviderForKey(tok)
                                            ?: AiProvider.GEMINI
                                        val existingList = sharedPoolsState[targetProv.name].orEmpty()
                                        if (existingList.any { it.apiKey.trim() == tok }) {
                                            skippedDuplicates++
                                        } else {
                                            val newEntry = ApiKeyEntry(
                                                id = UUID.randomUUID().toString().take(8),
                                                label = "${targetProv.displayName} #${existingList.size + 1}",
                                                apiKey = tok,
                                                enabled = true
                                            )
                                            sharedPoolsState[targetProv.name] = existingList + newEntry
                                            enabledProvidersState[targetProv.name] = true
                                            if (targetProv == AiProvider.APINEX &&
                                                providerEndpointsState[targetProv.name].isNullOrBlank()
                                            ) {
                                                providerEndpointsState[targetProv.name] = AiProvider.APINEX.baseUrl
                                            }
                                            perProviderAdded[targetProv] = (perProviderAdded[targetProv] ?: 0) + 1
                                        }
                                    }
                                    val totalImported = perProviderAdded.values.sum()
                                    bulkImportFeedback = if (totalImported > 0) {
                                        val breakdown = perProviderAdded.entries.joinToString(", ") { (prov, cnt) ->
                                            "$cnt ${prov.displayName}"
                                        }
                                        val dupNote = if (skippedDuplicates > 0) " ($skippedDuplicates duplicate skipped)" else ""
                                        bulkImportText = ""
                                        onSaveAdminConfig(buildCurrentAdminConfig(), false)
                                        "Imported $totalImported key(s) to shared pool: $breakdown$dupNote"
                                    } else {
                                        "All $skippedDuplicates pasted key(s) are already in the pool."
                                    }
                                }
                            }
                        )

                        // 1. AI Chat & Coding
                        VaultCategorySection(
                            title = "AI Chat & Coding",
                            subtitle = "Gemini (+Imagen/Veo), ChatGPT, Claude (+Vision), DeepSeek, APInex, OpenRouter, Groq",
                            icon = Icons.Rounded.SmartToy,
                            activeKeyCount = chatActiveCount + builtinGeminiCount,
                            expanded = chatSectionExpanded,
                            onToggleExpand = { chatSectionExpanded = !chatSectionExpanded },
                            testTag = "section_chat_reasoning"
                        ) {
                            primaryChatProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.GEMINI -> "Chat + Google Search Grounding + Imagen & Veo · Built-in + Pool"
                                        AiProvider.GEMINI_AGENT -> "antigravity-preview-09-2026 · Remote Agent, Sandbox & Files (/agent)"
                                        AiProvider.FREEMODEL -> "freemodel.in/v1 · claude-opus-5-5 · Chat, Vision & MakeCode"
                                        AiProvider.OPENAI -> "ChatGPT + OpenAI Image · gpt-4o"
                                        AiProvider.ANTHROPIC -> "Claude API + Claude Vision · claude-sonnet-4-5"
                                        AiProvider.DEEPSEEK -> "DeepSeek V3 / Reasoner · deepseek-chat · deepseek-reasoner"
                                        AiProvider.APINEX -> "https://api.apinex.bond/v1 · claude-fable-5.2, claude-opus-5.5"
                                        AiProvider.OPENROUTER -> "claude-sonnet-4.5 · gpt-4o · deepseek-r1 · nano-banana-3"
                                        AiProvider.GROQ -> "llama-3.3-70b · Groq Whisper Speech-to-Text"
                                        AiProvider.KILO -> "Kilo AI Gateway · Multi-Model Coding"
                                        AiProvider.CLOUDFLARE -> "Cloudflare Workers AI · Edge Inference"
                                        AiProvider.Z_AI -> "glm-4.5 · Reasoning & Multilingual"
                                        AiProvider.KIMI -> "moonshot-v1 · kimi-k2 Long Context"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    customModels = customModelsState[prov.name].orEmpty(),
                                    onUpdateCustomModels = { customModelsState[prov.name] = it },
                                    fetchedModels = fetchedModelsByProvider[prov.name].orEmpty(),
                                    modelFetchStatus = modelFetchStatus[prov.name],
                                    isFetchingModels = fetchingModelsProvider == prov.name,
                                    onFetchModels = { key ->
                                        onFetchModelsForProvider(prov, key, providerEndpointsState[prov.name].orEmpty())
                                    },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    preferredImageKeyId = if (preferredImageProvider.equals(prov.name, ignoreCase = true)) preferredImageKeyId else "",
                                    onSelectPrimaryImageKey = if (prov.supportsImageTest()) {
                                        { entry ->
                                            preferredImageProvider = prov.name
                                            preferredImageKeyId = entry.id
                                            preferredImageModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                        }
                                    } else null,
                                    preferredVideoKeyId = if (preferredVideoProvider.equals(prov.name, ignoreCase = true)) preferredVideoKeyId else "",
                                    onSelectPrimaryVideoKey = if (prov.supportsVideoTest()) {
                                        { entry ->
                                            preferredVideoProvider = prov.name
                                            preferredVideoKeyId = entry.id
                                            preferredVideoModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                        }
                                    } else null,
                                    extraContent = if (prov == AiProvider.GEMINI_AGENT) {
                                        {
                                            GeminiAgentCustomConfigBox(
                                                agentId = geminiAgentId,
                                                onAgentIdChange = { geminiAgentId = it },
                                                baseAgent = geminiAgentBaseAgent,
                                                onBaseAgentChange = { geminiAgentBaseAgent = it },
                                                systemInstruction = geminiAgentSystemInstruction,
                                                onSystemInstructionChange = { geminiAgentSystemInstruction = it },
                                                agentsMd = geminiAgentWorkspaceMarkdown,
                                                onAgentsMdChange = { geminiAgentWorkspaceMarkdown = it },
                                                repoUrl = geminiAgentRepoUrl,
                                                onRepoUrlChange = { geminiAgentRepoUrl = it },
                                                hasActiveKey = activeKeyCountFor(listOf(AiProvider.GEMINI_AGENT, AiProvider.GEMINI)) + builtinGeminiCount > 0,
                                                createResult = keyTestResults["__gemini_agent_create"],
                                                isCreating = testingKeyId == "__gemini_agent_create",
                                                onCreateCustomAgent = {
                                                    onCreateCustomAgent(
                                                        geminiAgentId,
                                                        geminiAgentBaseAgent,
                                                        geminiAgentSystemInstruction,
                                                        geminiAgentWorkspaceMarkdown,
                                                        geminiAgentRepoUrl
                                                    )
                                                }
                                            )
                                        }
                                    } else null,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }

                            TextButton(
                                onClick = { moreChatExpanded = !moreChatExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (moreChatExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (moreChatExpanded) "Hide Grok" else "More Direct Providers (Grok)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            AnimatedVisibility(visible = moreChatExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    extraChatProviders.forEach { prov ->
                                        ProviderVaultCard(
                                            provider = prov,
                                            providerSubtitle = "${prov.defaultModel} · Failover Pool",
                                            isExpanded = expandedProvider == prov,
                                            onToggleExpand = {
                                                expandedProvider = if (expandedProvider == prov) null else prov
                                            },
                                            providerEnabled = enabledProvidersState[prov.name] ?: true,
                                            onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                            endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                            onEndpointChange = { providerEndpointsState[prov.name] = it },
                                            selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                            onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                            customModels = customModelsState[prov.name].orEmpty(),
                                            onUpdateCustomModels = { customModelsState[prov.name] = it },
                                            fetchedModels = fetchedModelsByProvider[prov.name].orEmpty(),
                                            modelFetchStatus = modelFetchStatus[prov.name],
                                            isFetchingModels = fetchingModelsProvider == prov.name,
                                            onFetchModels = { key ->
                                                onFetchModelsForProvider(prov, key, providerEndpointsState[prov.name].orEmpty())
                                            },
                                            keys = sharedPoolsState[prov.name].orEmpty(),
                                            onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                            draftKey = draftKeyInputs[prov.name].orEmpty(),
                                            onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                            draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                            onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                            keyTestResults = keyTestResults,
                                            testingKeyId = testingKeyId,
                                            preferredImageKeyId = if (preferredImageProvider.equals(prov.name, ignoreCase = true)) preferredImageKeyId else "",
                                            onSelectPrimaryImageKey = if (prov.supportsImageTest()) {
                                                { entry ->
                                                    preferredImageProvider = prov.name
                                                    preferredImageKeyId = entry.id
                                                    preferredImageModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                                }
                                            } else null,
                                            onTestSharedKey = onTestSharedKey
                                        )
                                    }
                                }
                            }
                        }

                        // 2. MakeCode Config, AI Instructions & APIs
                        VaultCategorySection(
                            title = "MakeCode Config & APIs",
                            subtitle = "AI Instructions · Firecrawl Web Scraping · E2B Sandbox · Vercel Deploy",
                            icon = Icons.Rounded.Code,
                            activeKeyCount = makeCodeActiveCount,
                            expanded = makeCodeSectionExpanded,
                            onToggleExpand = { makeCodeSectionExpanded = !makeCodeSectionExpanded },
                            testTag = "section_makecode_config"
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "MakeCode AI Instructions & Stack Info",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Custom instructions, UI design rules, and stack defaults injected automatically whenever users run MakeCode.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = makeCodeInstructions,
                                        onValueChange = { makeCodeInstructions = it.take(2500) },
                                        label = { Text("MakeCode AI System Instructions (optional)") },
                                        placeholder = {
                                            Text("e.g. Build clean React + TypeScript + Tailwind UIs with accessible contrast, responsive mobile layouts, and clean state hooks.")
                                        },
                                        minLines = 3,
                                        maxLines = 6,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("makecode_instructions_input")
                                    )
                                    val codePoolSummary = remember(
                                        sharedPoolsState.toMap(),
                                        enabledProvidersState.toMap(),
                                        builtinGeminiCount
                                    ) {
                                        val gem = (if (enabledProvidersState[AiProvider.GEMINI.name] != false) {
                                            sharedPoolsState[AiProvider.GEMINI.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() } + builtinGeminiCount
                                        } else 0)
                                        val fmCnt = if (enabledProvidersState[AiProvider.FREEMODEL.name] != false) {
                                            sharedPoolsState[AiProvider.FREEMODEL.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() }
                                        } else 0
                                        val orCnt = if (enabledProvidersState[AiProvider.OPENROUTER.name] != false) {
                                            sharedPoolsState[AiProvider.OPENROUTER.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() }
                                        } else 0
                                        val groqCnt = if (enabledProvidersState[AiProvider.GROQ.name] != false) {
                                            sharedPoolsState[AiProvider.GROQ.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() }
                                        } else 0
                                        val oaiCnt = if (enabledProvidersState[AiProvider.OPENAI.name] != false) {
                                            sharedPoolsState[AiProvider.OPENAI.name].orEmpty().count { it.enabled && it.apiKey.isNotBlank() }
                                        } else 0
                                        "AI Code Pool: FreeModel ($fmCnt) · Gemini ($gem) · OpenRouter ($orCnt) · Groq ($groqCnt) · ChatGPT ($oaiCnt) · Live Preview: Built-in"
                                    }
                                    Text(
                                        text = codePoolSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = EmeraldSuccess
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Google Workspace OAuth Client ID (Settings → Plugins)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Used by Settings → Plugins for full-page Google OAuth 2.0 redirect & incremental scope authorization across all 12 Google Workspace apps. Whitelist the Authorized Redirect URI below in Google Cloud Console.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = googleWorkspaceOAuthClientId,
                                        onValueChange = { googleWorkspaceOAuthClientId = it.trim().take(240) },
                                        label = { Text("Google OAuth 2.0 Web Client ID") },
                                        placeholder = { Text("Paste Google Cloud Web Client ID") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_oauth_client_id_input")
                                    )
                                    OutlinedTextField(
                                        value = googleWorkspaceRedirectUri,
                                        onValueChange = { googleWorkspaceRedirectUri = it.trim().take(240) },
                                        label = { Text("Authorized Redirect URI") },
                                        placeholder = { Text(GoogleWorkspacePluginsRepository.LOOPBACK_REDIRECT_URI) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_oauth_redirect_uri_input")
                                    )
                                    val resolvedCanonicalRedirect = GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(googleWorkspaceRedirectUri)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Copy Redirect URI for Google Cloud Console",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = resolvedCanonicalRedirect,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = StudioMonoFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val cm = composeContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("OAuth Redirect URI", resolvedCanonicalRedirect))
                                                    Toast.makeText(composeContext, "Copied Redirect URI", Toast.LENGTH_SHORT).show()
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_copy_redirect_uri_button")
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Redirect URI", modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (defaultProjectOAuthClientId.isNotBlank() && googleWorkspaceOAuthClientId != defaultProjectOAuthClientId) {
                                            OutlinedButton(
                                                onClick = { googleWorkspaceOAuthClientId = defaultProjectOAuthClientId },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Use Project Web Client ID")
                                            }
                                        }
                                        if (googleWorkspaceRedirectUri != GoogleWorkspacePluginsRepository.LOOPBACK_REDIRECT_URI) {
                                            OutlinedButton(
                                                onClick = { googleWorkspaceRedirectUri = GoogleWorkspacePluginsRepository.LOOPBACK_REDIRECT_URI },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Reset Default URI")
                                            }
                                        }
                                    }
                                }
                            }

                            makeCodeProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.FIRECRAWL -> "api.firecrawl.dev/v1 · Website URL Reader for Chat & MakeCode"
                                        AiProvider.E2B -> "api.e2b.dev · Cloud Sandbox Verification (Built-in Live Preview also active)"
                                        AiProvider.VERCEL -> "api.vercel.com · Optional Live HTML/Preview Deployment"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                        }

                        // 3. Image Generation & Understanding
                        VaultCategorySection(
                            title = "Image Generation & Understanding",
                            subtitle = "Gemini Nano Banana (via Gemini keys), Seedream 4.5, OpenAI Image, fal.ai Flux",
                            icon = Icons.Rounded.Image,
                            activeKeyCount = imageActiveCount,
                            expanded = imageSectionExpanded,
                            onToggleExpand = { imageSectionExpanded = !imageSectionExpanded },
                            testTag = "section_image_generation"
                        ) {
                            Text(
                                text = buildString {
                                    if (preferredImageProvider.isNotBlank()) {
                                        val prefDisplay = AiProvider.entries.firstOrNull { it.name == preferredImageProvider }?.displayName ?: preferredImageProvider
                                        append("Primary Image: $prefDisplay · ")
                                    }
                                    append("Active Gemini keys power Nano Banana; Kie AI (`kling-4-0/image`), OpenRouter & fal.ai auto-fail over on 429/402.")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (preferredImageProvider.isNotBlank()) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            imageProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.GEMINI_NANO_BANANA -> "v1beta/interactions · 8K, 14 Refs, Google Search, Transparent PNG"
                                        AiProvider.SEEDREAM_ARK -> "Volcengine Ark · Seedream 4.5 & Seedance Video"
                                        AiProvider.NANO_BANANA -> "AI Nano Banana · Photo Gen & 2-Photo Edit"
                                        AiProvider.FAL_AI -> "fal.ai · Flux Image & Kling/Minimax Video"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    customModels = customModelsState[prov.name].orEmpty(),
                                    onUpdateCustomModels = { customModelsState[prov.name] = it },
                                    fetchedModels = fetchedModelsByProvider[prov.name].orEmpty(),
                                    modelFetchStatus = modelFetchStatus[prov.name],
                                    isFetchingModels = fetchingModelsProvider == prov.name,
                                    onFetchModels = { key ->
                                        onFetchModelsForProvider(prov, key, providerEndpointsState[prov.name].orEmpty())
                                    },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    preferredImageKeyId = if (preferredImageProvider.equals(prov.name, ignoreCase = true)) preferredImageKeyId else "",
                                    onSelectPrimaryImageKey = if (prov.supportsImageTest()) {
                                        { entry ->
                                            preferredImageProvider = prov.name
                                            preferredImageKeyId = entry.id
                                            preferredImageModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                        }
                                    } else null,
                                    preferredVideoKeyId = if (preferredVideoProvider.equals(prov.name, ignoreCase = true)) preferredVideoKeyId else "",
                                    onSelectPrimaryVideoKey = if (prov.supportsVideoTest()) {
                                        { entry ->
                                            preferredVideoProvider = prov.name
                                            preferredVideoKeyId = entry.id
                                            preferredVideoModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                        }
                                    } else null,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                        }

                        // 3. Video (I2V & T2V) with Auto-Failover on 402 & Errors
                        VaultCategorySection(
                            title = "Video (I2V & T2V)",
                            subtitle = "Kie AI (LTX 2.5 / Veo 3.1 / Kling 4.0), Gemini Omni Flash, FreeModel, Kling, Runway, MiniMax",
                            icon = Icons.Rounded.Movie,
                            activeKeyCount = videoActiveCount,
                            expanded = videoSectionExpanded,
                            onToggleExpand = { videoSectionExpanded = !videoSectionExpanded },
                            testTag = "section_video_i2v"
                        ) {
                            Text(
                                text = buildString {
                                    if (preferredVideoProvider.isNotBlank()) {
                                        val prefDisplay = AiProvider.entries.firstOrNull { it.name == preferredVideoProvider }?.displayName ?: preferredVideoProvider
                                        append("Primary Video: $prefDisplay · ")
                                    }
                                    append("Immediate 402/503/Error Failover across all active Video providers.")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (preferredVideoProvider.isNotBlank()) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            videoProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.KIE_AI -> "api.kie.ai · ltx/2-5-fast-text-to-video, veo-3-1, kling-4-0/image"
                                        AiProvider.GEMINI_OMNI_FLASH -> "gemini-omni-1.2-flash · T2V, 6-Frame I2V, Video Edit & Extend"
                                        AiProvider.FREEMODEL_VIDEO -> "freemodel.in/v1/videos · veo-3.1 (Text & Image-to-Video)"
                                        AiProvider.KLING -> "Kling Video · kling-v1-6 (I2V & T2V)"
                                        AiProvider.RUNWAY -> "Runway Gen-4 / Gen-3 · gen4_turbo"
                                        AiProvider.PIAPI_MINIMAX -> "MiniMax PiAPI · Qubico/minimax-h3 · img2video"
                                        AiProvider.ATLASCLOUD -> "AtlasCloud Video · wan-2.1 t2v/i2v · kling-v1.6"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    customModels = customModelsState[prov.name].orEmpty(),
                                    onUpdateCustomModels = { customModelsState[prov.name] = it },
                                    fetchedModels = fetchedModelsByProvider[prov.name].orEmpty(),
                                    modelFetchStatus = modelFetchStatus[prov.name],
                                    isFetchingModels = fetchingModelsProvider == prov.name,
                                    onFetchModels = { key ->
                                        onFetchModelsForProvider(prov, key, providerEndpointsState[prov.name].orEmpty())
                                    },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    preferredImageKeyId = if (preferredImageProvider.equals(prov.name, ignoreCase = true)) preferredImageKeyId else "",
                                    onSelectPrimaryImageKey = if (prov.supportsImageTest()) {
                                        { entry ->
                                            preferredImageProvider = prov.name
                                            preferredImageKeyId = entry.id
                                            preferredImageModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                        }
                                    } else null,
                                    preferredVideoKeyId = if (preferredVideoProvider.equals(prov.name, ignoreCase = true)) preferredVideoKeyId else "",
                                    onSelectPrimaryVideoKey = { entry ->
                                        preferredVideoProvider = prov.name
                                        preferredVideoKeyId = entry.id
                                        preferredVideoModel = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel }
                                    },
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                        }

                        // 4. Voice & Speech
                        VaultCategorySection(
                            title = "Voice & Speech",
                            subtitle = "ElevenLabs TTS, Groq Whisper Speech-to-Text, MiniMax Music AI",
                            icon = Icons.Rounded.GraphicEq,
                            activeKeyCount = voiceActiveCount,
                            expanded = voiceSectionExpanded,
                            onToggleExpand = { voiceSectionExpanded = !voiceSectionExpanded },
                            testTag = "section_voice_speech"
                        ) {
                            Text(
                                text = "Speech-to-Text (Groq Whisper) automatically uses active Groq keys from AI Chat & Coding.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            voiceProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.ELEVENLABS -> "ElevenLabs API · AI Voice & Read-Aloud Synthesis"
                                        AiProvider.MINIMAX_MUSIC -> "MiniMax Music AI · music-1.5 & Vocals"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    customModels = customModelsState[prov.name].orEmpty(),
                                    onUpdateCustomModels = { customModelsState[prov.name] = it },
                                    fetchedModels = fetchedModelsByProvider[prov.name].orEmpty(),
                                    modelFetchStatus = modelFetchStatus[prov.name],
                                    isFetchingModels = fetchingModelsProvider == prov.name,
                                    onFetchModels = { key ->
                                        onFetchModelsForProvider(prov, key, providerEndpointsState[prov.name].orEmpty())
                                    },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                        }

                        // 5. Web Search, File Storage, History & Remote MCP
                        VaultCategorySection(
                            title = "Web Search, Storage & MCP",
                            subtitle = "Tavily / Serper Search API, Supabase DB & Storage, Remote MCP Servers",
                            icon = Icons.Rounded.Hub,
                            activeKeyCount = searchStorageActiveCount +
                                sharedMcpServersState.count { it.enabled && it.url.isNotBlank() } +
                                (if (sharedRuncrateEnabled && sharedRuncrateUrl.isNotBlank()) 1 else 0),
                            expanded = searchStorageSectionExpanded,
                            onToggleExpand = { searchStorageSectionExpanded = !searchStorageSectionExpanded },
                            testTag = "section_search_storage_mcp"
                        ) {
                            searchStorageProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.SEARCH_API -> "Tavily (tvly-) or Serper · Real-Time Web Grounding"
                                        AiProvider.SUPABASE -> "Supabase Service Key · Storage & PostgreSQL History"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                            RemoteMcpServersAdminCard(
                                servers = sharedMcpServersState,
                                testingMcpServerId = testingMcpServerId,
                                liveStatuses = mcpServerTestStatuses,
                                onAddOrUpdateServer = { srv ->
                                    val idx = sharedMcpServersState.indexOfFirst { it.id == srv.id }
                                    if (idx >= 0) sharedMcpServersState[idx] = srv
                                    else sharedMcpServersState.add(srv)
                                },
                                onDeleteServer = { srvId ->
                                    sharedMcpServersState.removeAll { it.id == srvId }
                                },
                                onTestServer = onTestAdminMcpServer
                            )
                            RuncrateMcpVaultCard(
                                enabled = sharedRuncrateEnabled,
                                onToggleEnabled = { sharedRuncrateEnabled = it },
                                url = sharedRuncrateUrl,
                                onUrlChange = { sharedRuncrateUrl = it },
                                token = sharedRuncrateToken,
                                onTokenChange = { sharedRuncrateToken = it },
                                showToken = showRuncrateToken,
                                onToggleShowToken = { showRuncrateToken = !showRuncrateToken },
                                testResult = keyTestResults["__runcrate"],
                                isTesting = testingKeyId == "__runcrate",
                                onTest = { onTestRuncrateMcp(sharedRuncrateUrl, sharedRuncrateToken) }
                            )
                        }

                        // 5. Stock Media
                        VaultCategorySection(
                            title = "Stock Media",
                            subtitle = "Pexels & Pixabay Stock Photos and B-Roll",
                            icon = Icons.Rounded.PhotoLibrary,
                            activeKeyCount = stockActiveCount,
                            expanded = stockSectionExpanded,
                            onToggleExpand = { stockSectionExpanded = !stockSectionExpanded },
                            testTag = "section_stock_media"
                        ) {
                            stockProviders.forEach { prov ->
                                ProviderVaultCard(
                                    provider = prov,
                                    providerSubtitle = when (prov) {
                                        AiProvider.PEXELS -> "api.pexels.com/v1 · Royalty-Free Photos"
                                        AiProvider.PIXABAY -> "pixabay.com/api · Stock Images & Clips"
                                        else -> prov.defaultModel
                                    },
                                    isExpanded = expandedProvider == prov,
                                    onToggleExpand = {
                                        expandedProvider = if (expandedProvider == prov) null else prov
                                    },
                                    providerEnabled = enabledProvidersState[prov.name] ?: true,
                                    onToggleProviderEnabled = { enabledProvidersState[prov.name] = it },
                                    endpointValue = providerEndpointsState[prov.name].orEmpty(),
                                    onEndpointChange = { providerEndpointsState[prov.name] = it },
                                    selectedModelOverride = modelOverridesState[prov.name].orEmpty().ifBlank { prov.defaultModel },
                                    onSelectModelOverride = { modelOverridesState[prov.name] = it },
                                    keys = sharedPoolsState[prov.name].orEmpty(),
                                    onUpdateKeys = { sharedPoolsState[prov.name] = it },
                                    draftKey = draftKeyInputs[prov.name].orEmpty(),
                                    onDraftKeyChange = { draftKeyInputs[prov.name] = it },
                                    draftLabel = draftKeyLabels[prov.name].orEmpty(),
                                    onDraftLabelChange = { draftKeyLabels[prov.name] = it },
                                    keyTestResults = keyTestResults,
                                    testingKeyId = testingKeyId,
                                    onTestSharedKey = onTestSharedKey
                                )
                            }
                        }
                    }

                    1 -> {
                        Text(
                            text = "Shared Capability Governance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        GovernanceToggleRow(
                            title = "Auto Model Routing (Admin Engine)",
                            subtitle = "Automatically select and fail over active pool models across Chat, Pro & Tools (hidden from standard users)",
                            checked = autoModelRoutingEnabled,
                            onCheckedChange = { autoModelRoutingEnabled = it },
                            testTag = "gov_toggle_auto_model_routing"
                        )
                        GovernanceToggleRow(
                            title = "Pro Mode (Firechat Ai 1pro)",
                            subtitle = "Full-power reasoning, AI diagnostics & Pro inline workflows",
                            checked = allowProChat,
                            onCheckedChange = { allowProChat = it },
                            testTag = "gov_toggle_pro"
                        )
                        GovernanceToggleRow(
                            title = "MakeCode Builder Mode",
                            subtitle = "React + TypeScript + Tailwind UI builder, Firecrawl & Live Preview",
                            checked = allowMakeCode,
                            onCheckedChange = { allowMakeCode = it },
                            testTag = "gov_toggle_makecode"
                        )
                        GovernanceToggleRow(
                            title = "Image Generation & Photo Editing",
                            subtitle = "AI portrait edits, 2-photo fusion & image synthesis",
                            checked = allowImageGeneration,
                            onCheckedChange = { allowImageGeneration = it },
                            testTag = "gov_toggle_image"
                        )
                        GovernanceToggleRow(
                            title = "Burmese Video Recap & Dubbing",
                            subtitle = "TikTok/YT link import, Burmese voiceover & subtitle pipelines",
                            checked = allowBurmeseRecap,
                            onCheckedChange = { allowBurmeseRecap = it },
                            testTag = "gov_toggle_recap"
                        )
                        GovernanceToggleRow(
                            title = "Video Workflows & I2V",
                            subtitle = "MiniMax PiAPI, AtlasCloud I2V, Motion Reels & Video Editor",
                            checked = allowVideoWorkflows,
                            onCheckedChange = { allowVideoWorkflows = it },
                            testTag = "gov_toggle_video"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        RuncrateMcpVaultCard(
                            enabled = sharedRuncrateEnabled,
                            onToggleEnabled = { sharedRuncrateEnabled = it },
                            url = sharedRuncrateUrl,
                            onUrlChange = { sharedRuncrateUrl = it },
                            token = sharedRuncrateToken,
                            onTokenChange = { sharedRuncrateToken = it },
                            showToken = showRuncrateToken,
                            onToggleShowToken = { showRuncrateToken = !showRuncrateToken },
                            testResult = keyTestResults["__runcrate"],
                            isTesting = testingKeyId == "__runcrate",
                            onTest = { onTestRuncrateMcp(sharedRuncrateUrl, sharedRuncrateToken) }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        LoginBackgroundVideoCard(
                            videoUrl = loginBackgroundVideoUrl,
                            onVideoUrlChange = { loginBackgroundVideoUrl = it },
                            onPickLocalVideo = {
                                loginVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onClearVideo = { loginBackgroundVideoUrl = "" }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        TelegramBotVaultCard(
                            botToken = telegramBotToken,
                            onBotTokenChange = { telegramBotToken = it },
                            showToken = showTelegramToken,
                            onToggleShowToken = { showTelegramToken = !showTelegramToken },
                            botEnabled = telegramBotEnabled,
                            onToggleBotEnabled = { enabled ->
                                telegramBotEnabled = enabled
                                onSaveAdminConfig(buildCurrentAdminConfig(), false)
                            },
                            botUsername = telegramBotUsername,
                            botRunning = telegramBotRunning,
                            botStatusLog = telegramBotStatusLog,
                            testResult = keyTestResults["__telegram_bot"],
                            isTesting = testingKeyId == "__telegram_bot",
                            onTestBot = { onTestTelegramBot(telegramBotToken) },
                            allowVisionEdit = telegramAllowVisionEdit,
                            onToggleVisionEdit = { telegramAllowVisionEdit = it },
                            allowCreativeTools = telegramAllowCreativeTools,
                            onToggleCreativeTools = { telegramAllowCreativeTools = it },
                            allowExtraction = telegramAllowExtraction,
                            onToggleExtraction = { telegramAllowExtraction = it },
                            allowVoiceAudio = telegramAllowVoiceAudio,
                            onToggleVoiceAudio = { telegramAllowVoiceAudio = it },
                            allowMusic = telegramAllowMusic,
                            onToggleMusic = { telegramAllowMusic = it }
                        )
                    }

                    2 -> {
                        AdminVipAndPaymentsSection(
                            vipPlans = vipPlansState,
                            onUpdateVipPlan = { tier, nextPlan -> vipPlansState[tier] = nextPlan },
                            myanmarPaymentConfig = myanmarPaymentState,
                            onUpdateMyanmarPayment = { myanmarPaymentState = it },
                            onSaveVipConfigNow = {
                                flushAllPendingDraftKeys()
                                onSaveAdminConfig(buildCurrentAdminConfig(), false)
                            },
                            paymentRequests = adminPaymentRequests,
                            vipKeys = adminVipKeys,
                            activeVipAccounts = adminActiveVipAccounts,
                            isLoadingVipAdmin = isLoadingVipAdmin,
                            vipActionInFlight = vipActionInFlight,
                            onRefreshVipAdmin = onRefreshVipAdmin,
                            onReviewPaymentRequest = onReviewPaymentRequest,
                            onGenerateVipKey = onGenerateVipKey,
                            onRevokeVipKey = onRevokeVipKey,
                            onDirectActivateByEmail = onDirectActivateUserVipByEmail,
                            onDirectActivateByUid = { uid, email, tier, days, note ->
                                onDirectActivateUserVip(uid, tier, days, note.ifBlank { email })
                            }
                        )
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Synced Firebase Accounts (${adminUsers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = onRefreshUsers, enabled = !isLoadingUsers) {
                                if (isLoadingUsers) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Refresh")
                            }
                        }
                        if (adminUsers.isEmpty() && !isLoadingUsers) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No synced user accounts found yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
                            val expiryFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }
                            adminUsers.forEach { usr ->
                                var directDaysInput by remember(usr.uid) { mutableStateOf("30") }
                                val isVip = usr.vipTier != VipTier.FREE
                                ClaySurface(
                                    cornerRadius = 16.dp,
                                    accentColor = if (isVip) Color(0xFFD97706) else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = usr.greetingName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (usr.email.isNotBlank()) {
                                                    Text(
                                                        text = usr.email,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isVip) Color(0xFFD97706).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = usr.vipTier.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isVip) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append("ID: ${usr.uid.take(14)} · ${usr.preferredMode}")
                                                if (usr.updatedAtMs > 0L) append(" · ${dateFmt.format(Date(usr.updatedAtMs))}")
                                                if (isVip && usr.vipExpiresAtMs > 0L) append(" · Exp: ${expiryFmt.format(Date(usr.vipExpiresAtMs))}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = StudioMonoFamily,
                                            color = EmeraldSuccess
                                        )
                                        if (usr.personalPreferences.isNotBlank()) {
                                            Text(
                                                text = usr.personalPreferences,
                                                style = MaterialTheme.typography.bodySmall.withMyanmarSupport(usr.personalPreferences),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = directDaysInput,
                                                onValueChange = { directDaysInput = it.filter(Char::isDigit).take(4) },
                                                label = { Text("Days", style = MaterialTheme.typography.labelSmall) },
                                                singleLine = true,
                                                modifier = Modifier.width(68.dp)
                                            )
                                            listOf(VipTier.VIP_V1, VipTier.VIP_V2, VipTier.VIP_V3).forEach { targetTier ->
                                                OutlinedButton(
                                                    onClick = {
                                                        val days = directDaysInput.toIntOrNull()?.coerceIn(1, 3650) ?: 30
                                                        onDirectActivateUserVip(usr.uid, targetTier, days, "Direct Admin Activation")
                                                    },
                                                    enabled = !vipActionInFlight,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier.heightIn(min = 42.dp)
                                                ) {
                                                    Text("Set ${targetTier.badge}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (isVip) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onDirectActivateUserVip(usr.uid, VipTier.FREE, 1, "Reset to Free by Admin")
                                                    },
                                                    enabled = !vipActionInFlight,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier.heightIn(min = 42.dp)
                                                ) {
                                                    Text("Reset Free", color = CrimsonError, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveSharedPoolSummaryCard(
    adminEmail: String,
    poolIsActive: Boolean,
    allowZeroKeyUserAccess: Boolean,
    hasBuiltinGeminiKey: Boolean,
    enabledProvidersCount: Int,
    totalProvidersCount: Int,
    syncedUsersCount: Int,
    chatCount: Int,
    imageCount: Int,
    videoCount: Int,
    voiceCount: Int,
    searchDbCount: Int,
    stockCount: Int,
    makeCodeCount: Int = 0,
    totalKeys: Int,
    isTestingAllKeys: Boolean,
    bulkTestSummary: String?,
    onTestAllKeys: () -> Unit,
    onToggleZeroKey: (Boolean) -> Unit
) {
    val statusColor = when {
        poolIsActive -> EmeraldSuccess
        totalKeys == 0 -> CrimsonError
        else -> AmberWarning
    }
    val statusHeadline = when {
        poolIsActive -> "Pool Ready: Users Unlocked"
        totalKeys == 0 -> "Locked: No Active Admin Keys"
        else -> "Locked: Shared Pool Paused"
    }

    ClaySurface(
        cornerRadius = 22.dp,
        accentColor = statusColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            statusColor.copy(alpha = 0.09f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (poolIsActive) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = statusHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$totalKeys Active",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Session & Pool Health Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HealthStatusChip(
                    label = "Admin: $adminEmail",
                    accent = AdminVaultAccent
                )
                HealthStatusChip(
                    label = if (hasBuiltinGeminiKey) "Built-in AQ Key: Ready" else "Built-in Key: Missing",
                    accent = if (hasBuiltinGeminiKey) EmeraldSuccess else AmberWarning
                )
                HealthStatusChip(
                    label = "Providers: $enabledProvidersCount/$totalProvidersCount On",
                    accent = MaterialTheme.colorScheme.primary
                )
                HealthStatusChip(
                    label = "Accounts: $syncedUsersCount",
                    accent = MaterialTheme.colorScheme.secondary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PoolMetricTile(label = "Chat", count = chatCount, modifier = Modifier.weight(1f))
                    PoolMetricTile(label = "Image", count = imageCount, modifier = Modifier.weight(1f))
                    PoolMetricTile(label = "Video", count = videoCount, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PoolMetricTile(label = "Voice", count = voiceCount, modifier = Modifier.weight(1f))
                    PoolMetricTile(label = "Search/DB", count = searchDbCount, modifier = Modifier.weight(1f))
                    PoolMetricTile(label = "Stock", count = stockCount, modifier = Modifier.weight(1f))
                    PoolMetricTile(label = "MakeCode", count = makeCodeCount, modifier = Modifier.weight(1f))
                }
            }

            if (!bulkTestSummary.isNullOrBlank()) {
                Text(
                    text = bulkTestSummary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (bulkTestSummary.contains("0 Failed")) EmeraldSuccess else MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onTestAllKeys,
                enabled = !isTestingAllKeys,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_all_keys_button")
            ) {
                if (isTestingAllKeys) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing Pool Keys…")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test All Keys", fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Zero-Key User Access",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "End users run immediately from the shared pool & built-in Gemini key without entering keys.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = allowZeroKeyUserAccess,
                    onCheckedChange = onToggleZeroKey,
                    modifier = Modifier.testTag("admin_zero_key_switch")
                )
            }
        }
    }
}

@Composable
private fun BulkKeyPoolImportCard(
    rawText: String,
    onRawTextChange: (String) -> Unit,
    selectedFallbackProvider: AiProvider?,
    onSelectFallbackProvider: (AiProvider?) -> Unit,
    selectableProviders: List<AiProvider>,
    feedbackMessage: String?,
    onImportAll: () -> Unit
) {
    var providerMenuExpanded by remember { mutableStateOf(false) }
    val parsedCount = remember(rawText) { parseAdminPastedKeys(rawText).size }

    ClaySurface(
        cornerRadius = 20.dp,
        accentColor = AdminVaultAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bulk_key_import_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AdminVaultAccent.copy(alpha = 0.15f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = AdminVaultAccent,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bulk Multi-Key Pool Import",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Paste dozens of keys (1 per line or comma-separated) to import & unlock all users immediately",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { providerMenuExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("bulk_provider_dropdown")
                ) {
                    Text(
                        text = selectedFallbackProvider?.let {
                            "Target Provider: ${it.displayName}"
                        } ?: "Target Provider: Auto-Detect (AIza, AQ., sk-apx, sk-or-, sk-)",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Choose target provider"
                    )
                }

                DropdownMenu(
                    expanded = providerMenuExpanded,
                    onDismissRequest = { providerMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Auto-Detect (Smart Prefix Routing)") },
                        onClick = {
                            onSelectFallbackProvider(null)
                            providerMenuExpanded = false
                        }
                    )
                    HorizontalDivider()
                    selectableProviders.forEach { prov ->
                        DropdownMenuItem(
                            text = { Text("${prov.displayName} (${prov.keyHint})") },
                            onClick = {
                                onSelectFallbackProvider(prov)
                                providerMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = onRawTextChange,
                label = { Text("Paste API Keys (1 per line or comma-separated)") },
                placeholder = {
                    Text("AIza...\nfm_...\nAQ...\nsk-apx...\nsk-or-...\nsk-...")
                },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_key_pool_input")
            )

            if (!feedbackMessage.isNullOrBlank()) {
                Text(
                    text = feedbackMessage,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (feedbackMessage.startsWith("Imported")) EmeraldSuccess else AmberWarning
                )
            }

            Button(
                onClick = onImportAll,
                enabled = parsedCount > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AdminVaultAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("import_all_keys_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (parsedCount > 0) {
                        "Import All Keys to Pool ($parsedCount)"
                    } else {
                        "Import All Keys to Pool"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HealthStatusChip(
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PoolMetricTile(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (count > 0) EmeraldSuccess.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (count > 0) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminSectionPillTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VaultCategorySection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    activeKeyCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    ClaySurface(
        cornerRadius = 20.dp,
        accentColor = if (activeKeyCount > 0) EmeraldSuccess else MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (activeKeyCount > 0) EmeraldSuccess.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (activeKeyCount > 0) "$activeKeyCount Active" else "0 Keys",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeKeyCount > 0) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun ProviderVaultCard(
    provider: AiProvider,
    providerSubtitle: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    providerEnabled: Boolean,
    onToggleProviderEnabled: (Boolean) -> Unit,
    endpointValue: String,
    onEndpointChange: (String) -> Unit,
    selectedModelOverride: String,
    onSelectModelOverride: (String) -> Unit,
    customModels: List<String> = emptyList(),
    onUpdateCustomModels: (List<String>) -> Unit = {},
    fetchedModels: List<String> = emptyList(),
    modelFetchStatus: Pair<Boolean, String>? = null,
    isFetchingModels: Boolean = false,
    onFetchModels: (String) -> Unit = {},
    keys: List<ApiKeyEntry>,
    onUpdateKeys: (List<ApiKeyEntry>) -> Unit,
    draftKey: String,
    onDraftKeyChange: (String) -> Unit,
    draftLabel: String,
    onDraftLabelChange: (String) -> Unit,
    keyTestResults: Map<String, Pair<Boolean, String>>,
    testingKeyId: String?,
    preferredImageKeyId: String = "",
    onSelectPrimaryImageKey: ((ApiKeyEntry) -> Unit)? = null,
    preferredVideoKeyId: String = "",
    onSelectPrimaryVideoKey: ((ApiKeyEntry) -> Unit)? = null,
    extraContent: (@Composable () -> Unit)? = null,
    onTestSharedKey: (testId: String, provider: AiProvider, apiKey: String, endpointUrl: String, testCapability: String, selectedModel: String) -> Unit
) {
    val activeKeysCount = keys.count { it.enabled && it.apiKey.isNotBlank() }
    var showDraftKey by remember { mutableStateOf(false) }
    var customModelDraft by remember { mutableStateOf("") }
    val capabilityTags = remember(provider) { provider.capabilityTags() }

    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = when {
            isExpanded -> MaterialTheme.colorScheme.primary
            activeKeysCount > 0 && providerEnabled -> EmeraldSuccess
            else -> MaterialTheme.colorScheme.outline
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${provider.name}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Provider Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BrandLogoImage(
                    resId = provider.iconRes(),
                    contentDescription = provider.displayName,
                    size = 28.dp,
                    isCircular = true
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = provider.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = providerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (capabilityTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            capabilityTags.forEach { capLabel ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                ) {
                                    Text(
                                        text = capLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                val badgeText = when {
                    !providerEnabled -> "Off"
                    activeKeysCount > 0 -> "$activeKeysCount Active"
                    else -> "Empty"
                }
                val badgeColor = when {
                    !providerEnabled -> CrimsonError
                    activeKeysCount > 0 -> EmeraldSuccess
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // Enable / Disable Provider Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Provider Enabled in Shared Pool",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = providerEnabled,
                            onCheckedChange = onToggleProviderEnabled
                        )
                    }

                    // Endpoint URL override + No-VPN Myanmar Relay helper
                    val isGeminiFamily = provider in setOf(
                        AiProvider.GEMINI,
                        AiProvider.GEMINI_NANO_BANANA,
                        AiProvider.GEMINI_AGENT,
                        AiProvider.GEMINI_OMNI_FLASH
                    )
                    OutlinedTextField(
                        value = endpointValue,
                        onValueChange = onEndpointChange,
                        label = { Text(if (isGeminiFamily) "Custom Relay / Base URL (No-VPN Myanmar)" else "Endpoint Base URL (optional)") },
                        placeholder = {
                            Text(if (isGeminiFamily) "https://your-relay.workers.dev/v1beta" else provider.baseUrl)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isGeminiFamily) {
                        Text(
                            text = "Myanmar No-VPN Routing: Leave blank for direct Google API, or enter a Cloudflare Worker / relay URL (`.../v1beta`) to bypass regional ISP blocks automatically. Network/DNS blocks also fail over immediately to OpenRouter, FreeModel, Groq & DeepSeek.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = true
                        )
                    }

                    if (provider == AiProvider.APINEX) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("https://api.apinex.bond/v1", "https://api.apinex.bond").forEach { preset ->
                                FilterChip(
                                    selected = endpointValue.equals(preset, ignoreCase = true) ||
                                        (endpointValue.isBlank() && preset == provider.baseUrl),
                                    onClick = { onEndpointChange(preset) },
                                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // Default & Custom Model Selector + Fetch Models
                    val combinedModels = remember(provider, customModels, fetchedModels, selectedModelOverride) {
                        (provider.presetModels + customModels + fetchedModels + listOf(selectedModelOverride))
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                    }
                    val firstFetchKey = remember(keys, draftKey, provider) {
                        keys.firstOrNull { it.enabled && it.apiKey.isNotBlank() }?.apiKey
                            ?: parseAdminPastedKeys(draftKey).firstOrNull()
                            ?: if (provider == AiProvider.GEMINI) ByokSettings.builtinGeminiKeyOrNull().orEmpty() else ""
                    }
                    val showModelConfig = provider !in setOf(
                        AiProvider.SEARCH_API,
                        AiProvider.SUPABASE,
                        AiProvider.PEXELS,
                        AiProvider.PIXABAY,
                        AiProvider.FIRECRAWL,
                        AiProvider.E2B,
                        AiProvider.VERCEL
                    )
                    if (showModelConfig) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Default & Custom Models (${combinedModels.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { onFetchModels(firstFetchKey) },
                                    enabled = firstFetchKey.isNotBlank() && !isFetchingModels,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .testTag("fetch_models_${provider.name}")
                                ) {
                                    if (isFetchingModels) {
                                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(5.dp))
                                    } else {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text("Fetch Models", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (modelFetchStatus != null) {
                                Text(
                                    text = modelFetchStatus.second,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (modelFetchStatus.first) EmeraldSuccess else CrimsonError
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                combinedModels.forEach { modelId ->
                                    FilterChip(
                                        selected = selectedModelOverride.equals(modelId, ignoreCase = true),
                                        onClick = { onSelectModelOverride(modelId) },
                                        label = { Text(modelId, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customModelDraft,
                                    onValueChange = { customModelDraft = it },
                                    label = { Text("Add Custom Model ID") },
                                    placeholder = {
                                        Text(
                                            when (provider) {
                                                AiProvider.FREEMODEL -> "e.g. claude-opus-5-5"
                                                AiProvider.FREEMODEL_VIDEO -> "e.g. veo-3.1"
                                                else -> "e.g. ${provider.defaultModel}"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_model_input_${provider.name}")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = customModelDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            val updated = (customModels + clean).distinct()
                                            onUpdateCustomModels(updated)
                                            onSelectModelOverride(clean)
                                            customModelDraft = ""
                                        }
                                    },
                                    enabled = customModelDraft.trim().isNotEmpty(),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("add_custom_model_button_${provider.name}")
                                ) {
                                    Text("Add")
                                }
                            }
                        }
                    }

                    // Saved Keys List (Masked by default, Active/Inactive switch, Test + Media Probes, Delete)
                    if (keys.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            keys.forEach { entry ->
                                val imgId = "${entry.id}_IMG"
                                val vidId = "${entry.id}_VID"
                                KeyVaultItemRow(
                                    provider = provider,
                                    entry = entry,
                                    endpointUrl = endpointValue,
                                    testResult = keyTestResults[entry.id],
                                    imageTestResult = keyTestResults[imgId],
                                    videoTestResult = keyTestResults[vidId],
                                    isTesting = testingKeyId == entry.id,
                                    isTestingImage = testingKeyId == imgId,
                                    isTestingVideo = testingKeyId == vidId,
                                    isPrimaryImage = preferredImageKeyId.isNotBlank() && preferredImageKeyId == entry.id,
                                    isPrimaryVideo = preferredVideoKeyId.isNotBlank() && preferredVideoKeyId == entry.id,
                                    onToggleActive = { active ->
                                        onUpdateKeys(
                                            keys.map { if (it.id == entry.id) it.copy(enabled = active) else it }
                                        )
                                    },
                                    onTest = {
                                        onTestSharedKey(entry.id, provider, entry.apiKey, endpointValue, "DEFAULT", selectedModelOverride)
                                    },
                                    onTestImage = if (provider.supportsImageTest()) {
                                        { onTestSharedKey(imgId, provider, entry.apiKey, endpointValue, "IMAGE", selectedModelOverride) }
                                    } else null,
                                    onTestVideo = if (provider.supportsVideoTest()) {
                                        { onTestSharedKey(vidId, provider, entry.apiKey, endpointValue, "VIDEO", selectedModelOverride) }
                                    } else null,
                                    onSetPrimaryImage = if (onSelectPrimaryImageKey != null && entry.enabled) {
                                        { onSelectPrimaryImageKey(entry) }
                                    } else null,
                                    onSetPrimaryVideo = if (onSelectPrimaryVideoKey != null && entry.enabled) {
                                        { onSelectPrimaryVideoKey(entry) }
                                    } else null,
                                    onDelete = {
                                        onUpdateKeys(keys.filterNot { it.id == entry.id })
                                    }
                                )
                            }
                        }
                    }

                    // Paste & Save One or Multiple Keys
                    OutlinedTextField(
                        value = draftLabel,
                        onValueChange = onDraftLabelChange,
                        label = { Text("Key Label (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = onDraftKeyChange,
                        label = { Text("Paste ${provider.displayName} Key(s)") },
                        placeholder = { Text("${provider.keyHint} — 1 per line for multiple") },
                        visualTransformation = if (showDraftKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showDraftKey = !showDraftKey }) {
                                Icon(
                                    imageVector = if (showDraftKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showDraftKey) "Mask key input" else "Show key input"
                                )
                            }
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_key_input_${provider.name}")
                    )

                    val draftTestId = "draft_${provider.name}"
                    val draftImgTestId = "draft_${provider.name}_IMG"
                    val draftVidTestId = "draft_${provider.name}_VID"
                    listOfNotNull(
                        keyTestResults[draftTestId],
                        keyTestResults[draftImgTestId],
                        keyTestResults[draftVidTestId]
                    ).forEach { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ok) EmeraldSuccess else CrimsonError,
                            softWrap = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val firstDraftToken = remember(draftKey) {
                        parseAdminPastedKeys(draftKey).firstOrNull().orEmpty()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (firstDraftToken.isNotEmpty()) {
                                    onTestSharedKey(draftTestId, provider, firstDraftToken, endpointValue, "DEFAULT", selectedModelOverride)
                                }
                            },
                            enabled = firstDraftToken.isNotEmpty() && testingKeyId != draftTestId,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (testingKeyId == draftTestId) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Test")
                        }
                        if (provider.supportsImageTest()) {
                            OutlinedButton(
                                onClick = {
                                    if (firstDraftToken.isNotEmpty()) {
                                        onTestSharedKey(draftImgTestId, provider, firstDraftToken, endpointValue, "IMAGE", selectedModelOverride)
                                    }
                                },
                                enabled = firstDraftToken.isNotEmpty() && testingKeyId != draftImgTestId,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                if (testingKeyId == draftImgTestId) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Test Image")
                            }
                        }
                        if (provider.supportsVideoTest()) {
                            OutlinedButton(
                                onClick = {
                                    if (firstDraftToken.isNotEmpty()) {
                                        onTestSharedKey(draftVidTestId, provider, firstDraftToken, endpointValue, "VIDEO", selectedModelOverride)
                                    }
                                },
                                enabled = firstDraftToken.isNotEmpty() && testingKeyId != draftVidTestId,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                if (testingKeyId == draftVidTestId) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Test Video")
                            }
                        }
                        Button(
                            onClick = {
                                val parsed = parseAdminPastedKeys(draftKey)
                                if (parsed.isNotEmpty()) {
                                    val cleanLbl = draftLabel.trim()
                                    val additions = parsed
                                        .filter { tok -> keys.none { it.apiKey.trim() == tok } }
                                        .mapIndexed { idx, tok ->
                                            ApiKeyEntry(
                                                id = UUID.randomUUID().toString().take(8),
                                                label = if (cleanLbl.isNotBlank()) {
                                                    if (parsed.size > 1) "$cleanLbl #${idx + 1}" else cleanLbl
                                                } else {
                                                    "${provider.displayName} #${keys.size + idx + 1}"
                                                },
                                                apiKey = tok,
                                                enabled = true
                                            )
                                        }
                                    if (additions.isNotEmpty()) {
                                        onUpdateKeys(keys + additions)
                                    }
                                    onDraftKeyChange("")
                                    onDraftLabelChange("")
                                }
                            },
                            enabled = parseAdminPastedKeys(draftKey).isNotEmpty(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("save_key_button_${provider.name}")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            val cnt = parseAdminPastedKeys(draftKey).size
                            Text(if (cnt > 1) "Save $cnt Keys" else "Save Key")
                        }
                    }

                    extraContent?.invoke()
                }
            }
        }
    }
}

@Composable
private fun GeminiAgentCustomConfigBox(
    agentId: String,
    onAgentIdChange: (String) -> Unit,
    baseAgent: String,
    onBaseAgentChange: (String) -> Unit,
    systemInstruction: String,
    onSystemInstructionChange: (String) -> Unit,
    agentsMd: String,
    onAgentsMdChange: (String) -> Unit,
    repoUrl: String,
    onRepoUrlChange: (String) -> Unit,
    hasActiveKey: Boolean,
    createResult: Pair<Boolean, String>?,
    isCreating: Boolean,
    onCreateCustomAgent: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_agent_custom_box")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Custom Gemini Agent & Remote Workspace (/agent)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Configure custom Agent ID, `.agents/AGENTS.md` context, and optional GitHub repository for remote sandbox runs.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true
            )
            OutlinedTextField(
                value = agentId,
                onValueChange = onAgentIdChange,
                label = { Text("Active / Custom Agent ID") },
                placeholder = { Text("antigravity-preview-09-2026") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = baseAgent,
                onValueChange = onBaseAgentChange,
                label = { Text("Base Agent") },
                placeholder = { Text("antigravity-preview-09-2026") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = systemInstruction,
                onValueChange = { onSystemInstructionChange(it.take(2500)) },
                label = { Text("System Instruction (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = agentsMd,
                onValueChange = { onAgentsMdChange(it.take(4000)) },
                label = { Text("Workspace .agents/AGENTS.md (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = repoUrl,
                onValueChange = { onRepoUrlChange(it.take(400)) },
                label = { Text("Workspace Repository URL (optional)") },
                placeholder = { Text("https://github.com/org/repo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            createResult?.let { (ok, msg) ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ok) EmeraldSuccess else CrimsonError,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedButton(
                onClick = onCreateCustomAgent,
                enabled = hasActiveKey && agentId.isNotBlank() && !isCreating,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("create_custom_gemini_agent_button")
            ) {
                if (isCreating) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Create Custom Agent (POST /v1beta/agents)")
            }
        }
    }
}

@Composable
private fun KeyVaultItemRow(
    provider: AiProvider,
    entry: ApiKeyEntry,
    endpointUrl: String,
    testResult: Pair<Boolean, String>?,
    imageTestResult: Pair<Boolean, String>?,
    videoTestResult: Pair<Boolean, String>?,
    isTesting: Boolean,
    isTestingImage: Boolean,
    isTestingVideo: Boolean,
    isPrimaryImage: Boolean = false,
    isPrimaryVideo: Boolean = false,
    onToggleActive: (Boolean) -> Unit,
    onTest: () -> Unit,
    onTestImage: (() -> Unit)?,
    onTestVideo: (() -> Unit)?,
    onSetPrimaryImage: (() -> Unit)? = null,
    onSetPrimaryVideo: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    val hasFailedTest = testResult?.first == false ||
        imageTestResult?.first == false ||
        videoTestResult?.first == false
    val effectivePrimaryImage = isPrimaryImage && imageTestResult?.first != false && testResult?.first != false
    val effectivePrimaryVideo = isPrimaryVideo && videoTestResult?.first != false && testResult?.first != false

    ClaySurface(
        cornerRadius = 14.dp,
        accentColor = when {
            hasFailedTest -> CrimsonError
            effectivePrimaryImage || effectivePrimaryVideo -> EmeraldSuccess
            testResult?.first == true || imageTestResult?.first == true || videoTestResult?.first == true -> EmeraldSuccess
            entry.enabled -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (entry.enabled) EmeraldSuccess else MaterialTheme.colorScheme.outline)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (entry.enabled) "Active" else "Off",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (entry.enabled) EmeraldSuccess else CrimsonError
                        )
                        if (effectivePrimaryImage) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldSuccess.copy(alpha = 0.14f),
                                border = BorderStroke(0.6.dp, EmeraldSuccess.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "Primary Image",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (effectivePrimaryVideo) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldSuccess.copy(alpha = 0.14f),
                                border = BorderStroke(0.6.dp, EmeraldSuccess.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "Primary Video",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    val masked = com.example.core.SecretRedactor.maskKey(entry.apiKey)
                    Text(
                        text = masked,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = StudioMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Encrypted & masked key",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
                Switch(
                    checked = entry.enabled,
                    onCheckedChange = onToggleActive
                )
            }

            listOfNotNull(
                testResult?.let { "Test" to it },
                imageTestResult?.let { "Image" to it },
                videoTestResult?.let { "Video" to it }
            ).forEach { (prefix, resPair) ->
                val (ok, msg) = resPair
                Text(
                    text = "$prefix: $msg",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ok) EmeraldSuccess else CrimsonError,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onTest,
                        enabled = !isTesting,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text("Test", style = MaterialTheme.typography.labelMedium)
                    }
                    if (onTestImage != null) {
                        OutlinedButton(
                            onClick = onTestImage,
                            enabled = !isTestingImage,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            if (isTestingImage) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text("Test Image", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (onTestVideo != null) {
                        OutlinedButton(
                            onClick = onTestVideo,
                            enabled = !isTestingVideo,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            if (isTestingVideo) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text("Test Video", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (onSetPrimaryImage != null && !isPrimaryImage) {
                        OutlinedButton(
                            onClick = onSetPrimaryImage,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("Use Image", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (onSetPrimaryVideo != null && !isPrimaryVideo) {
                        OutlinedButton(
                            onClick = onSetPrimaryVideo,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("Use Video", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete key",
                        tint = CrimsonError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteMcpServersAdminCard(
    servers: List<McpServerConfig>,
    testingMcpServerId: String?,
    liveStatuses: Map<String, Triple<McpConnectionStatus, String, List<String>>>,
    onAddOrUpdateServer: (McpServerConfig) -> Unit,
    onDeleteServer: (String) -> Unit,
    onTestServer: (McpServerConfig) -> Unit
) {
    var editingServer by remember { mutableStateOf<McpServerConfig?>(null) }

    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = if (servers.any { it.enabled }) AdminVaultAccent else MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_remote_mcp_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Remote MCP Servers (Admin Only)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Streamable HTTPS & SSE servers shared securely for all users — Chatbox stays 100% Tool-Free.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = true
                    )
                }
                OutlinedButton(
                    onClick = {
                        editingServer = McpServerConfig(
                            id = "mcp_${UUID.randomUUID().toString().take(6)}",
                            name = "",
                            description = "",
                            iconName = "hub",
                            url = "",
                            authType = McpAuthType.BEARER,
                            authHeader = "Authorization",
                            token = "",
                            enabled = true,
                            transport = "STREAMABLE_HTTPS"
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp).testTag("add_remote_mcp_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Server", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (servers.none { it.url.equals(McpServerConfig.HIGGSFIELD_URL, ignoreCase = true) }) {
                            onAddOrUpdateServer(McpServerConfig.higgsfieldPreset())
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text("+ Higgsfield Preset", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = {
                        if (servers.none { it.url.equals(McpServerConfig.RUNCRATE_URL, ignoreCase = true) }) {
                            onAddOrUpdateServer(McpServerConfig.runcratePreset())
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text("+ Runcrate Preset", style = MaterialTheme.typography.labelSmall)
                }
            }

            editingServer?.let { draft ->
                RemoteMcpServerEditorForm(
                    initial = draft,
                    onCancel = { editingServer = null },
                    onSave = { saved ->
                        onAddOrUpdateServer(saved)
                        editingServer = null
                    }
                )
            }

            if (servers.isEmpty() && editingServer == null) {
                Text(
                    text = "No custom remote MCP servers added yet. Tap Add Server or pick a preset above.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            servers.forEach { srv ->
                val live = liveStatuses[srv.id]
                val effectiveStatus = when {
                    testingMcpServerId == srv.id -> McpConnectionStatus.CONNECTING
                    live != null -> live.first
                    else -> srv.status
                }
                val effectiveMsg = live?.second ?: srv.statusMessage
                val effectiveTools = live?.third ?: srv.discoveredTools
                val statusColor = when (effectiveStatus) {
                    McpConnectionStatus.CONNECTED -> EmeraldSuccess
                    McpConnectionStatus.NEEDS_AUTH -> AmberWarning
                    McpConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.primary
                    McpConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                    McpConnectionStatus.ERROR -> CrimsonError
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when (srv.iconName.lowercase()) {
                                    "movie" -> Icons.Rounded.Movie
                                    "terminal" -> Icons.Rounded.Terminal
                                    "code" -> Icons.Rounded.Code
                                    "search" -> Icons.Rounded.Search
                                    "storage" -> Icons.Rounded.Storage
                                    else -> Icons.Rounded.Hub
                                },
                                contentDescription = srv.name,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = srv.name.ifBlank { "MCP Server" },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = effectiveStatus.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${srv.transport} · ${srv.authType.label} · ${srv.url}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = srv.enabled,
                                onCheckedChange = { onAddOrUpdateServer(srv.copy(enabled = it)) }
                            )
                        }

                        if (srv.description.isNotBlank()) {
                            Text(
                                text = srv.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (effectiveMsg.isNotBlank()) {
                            Text(
                                text = effectiveMsg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = statusColor,
                                softWrap = true
                            )
                        }
                        if (effectiveTools.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                effectiveTools.take(8).forEach { toolName ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                    ) {
                                        Text(
                                            text = toolName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = StudioMonoFamily,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onTestServer(srv) },
                                enabled = testingMcpServerId != srv.id && srv.url.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                if (testingMcpServerId == srv.id) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text("Test / Connect", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { editingServer = srv },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onDeleteServer(srv.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete MCP server",
                                    tint = CrimsonError,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteMcpServerEditorForm(
    initial: McpServerConfig,
    onCancel: () -> Unit,
    onSave: (McpServerConfig) -> Unit
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var description by remember(initial.id) { mutableStateOf(initial.description) }
    var iconName by remember(initial.id) { mutableStateOf(initial.iconName.ifBlank { "hub" }) }
    var url by remember(initial.id) { mutableStateOf(initial.url) }
    var transport by remember(initial.id) { mutableStateOf(initial.transport.ifBlank { "STREAMABLE_HTTPS" }) }
    var authType by remember(initial.id) { mutableStateOf(initial.authType) }
    var authHeader by remember(initial.id) { mutableStateOf(initial.authHeader.ifBlank { "Authorization" }) }
    var token by remember(initial.id) { mutableStateOf(initial.token) }
    var showToken by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (initial.name.isBlank()) "Add Remote MCP Server" else "Edit Remote MCP Server",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Server Name") },
                placeholder = { Text("e.g., Supabase MCP or Linear MCP") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Server URL (https://...)") },
                placeholder = { Text("https://example.com/mcp") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transport:", style = MaterialTheme.typography.labelSmall)
                listOf("STREAMABLE_HTTPS" to "Streamable HTTPS", "SSE" to "SSE").forEach { (key, label) ->
                    FilterChip(
                        selected = transport.equals(key, ignoreCase = true),
                        onClick = { transport = key },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Icon:", style = MaterialTheme.typography.labelSmall)
                listOf("hub", "movie", "terminal", "code", "search", "storage").forEach { ic ->
                    FilterChip(
                        selected = iconName == ic,
                        onClick = { iconName = ic },
                        label = { Text(ic, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auth:", style = MaterialTheme.typography.labelSmall)
                McpAuthType.entries.forEach { at ->
                    FilterChip(
                        selected = authType == at,
                        onClick = {
                            authType = at
                            authHeader = when (at) {
                                McpAuthType.API_KEY -> "X-API-Key"
                                McpAuthType.BEARER, McpAuthType.OAUTH, McpAuthType.BASIC -> "Authorization"
                                else -> authHeader
                            }
                        },
                        label = { Text(at.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            if (authType == McpAuthType.API_KEY || authType == McpAuthType.CUSTOM) {
                OutlinedTextField(
                    value = authHeader,
                    onValueChange = { authHeader = it },
                    label = { Text("Auth Header Name") },
                    placeholder = { Text("X-API-Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (authType != McpAuthType.NONE) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(if (authType == McpAuthType.BASIC) "user:pass or Base64" else "Token / Credential") },
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle credential visibility"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            initial.copy(
                                name = name.trim().ifBlank { "Remote MCP" },
                                description = description.trim(),
                                iconName = iconName,
                                url = url.trim(),
                                transport = transport,
                                authType = authType,
                                authHeader = authHeader.trim().ifBlank { "Authorization" },
                                token = token.trim(),
                                enabled = true
                            )
                        )
                    },
                    enabled = url.trim().startsWith("http", ignoreCase = true),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Text("Save MCP")
                }
            }
        }
    }
}

@Composable
private fun RuncrateMcpVaultCard(
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    token: String,
    onTokenChange: (String) -> Unit,
    showToken: Boolean,
    onToggleShowToken: () -> Unit,
    testResult: Pair<Boolean, String>?,
    isTesting: Boolean,
    onTest: () -> Unit
) {
    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = if (enabled) AdminVaultAccent else MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("runcrate_mcp_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BrandLogoImage(
                        resId = R.drawable.ic_brand_runcrate,
                        contentDescription = "Runcrate AI/MCP",
                        size = 26.dp,
                        isCircular = true
                    )
                    Column {
                        Text(
                            text = "Runcrate AI / MCP Connector",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Shared tool endpoint for all users",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled
                )
            }
            OutlinedTextField(
                value = url,
                onValueChange = onUrlChange,
                label = { Text("Runcrate Endpoint URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = token,
                onValueChange = onTokenChange,
                label = { Text("Shared Bearer Token (optional)") },
                visualTransformation = if (showToken) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = onToggleShowToken) {
                        Icon(
                            imageVector = if (showToken) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = "Toggle token visibility"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            testResult?.let { (ok, msg) ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ok) EmeraldSuccess else CrimsonError
                )
            }
            OutlinedButton(
                onClick = onTest,
                enabled = url.isNotBlank() && !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Test Runcrate Endpoint")
            }
        }
    }
}

@Composable
private fun LoginBackgroundVideoCard(
    videoUrl: String,
    onVideoUrlChange: (String) -> Unit,
    onPickLocalVideo: () -> Unit,
    onClearVideo: () -> Unit
) {
    val hasVideo = videoUrl.isNotBlank()
    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = if (hasVideo) EmeraldSuccess else MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("login_bg_video_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = if (hasVideo) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Login Background Video",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Muted full-screen looping MP4/WebM behind the Sign-In screen",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = videoUrl,
                onValueChange = onVideoUrlChange,
                label = { Text("Video URL (https://...) or Local Path") },
                placeholder = { Text("https://example.com/loop.mp4") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_bg_video_input")
            )
            if (hasVideo) {
                val sourceSummary = if (videoUrl.startsWith("http", ignoreCase = true)) {
                    "Remote URL active: ${videoUrl.take(48)}"
                } else {
                    "Local device clip active: ${File(videoUrl).name}"
                }
                Text(
                    text = sourceSummary,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = StudioMonoFamily,
                    color = EmeraldSuccess
                )
            } else {
                Text(
                    text = "No background video set — Sign-In screen uses dark gradient.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickLocalVideo,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pick_login_video_button")
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Video")
                }
                OutlinedButton(
                    onClick = onClearVideo,
                    enabled = hasVideo,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("clear_login_video_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun TelegramBotVaultCard(
    botToken: String,
    onBotTokenChange: (String) -> Unit,
    showToken: Boolean,
    onToggleShowToken: () -> Unit,
    botEnabled: Boolean,
    onToggleBotEnabled: (Boolean) -> Unit,
    botUsername: String,
    botRunning: Boolean,
    botStatusLog: String,
    testResult: Pair<Boolean, String>?,
    isTesting: Boolean,
    onTestBot: () -> Unit,
    allowVisionEdit: Boolean,
    onToggleVisionEdit: (Boolean) -> Unit,
    allowCreativeTools: Boolean,
    onToggleCreativeTools: (Boolean) -> Unit,
    allowExtraction: Boolean,
    onToggleExtraction: (Boolean) -> Unit,
    allowVoiceAudio: Boolean,
    onToggleVoiceAudio: (Boolean) -> Unit,
    allowMusic: Boolean,
    onToggleMusic: (Boolean) -> Unit
) {
    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = if (botRunning) EmeraldSuccess else if (botEnabled) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telegram_bot_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0EA5E9).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Telegram Bot Integration",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val handleText = when {
                            botRunning && botUsername.isNotBlank() -> "Live polling active · @$botUsername"
                            botRunning -> "Live polling active"
                            botUsername.isNotBlank() -> "Configured · @$botUsername"
                            else -> "Routes Telegram messages & media through Firechat ai"
                        }
                        Text(
                            text = handleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (botRunning) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = botEnabled,
                    onCheckedChange = onToggleBotEnabled,
                    modifier = Modifier.testTag("telegram_bot_enable_switch")
                )
            }

            OutlinedTextField(
                value = botToken,
                onValueChange = onBotTokenChange,
                label = { Text("Telegram Bot Token (@BotFather)") },
                placeholder = { Text("123456:ABC-DEF1234...") },
                visualTransformation = if (showToken) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = onToggleShowToken) {
                        Icon(
                            imageVector = if (showToken) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = "Toggle Telegram token visibility"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("telegram_bot_token_input")
            )

            testResult?.let { (ok, msg) ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ok) EmeraldSuccess else CrimsonError,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (botStatusLog.isNotBlank()) {
                Text(
                    text = botStatusLog,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = StudioMonoFamily,
                    color = if (botRunning) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(
                onClick = onTestBot,
                enabled = botToken.isNotBlank() && !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_telegram_bot_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Test Bot (/getMe)")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            Text(
                text = "Bot Capabilities",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            GovernanceToggleRow(
                title = "Vision & Photo Edit",
                subtitle = "Analyze photos or apply AI image edits sent to Telegram",
                checked = allowVisionEdit,
                onCheckedChange = onToggleVisionEdit,
                testTag = "telegram_cap_vision"
            )
            GovernanceToggleRow(
                title = "Acetate & Stickers",
                subtitle = "Support /acetate RGBA ZIP & /sticker 300 DPI sheets",
                checked = allowCreativeTools,
                onCheckedChange = onToggleCreativeTools,
                testTag = "telegram_cap_creative"
            )
            GovernanceToggleRow(
                title = "URL / Data Extraction",
                subtitle = "Summarize or extract web URLs sent in Telegram chats",
                checked = allowExtraction,
                onCheckedChange = onToggleExtraction,
                testTag = "telegram_cap_extraction"
            )
            GovernanceToggleRow(
                title = "Burmese Voice Audio",
                subtitle = "Generate & send Firechat ai voice audio replies (/voice & /advisor)",
                checked = allowVoiceAudio,
                onCheckedChange = onToggleVoiceAudio,
                testTag = "telegram_cap_voice"
            )
            GovernanceToggleRow(
                title = "Music Studio",
                subtitle = "Generate lyrics + real song tracks on /music requests",
                checked = allowMusic,
                onCheckedChange = onToggleMusic,
                testTag = "telegram_cap_music"
            )
        }
    }
}

private fun parseAdminPastedKeys(rawInput: String): List<String> =
    rawInput
        .split('\n', '\r', ',', ';')
        .map { it.trim() }
        .filter { it.length >= 8 }
        .distinct()
