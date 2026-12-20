package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.signOut
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.rounded.Link
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AcetateLayerItem
import com.example.data.model.AcetateLightTablePayload
import com.example.data.model.AgentStepItem
import com.example.data.model.ByokSettings
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.ChatTierMode
import com.example.data.model.CoinActionCost
import com.example.data.model.InteractiveArtifactPayload
import com.example.data.model.MessageArtifactInfo
import com.example.data.model.MessageArtifactType
import com.example.data.model.OmniTransitionPayload
import com.example.data.model.OmniTransitionTake
import com.example.data.model.OmniTransitionTechnique
import com.example.data.model.SharedMessageLink
import com.example.data.model.StickerItem
import com.example.data.model.StickerPressPayload
import com.example.data.model.StudioMode
import com.example.data.model.StudioSpecialtyMode
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.VideoColorGrade
import com.example.data.model.VideoEditSpec
import com.example.data.model.VipTier
import com.example.data.model.WebImageResult
import com.example.data.model.WorkspaceConfig
import com.example.data.model.WorkspaceFileEntry
import com.example.media.CodeExecutionResult
import com.example.media.ImageMemoryHelper
import com.example.media.StructuredPdfDocument
import com.example.ui.components.AcetateLightTableCard
import com.example.ui.components.AdminControlScreen
import com.example.ui.components.AgentStepTimelineCard
import com.example.ui.components.ArtifactMimeType
import com.example.ui.components.ArtifactPayload
import com.example.ui.components.ArtifactSidePanel
import com.example.ui.components.ArtifactViewerDialog
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.buildArtifactPreviewHtml
import com.example.ui.components.classifyArtifactMimeType
import com.example.ui.components.ByokSettingsModal
import com.example.ui.components.ClaudeEditorialContent
import com.example.ui.components.ClaySurface
import com.example.ui.components.DocumentDiffEditorModal
import com.example.ui.components.DownloadableArtifactCard
import com.example.ui.components.FollowUpSuggestionPillsRow
import com.example.ui.components.EmbeddedBrowserPanel
import com.example.ui.components.InteractiveGuideOverlay
import com.example.ui.components.MultiAgentTeamCard
import com.example.ui.components.TeamPanelContent
import com.example.ui.components.WorkspaceBridgeDialog
import com.example.ui.components.InlineAdbSetupCard
import com.example.ui.components.InlineAnimatedReelCard
import com.example.ui.components.InlineCommandApprovalCard
import com.example.ui.components.InlineErrorMessageCard
import com.example.ui.components.InlineInteractivePdfCard
import com.example.ui.components.InlineInteractiveWorkspaceCard
import com.example.ui.components.InlineLinkedItemsStrip
import com.example.ui.components.InlineLinuxWorkspaceCard
import com.example.ui.components.InlineMediaProgressCard
import com.example.ui.components.InlinePhonePermissionCard
import com.example.ui.components.InlineProDiagnosticCard
import com.example.ui.components.InlineVideoArtifactCard
import com.example.ui.components.InlineWebGalleryAndLinksCard
import com.example.ui.components.InteractiveWorkspaceFullDialog
import com.example.ui.components.LiveVoiceOverlay
import com.example.ui.components.LiveWorkspaceSplitPanel
import com.example.ui.components.OmniTransitionCard
import com.example.ui.components.PdfMultiPagePreviewModal
import com.example.ui.components.PersonalPreferencesDialog
import com.example.ui.components.PluginsScreen
import com.example.ui.components.ProfileAndSettingsScreen
import com.example.ui.components.ScheduledAutoTasksSheet
import com.example.ui.components.StarburstFlameEmblem
import com.example.ui.components.StickerPressCard
import com.example.ui.components.StudioCoinBadge
import com.example.ui.components.SystemArchitectureScreen
import com.example.ui.components.UnifiedChatboxBar
import com.example.ui.components.VipMembershipScreen
import com.example.ui.components.VoiceStudioModalSheet
import com.example.ui.components.cleanPlainTextForCopy
import com.example.ui.components.iconRes
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.withMyanmarSupport
import com.example.ui.viewmodel.PendingPhonePickerRequest
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

private val screenArtifactJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainStudioScreen(
    viewModel: StudioViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessions.collectAsStateWithLifecycle()
    val sessionsLimit by viewModel.sessionsLimit.collectAsStateWithLifecycle()
    val projectsState by viewModel.recapProjects.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val messagesLimit by viewModel.messagesLimit.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val activeEditorProject by viewModel.activeEditorProject.collectAsStateWithLifecycle()

    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedTierMode by viewModel.selectedTierMode.collectAsStateWithLifecycle()
    val selectedSpecialtyMode by viewModel.selectedSpecialtyMode.collectAsStateWithLifecycle()
    val selectedProvider by viewModel.selectedProvider.collectAsStateWithLifecycle()
    val selectedModelId by viewModel.selectedModelId.collectAsStateWithLifecycle()
    val selectedVoice by viewModel.selectedVoice.collectAsStateWithLifecycle()
    val selectedAspectRatio by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedMotionStyle by viewModel.selectedMotionStyle.collectAsStateWithLifecycle()
    val selectedPdfStyle by viewModel.pendingPdfStyle.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val editedImageOriginals by viewModel.editedImageOriginals.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReplyText.collectAsStateWithLifecycle()
    val activeAgentSteps by viewModel.activeAgentSteps.collectAsStateWithLifecycle()
    val pipelineProgress by viewModel.pipelineProgress.collectAsStateWithLifecycle()
    val inlineMediaProgress by viewModel.inlineMediaProgress.collectAsStateWithLifecycle()
    val openApiKeyModal by viewModel.openApiKeyModal.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val byokSettings by viewModel.byokSettings.collectAsStateWithLifecycle()
    val workspaceConfig by viewModel.workspaceConfig.collectAsStateWithLifecycle()
    val workspaceUploadProgress by viewModel.workspaceUploadProgress.collectAsStateWithLifecycle()
    val availableWorkspaceFolders by viewModel.availableWorkspaceFolders.collectAsStateWithLifecycle()
    val pendingPhonePickerAction by viewModel.pendingPhonePickerAction.collectAsStateWithLifecycle()
    val byokTestResult by viewModel.byokTestResult.collectAsStateWithLifecycle()
    val byokTestSucceeded by viewModel.byokTestSucceeded.collectAsStateWithLifecycle()
    val isTestingKey by viewModel.isTestingKey.collectAsStateWithLifecycle()
    val liveModels by viewModel.liveModels.collectAsStateWithLifecycle()
    val isFetchingModels by viewModel.isFetchingModels.collectAsStateWithLifecycle()
    val liveModelsMessage by viewModel.liveModelsMessage.collectAsStateWithLifecycle()
    val mcpTestStatus by viewModel.mcpTestStatus.collectAsStateWithLifecycle()
    val isTestingMcp by viewModel.isTestingMcp.collectAsStateWithLifecycle()

    val liveVoiceOpen by viewModel.liveVoiceOpen.collectAsStateWithLifecycle()
    val liveVoiceMuted by viewModel.liveVoiceMuted.collectAsStateWithLifecycle()
    val liveVoiceSpeakerOn by viewModel.liveVoiceSpeakerOn.collectAsStateWithLifecycle()
    val liveVoiceLastReply by viewModel.liveVoiceLastReply.collectAsStateWithLifecycle()
    val liveVoiceError by viewModel.liveVoiceError.collectAsStateWithLifecycle()
    val isLiveVoiceSpeaking by viewModel.isLiveVoiceSpeaking.collectAsStateWithLifecycle()
    val recapTransformConfig by viewModel.recapTransformConfig.collectAsStateWithLifecycle()
    val freshGreetingMessage by viewModel.freshGreetingMessage.collectAsStateWithLifecycle()
    val voiceLanguageCode by viewModel.voiceLanguageCode.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceController.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceController.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.voiceController.rmsDb.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceController.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceController.voiceError.collectAsStateWithLifecycle()

    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val activeEmail by viewModel.activeUserEmailFlow.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val isLoadingAdminUsers by viewModel.isLoadingAdminUsers.collectAsStateWithLifecycle()
    val adminKeyTestResults by viewModel.adminKeyTestResults.collectAsStateWithLifecycle()
    val testingAdminKeyId by viewModel.testingAdminKeyId.collectAsStateWithLifecycle()
    val isTestingAllAdminKeys by viewModel.isTestingAllAdminKeys.collectAsStateWithLifecycle()
    val bulkAdminTestSummary by viewModel.bulkAdminTestSummary.collectAsStateWithLifecycle()
    val adminFetchedModels by viewModel.adminFetchedModels.collectAsStateWithLifecycle()
    val adminModelFetchStatus by viewModel.adminModelFetchStatus.collectAsStateWithLifecycle()
    val fetchingAdminModelsProvider by viewModel.fetchingAdminModelsProvider.collectAsStateWithLifecycle()
    val topMessageLinkAccentActive by viewModel.topMessageLinkAccentActive.collectAsStateWithLifecycle()
    val viewedSharedLink by viewModel.viewedSharedLink.collectAsStateWithLifecycle()
    val interactiveArtifactsMap by viewModel.interactiveArtifacts.collectAsStateWithLifecycle()
    val runningArtifactAiId by viewModel.runningArtifactAiId.collectAsStateWithLifecycle()
    val liveWorkspaceOpen by viewModel.liveWorkspaceOpen.collectAsStateWithLifecycle()
    val activeLiveWorkspace by viewModel.activeLiveWorkspace.collectAsStateWithLifecycle()
    val acetatePayloadsMap by viewModel.acetatePayloads.collectAsStateWithLifecycle()
    val stickerPressPayloadsMap by viewModel.stickerPressPayloads.collectAsStateWithLifecycle()
    val omniTransitionPayloadsMap by viewModel.omniTransitionPayloads.collectAsStateWithLifecycle()
    val busyCreativeArtifactIds by viewModel.busyCreativeArtifactIds.collectAsStateWithLifecycle()
    val creativeArtifactStatuses by viewModel.creativeArtifactStatuses.collectAsStateWithLifecycle()
    val activeOmniWorkspaceId by viewModel.activeOmniWorkspaceId.collectAsStateWithLifecycle()
    val isAgentTaskRunning by viewModel.isAgentTaskRunning.collectAsStateWithLifecycle()
    val scheduledAutoTasks by viewModel.scheduledAutoTasks.collectAsStateWithLifecycle()
    val voiceStudioSettings by viewModel.voiceStudioSettings.collectAsStateWithLifecycle()
    val telegramBotRunning by viewModel.telegramBotRunning.collectAsStateWithLifecycle()
    val telegramBotStatusLog by viewModel.telegramBotStatusLog.collectAsStateWithLifecycle()
    val testingMcpServerId by viewModel.testingMcpServerId.collectAsStateWithLifecycle()
    val mcpServerTestStatuses by viewModel.mcpServerTestStatuses.collectAsStateWithLifecycle()
    val codeExecutionResults by viewModel.codeExecutionResults.collectAsStateWithLifecycle()
    val runningCodeBlockKeys by viewModel.runningCodeBlockKeys.collectAsStateWithLifecycle()
    val vipEntitlement by viewModel.vipEntitlement.collectAsStateWithLifecycle()
    val dailyUsage by viewModel.dailyUsage.collectAsStateWithLifecycle()
    val effectiveVipTier by viewModel.effectiveVipTier.collectAsStateWithLifecycle()
    val adminPaymentRequests by viewModel.adminPaymentRequests.collectAsStateWithLifecycle()
    val adminVipKeys by viewModel.adminVipKeys.collectAsStateWithLifecycle()
    val adminActiveVipAccounts by viewModel.adminActiveVipAccounts.collectAsStateWithLifecycle()
    val isLoadingVipAdmin by viewModel.isLoadingVipAdmin.collectAsStateWithLifecycle()
    val vipActionInFlight by viewModel.vipActionInFlight.collectAsStateWithLifecycle()
    val teamsModeEnabled by viewModel.teamsModeEnabled.collectAsStateWithLifecycle()
    val selectedTeamTopology by viewModel.selectedTeamTopology.collectAsStateWithLifecycle()
    val activeTeamRun by viewModel.activeTeamRun.collectAsStateWithLifecycle()
    val teamPanelOpen by viewModel.teamPanelOpen.collectAsStateWithLifecycle()
    val interactiveGuideState by viewModel.interactiveGuideState.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val vipIsExpired = remember(vipEntitlement) { vipEntitlement.isExpired() }
    val vipRemainingDays = remember(vipEntitlement) { vipEntitlement.remainingDays() }

    var inputText by remember { mutableStateOf("") }
    var drawerSearchQuery by remember { mutableStateOf("") }
    var renamingSession by remember { mutableStateOf<ChatSession?>(null) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var showPreferencesDialog by remember { mutableStateOf(false) }
    var showArchitectureDialog by remember { mutableStateOf(false) }
    var showAdminControlDialog by remember { mutableStateOf(false) }
    var showProfileSettingsScreen by remember { mutableStateOf(false) }
    var showPluginsScreen by remember { mutableStateOf(false) }
    var showVipMembershipScreen by remember { mutableStateOf(false) }
    var showVoiceStudioSheet by remember { mutableStateOf(false) }
    var showRecapTransformDialog by remember { mutableStateOf(false) }
    val googlePluginsState by viewModel.googlePluginsState.collectAsStateWithLifecycle()
    val authorizingPluginTarget by viewModel.authorizingPluginTarget.collectAsStateWithLifecycle()
    val globalPluginError by viewModel.globalPluginError.collectAsStateWithLifecycle()
    var showAutoTasksSheet by remember { mutableStateOf(false) }
    var showWorkspaceBridgeDialog by remember { mutableStateOf(false) }
    var showCompactLiveWorkspace by remember { mutableStateOf(false) }
    var showGreetingDialog by remember { mutableStateOf(false) }
    var showCoinInfoDialog by remember { mutableStateOf(false) }
    var showOpenLinkDialog by remember { mutableStateOf(false) }
    var activeArtifact by remember { mutableStateOf<ArtifactPayload?>(null) }
    val artifactVersions = remember(activeSessionId) { mutableStateListOf<ArtifactPayload>() }
    val highlightedCitationByMessage = remember(activeSessionId) { mutableStateMapOf<String, Int>() }
    var activePdfArtifact by remember { mutableStateOf<Pair<String, MessageArtifactInfo>?>(null) }
    var activeEditableDocArtifact by remember { mutableStateOf<Pair<String, MessageArtifactInfo>?>(null) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }

    fun openArtifactInSidePanel(payload: ArtifactPayload) {
        val existingForId = artifactVersions.filter { it.id == payload.id }
        val resolved = if (existingForId.any { it.sourceCode == payload.sourceCode }) {
            existingForId.first { it.sourceCode == payload.sourceCode }
        } else {
            val nextVer = (existingForId.maxOfOrNull { it.version } ?: 0) + 1
            val versioned = payload.copy(version = nextVer)
            artifactVersions.add(versioned)
            versioned
        }
        activeArtifact = resolved
    }

    fun applyArtifactEditedVersion(base: ArtifactPayload, newCode: String) {
        val detectedType = ArtifactMimeType.entries.firstOrNull { it.mimeType == base.mimeType }
            ?: classifyArtifactMimeType(base.language, newCode)
        val updatedPreview = buildArtifactPreviewHtml(detectedType, newCode)
        val nextVer = (artifactVersions.filter { it.id == base.id }.maxOfOrNull { it.version } ?: base.version) + 1
        val nextArtifact = base.copy(
            sourceCode = newCode,
            previewHtml = updatedPreview,
            isRunnableWeb = !updatedPreview.isNullOrBlank(),
            version = nextVer
        )
        artifactVersions.add(nextArtifact)
        activeArtifact = nextArtifact
    }

    val profile = (profileState as? UiState.Success)?.data
    val greetingName = profile?.greetingName ?: "Ko"
    val themePref = ThemePreference.fromRaw(profile?.darkThemeMode)

    LaunchedEffect(Unit) {
        viewModel.refreshAdminAuthStatus(forceReload = true)
    }

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            viewModel.refreshAdminAuthStatus(forceReload = true)
        }
    }

    LaunchedEffect(copiedMessageId) {
        if (copiedMessageId != null) {
            delay(1800)
            copiedMessageId = null
        }
    }

    LaunchedEffect(openApiKeyModal, isAdminUser) {
        if (openApiKeyModal) {
            if (isAdminUser) {
                viewModel.refreshAdminVipData()
                showAdminControlDialog = true
            }
            viewModel.consumeOpenApiKeyModal()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 2),
        onResult = { uris -> uris.forEach { viewModel.attachPickedMedia(it) } }
    )
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let { viewModel.attachPickedMedia(it) } }
    )
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.attachPickedMedia(it) } }
    )
    val voiceReferencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.uploadReferenceVoiceSample(it) } }
    )
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> if (uris.isNotEmpty()) viewModel.attachPickedDocuments(uris) }
    )
    val workspaceUploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.uploadUriToWorkspace(it) } }
    )
    val phoneAllowedFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.handlePickedPhoneFilesOrMediaAfterAllow(uris) }
    )
    val phoneAllowedPhotosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
        onResult = { uris -> viewModel.handlePickedPhoneFilesOrMediaAfterAllow(uris) }
    )
    val phoneAllowedVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> viewModel.handlePickedPhoneFilesOrMediaAfterAllow(listOfNotNull(uri)) }
    )

    LaunchedEffect(pendingPhonePickerAction) {
        val action = pendingPhonePickerAction ?: return@LaunchedEffect
        viewModel.consumePendingPhonePickerAction()
        when (action) {
            PendingPhonePickerRequest.FILES_AND_APK -> phoneAllowedFilesPicker.launch(
                arrayOf(
                    "application/vnd.android.package-archive",
                    "application/zip",
                    "application/pdf",
                    "text/*",
                    "*/*"
                )
            )
            PendingPhonePickerRequest.MEDIA_IMAGES -> phoneAllowedPhotosPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            PendingPhonePickerRequest.MEDIA_VIDEOS -> phoneAllowedVideoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
        }
    }

    fun showPermissionDeniedNotice(message: String) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Settings",
                duration = androidx.compose.material3.SnackbarDuration.Long
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                val appUri = Uri.fromParts("package", context.packageName, null)
                val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
            }
        }
    }

    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingCameraCaptureUri
        pendingCameraCaptureUri = null
        if (captured && uri != null) {
            viewModel.attachPickedMedia(uri)
        }
    }

    fun launchCameraCaptureIntent() {
        val tempFile = runCatching {
            File.createTempFile("firechat_cam_", ".jpg", context.cacheDir)
        }.getOrNull() ?: return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
        pendingCameraCaptureUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCaptureIntent()
        } else {
            showPermissionDeniedNotice("Camera permission lets Firechat capture photos directly. You can still upload from gallery.")
        }
    }

    fun launchWithCameraPermission() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraCaptureIntent()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var pendingVoiceAction by remember { mutableStateOf<String?>(null) }
    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingVoiceAction) {
                "DICTATE" -> viewModel.voiceController.startListening(voiceLanguageCode) { result ->
                    inputText = if (inputText.isBlank()) result else "$inputText $result"
                }
                "LIVE" -> {
                    viewModel.setLiveVoiceOpen(true)
                }
            }
        } else {
            showPermissionDeniedNotice("Microphone permission is needed only for voice dictation and Live Voice.")
        }
        pendingVoiceAction = null
    }

    fun launchWithMicPermission(action: String) {
        if (action == "LIVE" && byokSettings.fallbackProviderCandidates().isEmpty()) {
            scope.launch {
                snackbarHostState.showSnackbar("Voice service is temporarily unavailable. Please try again later.")
            }
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            when (action) {
                "DICTATE" -> viewModel.voiceController.startListening(voiceLanguageCode) { result ->
                    inputText = if (inputText.isBlank()) result else "$inputText $result"
                }
                "LIVE" -> {
                    viewModel.setLiveVoiceOpen(true)
                }
            }
        } else {
            pendingVoiceAction = action
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    activeEditorProject?.let { editorProject ->
        VideoStudioEditorScreen(
            project = editorProject,
            initialCues = viewModel.decodeCues(editorProject.subtitleJson),
            pipelineProgress = pipelineProgress,
            onExport = { updated, cues, colorHex, res, save ->
                viewModel.updateEditorProjectAndExport(updated, cues, colorHex, res, save)
            },
            onRegenerateThumbnail = { viewModel.regenerateThumbnailForEditor(it) },
            onCancelTask = { viewModel.cancelActiveTask() },
            onClose = { viewModel.closeEditor() }
        )
        return
    }

    if (showAdminControlDialog && isAdminUser) {
        AdminControlScreen(
            currentUserEmail = activeEmail,
            currentSettings = byokSettings,
            adminUsers = adminUsers,
            isLoadingUsers = isLoadingAdminUsers,
            keyTestResults = adminKeyTestResults,
            testingKeyId = testingAdminKeyId,
            isTestingAllKeys = isTestingAllAdminKeys,
            bulkTestSummary = bulkAdminTestSummary,
            fetchedModelsByProvider = adminFetchedModels,
            modelFetchStatus = adminModelFetchStatus,
            fetchingModelsProvider = fetchingAdminModelsProvider,
            testingMcpServerId = testingMcpServerId,
            mcpServerTestStatuses = mcpServerTestStatuses,
            telegramBotRunning = telegramBotRunning,
            telegramBotStatusLog = telegramBotStatusLog,
            adminPaymentRequests = adminPaymentRequests,
            adminVipKeys = adminVipKeys,
            adminActiveVipAccounts = adminActiveVipAccounts,
            isLoadingVipAdmin = isLoadingVipAdmin,
            vipActionInFlight = vipActionInFlight,
            onRefreshVipAdmin = { viewModel.refreshAdminVipData() },
            onReviewPaymentRequest = { reqId, approve, note, durationOverride ->
                viewModel.reviewAdminPaymentRequest(
                    requestId = reqId,
                    approve = approve,
                    adminNote = note,
                    durationDaysOverride = durationOverride
                )
            },
            onGenerateVipKey = { tier, days, note, onResult ->
                viewModel.generateAdminVipKey(
                    tier = tier,
                    durationDays = days,
                    note = note,
                    onResult = onResult
                )
            },
            onRevokeVipKey = { keyCode -> viewModel.revokeAdminVipKey(keyCode) },
            onDirectActivateUserVip = { uid, tier, days, note ->
                viewModel.adminDirectActivateUserVip(
                    targetUserId = uid,
                    tier = tier,
                    durationDays = days,
                    note = note
                )
            },
            onDirectActivateUserVipByEmail = { email, tier, days, note ->
                viewModel.adminDirectActivateUserVipByEmail(
                    targetEmail = email,
                    tier = tier,
                    durationDays = days,
                    note = note
                )
            },
            onFetchModelsForProvider = { prov, key, endpoint ->
                viewModel.fetchAdminModelsForProvider(prov, key, endpoint)
            },
            onTestSharedKey = { testId, prov, key, endpoint, cap, selectedModel ->
                viewModel.testAdminSharedKey(testId, prov, key, endpoint, cap, selectedModel)
            },
            onTestAllKeys = { pools, endpoints ->
                viewModel.testAllAdminSharedKeys(pools, endpoints)
            },
            onTestRuncrateMcp = { url, token ->
                viewModel.testAdminRuncrateMcp(url, token)
            },
            onTestAdminMcpServer = { srv ->
                viewModel.testAdminMcpServer(srv)
            },
            onTestTelegramBot = { token ->
                viewModel.testTelegramBotConnection(token)
            },
            onCreateCustomAgent = { agentId, baseAgent, sysInst, agentsMd, repoUrl ->
                viewModel.createAdminCustomAgent(agentId, baseAgent, sysInst, agentsMd, repoUrl)
            },
            onRefreshUsers = { viewModel.refreshAdminUsers() },
            onSaveAdminConfig = { config, closeAfterSave ->
                viewModel.saveAdminConfig(config)
                if (closeAfterSave) {
                    showAdminControlDialog = false
                }
            },
            onDismiss = { showAdminControlDialog = false }
        )
        return
    }

    if (showPluginsScreen) {
        val resolvedOAuthClientId = remember(byokSettings.sharedAdminConfig.googleWorkspaceOAuthClientId) {
            viewModel.resolveGoogleOAuthClientId()
        }
        PluginsScreen(
            pluginsState = googlePluginsState,
            configuredOAuthClientId = resolvedOAuthClientId,
            isAdminUser = isAdminUser,
            authorizingTargetLabel = authorizingPluginTarget,
            globalPluginError = globalPluginError,
            onConnectPlugin = { plugin ->
                viewModel.startGooglePluginBrowserOAuth(listOf(plugin), plugin.name)
            },
            onConnectAllPlugins = {
                viewModel.startGooglePluginBrowserOAuth(
                    com.example.data.model.GoogleWorkspacePluginId.entries,
                    "ALL"
                )
            },
            onDisconnectPlugin = { plugin ->
                viewModel.disconnectGooglePlugin(plugin)
            },
            onDisconnectAllPlugins = {
                viewModel.disconnectAllGooglePlugins()
            },
            onOpenAdminControl = {
                if (isAdminUser) {
                    showPluginsScreen = false
                    viewModel.refreshAdminVipData()
                    showAdminControlDialog = true
                }
            },
            snackbarHostState = snackbarHostState,
            onBack = { showPluginsScreen = false }
        )
        return
    }

    if (showVipMembershipScreen) {
        val userPaymentRequests by viewModel.userPaymentRequests.collectAsStateWithLifecycle()
        VipMembershipScreen(
            isAdminUser = isAdminUser,
            vipEntitlement = vipEntitlement,
            vipPlans = byokSettings.sharedAdminConfig.vipPlans,
            myanmarPaymentConfig = byokSettings.sharedAdminConfig.myanmarPaymentConfig,
            dailyUsage = dailyUsage,
            userPaymentRequests = userPaymentRequests,
            actionInFlight = vipActionInFlight,
            onRedeemKey = { code, onResult ->
                viewModel.redeemUserVipKey(rawCode = code, onResult = onResult)
            },
            onSubmitPaymentRequest = { tier, amountMmk, method, txRef, receiptUri, userNote, durationDays, onResult ->
                viewModel.submitUserVipPayment(
                    tier = tier,
                    amountMmk = amountMmk,
                    paymentMethod = method,
                    transactionRef = txRef,
                    receiptUri = receiptUri,
                    userNote = userNote,
                    durationDays = durationDays,
                    onResult = onResult
                )
            },
            snackbarHostState = snackbarHostState,
            onBack = { showVipMembershipScreen = false }
        )
        return
    }

    if (showProfileSettingsScreen) {
        val currentFirebaseUser = remember(activeEmail) { runCatching { Firebase.auth.currentUser }.getOrNull() }
        val resolvedDisplayName = currentFirebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: greetingName
        val resolvedPhotoUrl = currentFirebaseUser?.photoUrl?.toString()
        val micGrantedNow = remember(showProfileSettingsScreen) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        }
        val cameraGrantedNow = remember(showProfileSettingsScreen) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        }
        ProfileAndSettingsScreen(
            displayName = resolvedDisplayName,
            email = activeEmail,
            photoUrl = resolvedPhotoUrl,
            isAdminUser = isAdminUser,
            greetingName = greetingName,
            themePreference = themePref,
            personalPreferences = profile?.personalPreferences.orEmpty(),
            voiceStudioSettings = voiceStudioSettings,
            selectedVoice = selectedVoice,
            selectedAspectRatio = selectedAspectRatio,
            scheduledTasksCount = scheduledAutoTasks.count { it.enabled },
            liveWorkspaceAvailable = activeLiveWorkspace != null,
            workspaceConfig = workspaceConfig,
            micGranted = micGrantedNow,
            cameraGranted = cameraGrantedNow,
            connectedPluginsCount = googlePluginsState.values.count { it.connected },
            effectiveVipTier = effectiveVipTier,
            vipRemainingDays = vipRemainingDays,
            vipIsExpired = vipIsExpired,
            onSelectTheme = { viewModel.updateThemePreference(it) },
            onToggleAutoSpeak = { enabled ->
                viewModel.updateVoiceStudioSettings { it.copy(speakRepliesAutomatically = enabled) }
            },
            onSelectAspectRatio = { viewModel.selectAspectRatio(it) },
            onOpenGreetingDialog = { showGreetingDialog = true },
            onOpenPersonalPreferences = { showPreferencesDialog = true },
            onOpenPlugins = { showPluginsScreen = true },
            onOpenVipMembership = {
                showProfileSettingsScreen = false
                showVipMembershipScreen = true
            },
            onOpenVoiceStudio = { showVoiceStudioSheet = true },
            onOpenAutoTasks = { showAutoTasksSheet = true },
            onOpenLiveWorkspace = {
                activeLiveWorkspace?.let { payload ->
                    viewModel.openLiveWorkspacePanel(payload)
                }
            },
            onOpenWorkspaceBridge = {
                showWorkspaceBridgeDialog = true
            },
            onOpenSystemAppPermissions = {
                val appUri = Uri.fromParts("package", context.packageName, null)
                val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
            },
            onTestAndroidControlInChat = { viewModel.submitInput("/control") },
            onOpenAdminControl = {
                if (isAdminUser) {
                    showProfileSettingsScreen = false
                    viewModel.refreshAdminVipData()
                    showAdminControlDialog = true
                }
            },
            onOpenAiHubKeys = {
                if (isAdminUser) {
                    showProfileSettingsScreen = false
                    showSettingsModal = true
                }
            },
            onClearChatHistory = { viewModel.clearLocalChatHistory() },
            onClearMediaCache = { viewModel.clearTemporaryMediaCache() },
            onOpenSystemArchitecture = { showArchitectureDialog = true },
            onSignOutSwitchAccount = {
                showAdminControlDialog = false
                showSettingsModal = false
                showPreferencesDialog = false
                showPluginsScreen = false
                showVipMembershipScreen = false
                showProfileSettingsScreen = false
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                    context = context,
                    onResetAppState = { viewModel.resetSessionOnSignOut() }
                )
            },
            snackbarHostState = snackbarHostState,
            onBack = { showProfileSettingsScreen = false }
        )
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 315.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StarburstFlameEmblem(size = 28.dp, animateSpin = false)
                            Text("Firechat ai", style = MaterialTheme.typography.headlineSmall)
                        }
                        StudioCoinBadge(
                            coinCount = byokSettings.coinBalance,
                            onClick = { showCoinInfoDialog = true }
                        )
                    }

                    NavigationDrawerItem(
                        label = { Text("New Studio Chat") },
                        selected = activeSessionId == null,
                        onClick = {
                            viewModel.startNewSession()
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(Icons.Rounded.AddComment, contentDescription = null) }
                    )

                    NavigationDrawerItem(
                        label = { Text("Settings") },
                        badge = {
                            Text(
                                text = "Voice · Theme · Control",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        selected = showProfileSettingsScreen,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showProfileSettingsScreen = true
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        modifier = Modifier.testTag("drawer_profile_settings")
                    )

                    NavigationDrawerItem(
                        label = { Text("VIP Plans & Key") },
                        badge = {
                            val badgeColor = when {
                                vipIsExpired -> com.example.ui.theme.AmberWarning
                                effectiveVipTier == VipTier.VIP_V3 -> Color(0xFF7C3AED)
                                effectiveVipTier == VipTier.VIP_V2 || effectiveVipTier == VipTier.VIP_V1 -> Color(0xFFD97706)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                text = when {
                                    vipIsExpired -> "VIP · Expired"
                                    effectiveVipTier != VipTier.FREE && vipRemainingDays > 0 -> "${effectiveVipTier.displayName} · ${vipRemainingDays}d"
                                    effectiveVipTier != VipTier.FREE -> effectiveVipTier.displayName
                                    else -> "Free · MMK"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColor
                            )
                        },
                        selected = showVipMembershipScreen,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showVipMembershipScreen = true
                        },
                        icon = { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null) },
                        modifier = Modifier.testTag("drawer_vip_membership")
                    )

                    NavigationDrawerItem(
                        label = { Text("Open Shared Message Link") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showOpenLinkDialog = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = if (topMessageLinkAccentActive) Color(0xFF60A5FA) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("drawer_open_shared_link")
                    )

                    HorizontalDivider()

                    Text(
                        "Recent Conversations",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = drawerSearchQuery,
                        onValueChange = { drawerSearchQuery = it },
                        placeholder = { Text("Search chats…", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (drawerSearchQuery.isNotBlank()) {
                                IconButton(onClick = { drawerSearchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_search_chats")
                    )
                    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
                    val filteredSessions = remember(sessions, drawerSearchQuery) {
                        val q = drawerSearchQuery.trim()
                        if (q.isEmpty()) sessions
                        else sessions.filter {
                            it.title.contains(q, ignoreCase = true) ||
                                it.lastMessagePreview.contains(q, ignoreCase = true)
                        }
                    }
                    if (filteredSessions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            filteredSessions.forEach { session ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.openSession(session.id)
                                            scope.launch { drawerState.close() }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(session.title),
                                            fontWeight = if (session.id == activeSessionId) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (session.lastMessagePreview.isNotBlank()) {
                                            Text(
                                                text = session.lastMessagePreview,
                                                style = MaterialTheme.typography.labelSmall.withMyanmarSupport(session.lastMessagePreview),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { renamingSession = session },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DriveFileRenameOutline,
                                            contentDescription = "Rename session",
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteSession(session.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete session",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (drawerSearchQuery.isBlank() &&
                                sessions.size >= sessionsLimit.toInt() &&
                                sessionsLimit < 200L
                            ) {
                                TextButton(
                                    onClick = { viewModel.loadMoreSessions() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("drawer_load_more_sessions")
                                ) {
                                    Text(
                                        text = "Load more chats",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                    }

                    HorizontalDivider()

                    val profileVipAccent = when {
                        vipIsExpired -> com.example.ui.theme.AmberWarning
                        effectiveVipTier == VipTier.VIP_V3 -> Color(0xFF7C3AED)
                        effectiveVipTier == VipTier.VIP_V2 || effectiveVipTier == VipTier.VIP_V1 -> Color(0xFFD97706)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    ClaySurface(
                        cornerRadius = 14.dp,
                        accentColor = profileVipAccent,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showVipMembershipScreen = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_profile_vip_entry")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (effectiveVipTier == VipTier.FREE && !vipIsExpired) Icons.Rounded.Key else Icons.Rounded.WorkspacePremium,
                                contentDescription = "Open VIP Plans and Redeem Key",
                                tint = profileVipAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        vipIsExpired -> "VIP · Expired"
                                        effectiveVipTier == VipTier.FREE -> "VIP / Redeem Key"
                                        else -> "${effectiveVipTier.displayName} Active"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        vipIsExpired -> "Expired · Tap to renew with MMK or VIP Key"
                                        effectiveVipTier == VipTier.FREE -> "Tap to enter VIP Key or view MMK plans"
                                        vipRemainingDays > 0 -> "$vipRemainingDays day(s) remaining · No Image Gen"
                                        else -> "Active tier · No Image Gen"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = profileVipAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = when {
                                        vipIsExpired -> "Expired"
                                        effectiveVipTier == VipTier.FREE -> "Key"
                                        vipRemainingDays > 0 -> "${vipRemainingDays}d"
                                        else -> effectiveVipTier.displayName
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = profileVipAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    ClaySurface(
                        cornerRadius = 14.dp,
                        accentColor = if (isAdminUser) Color(0xFF7C3AED) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_signed_in_email")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isAdminUser) Icons.Rounded.VerifiedUser else Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                tint = if (isAdminUser) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = activeEmail,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isAdminUser) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAdminUser) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF7C3AED).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "Admin",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF7C3AED),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isAdminUser) {
                        val sharedCfg = byokSettings.sharedAdminConfig
                        val activeAdminKeys = sharedCfg.sharedKeyPools.values
                            .flatten()
                            .count { it.enabled && it.apiKey.isNotBlank() } +
                            (if (ByokSettings.builtinGeminiKeyOrNull() != null &&
                                sharedCfg.enabledProviders["GEMINI"] != false
                            ) 1 else 0)
                        val poolReady = sharedCfg.allowZeroKeyUserAccess && activeAdminKeys > 0
                        ClaySurface(
                            cornerRadius = 16.dp,
                            accentColor = Color(0xFF7C3AED),
                            onClick = {
                                scope.launch {
                                    drawerState.close()
                                    viewModel.refreshAdminVipData()
                                    showAdminControlDialog = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_admin_control")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF7C3AED).copy(alpha = 0.16f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = "Open Admin Control",
                                        tint = Color(0xFF7C3AED),
                                        modifier = Modifier.padding(7.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Admin Control",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (poolReady) {
                                            "Firechat Ai 1pro · $activeAdminKeys active key(s)"
                                        } else {
                                            "Firechat Ai 1pro · Setup & Keys"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (poolReady) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF7C3AED)
                                ) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    NavigationDrawerItem(
                        label = { Text("Sign Out / Switch Account") },
                        selected = false,
                        onClick = {
                            showAdminControlDialog = false
                            showSettingsModal = false
                            showPreferencesDialog = false
                            showProfileSettingsScreen = false
                            scope.launch { drawerState.close() }
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = onSignedOut,
                                context = context,
                                onResetAppState = { viewModel.resetSessionOnSignOut() }
                            )
                        },
                        icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                        modifier = Modifier.testTag("drawer_sign_out")
                    )
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (topMessageLinkAccentActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF1D4ED8),
                                            Color(0xFF3B82F6),
                                            Color(0xFF60A5FA)
                                        )
                                    )
                                )
                                .testTag("top_blue_link_accent_bar")
                        )
                    }
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (topMessageLinkAccentActive) {
                                Color(0xFF1E3A8A).copy(alpha = 0.24f)
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                StarburstFlameEmblem(size = 21.dp, animateSpin = false)
                                Text(
                                    text = "Firechat ai",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (topMessageLinkAccentActive) {
                                    Surface(
                                        onClick = { showOpenLinkDialog = true },
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF2563EB).copy(alpha = 0.18f),
                                        border = BorderStroke(0.8.dp, Color(0xFF3B82F6).copy(alpha = 0.7f)),
                                        modifier = Modifier.testTag("top_blue_link_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = null,
                                                tint = Color(0xFF60A5FA),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "Link",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF93C5FD)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            val isDarkHeader = MaterialTheme.colorScheme.background.red < 0.5f &&
                                MaterialTheme.colorScheme.background.green < 0.5f &&
                                MaterialTheme.colorScheme.background.blue < 0.5f
                            val adminFg = if (isDarkHeader) Color(0xFFC4B5FD) else Color(0xFF5B21B6)
                            val adminBg = Color(0xFF7C3AED).copy(alpha = if (isDarkHeader) 0.22f else 0.11f)
                            val adminBorder = Color(0xFF7C3AED).copy(alpha = if (isDarkHeader) 0.55f else 0.35f)
                            if (isAdminUser) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            viewModel.refreshAdminVipData()
                                            showAdminControlDialog = true
                                        }
                                        .testTag("top_header_admin_control_pill")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = adminBg,
                                        border = BorderStroke(0.85.dp, adminBorder),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AdminPanelSettings,
                                                contentDescription = "Open Admin Control",
                                                tint = adminFg,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = adminFg,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            val headerVipTint = when {
                                vipIsExpired -> if (isDarkHeader) Color(0xFFFCD34D) else Color(0xFFB45309)
                                effectiveVipTier == VipTier.VIP_V3 -> if (isDarkHeader) Color(0xFFC4B5FD) else Color(0xFF5B21B6)
                                effectiveVipTier == VipTier.VIP_V2 || effectiveVipTier == VipTier.VIP_V1 ->
                                    if (isDarkHeader) Color(0xFFFBBF24) else Color(0xFF92400E)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val headerVipFill = when {
                                vipIsExpired -> Color(0xFFF59E0B).copy(alpha = if (isDarkHeader) 0.18f else 0.12f)
                                effectiveVipTier == VipTier.VIP_V3 -> Color(0xFF7C3AED).copy(alpha = if (isDarkHeader) 0.22f else 0.11f)
                                effectiveVipTier == VipTier.VIP_V2 || effectiveVipTier == VipTier.VIP_V1 ->
                                    Color(0xFFD97706).copy(alpha = if (isDarkHeader) 0.20f else 0.12f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val headerVipBorder = when {
                                vipIsExpired -> Color(0xFFF59E0B).copy(alpha = 0.52f)
                                effectiveVipTier == VipTier.VIP_V3 -> Color(0xFF7C3AED).copy(alpha = 0.48f)
                                effectiveVipTier == VipTier.VIP_V2 || effectiveVipTier == VipTier.VIP_V1 ->
                                    Color(0xFFD97706).copy(alpha = 0.48f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
                            }
                            val vipPillLabel = when {
                                vipIsExpired -> "Expired"
                                effectiveVipTier == VipTier.FREE -> "VIP"
                                vipRemainingDays > 0 -> "${effectiveVipTier.badge} · ${vipRemainingDays}d"
                                else -> effectiveVipTier.badge
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { showVipMembershipScreen = true }
                                    .testTag("top_header_vip_pill")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = headerVipFill,
                                    border = BorderStroke(0.85.dp, headerVipBorder),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (effectiveVipTier == VipTier.FREE && !vipIsExpired) {
                                                Icons.Rounded.Key
                                            } else {
                                                Icons.Rounded.WorkspacePremium
                                            },
                                            contentDescription = "VIP Status and Plans",
                                            tint = headerVipTint,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = vipPillLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = headerVipTint,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { viewModel.startNewSession() },
                                modifier = Modifier.testTag("new_chat_button")
                            ) {
                                Icon(Icons.Rounded.AddComment, contentDescription = "New chat")
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
            val messages = remember(rawMessages, activeSessionId, freshGreetingMessage) {
                if (rawMessages.isEmpty() && activeSessionId == null && freshGreetingMessage != null) {
                    listOf(freshGreetingMessage!!)
                } else {
                    rawMessages
                }
            }
            LaunchedEffect(activeSessionId, messagesState) {
                val isSuccess = messagesState is UiState.Success
                val loaded = (messagesState as? UiState.Success)?.data.orEmpty()
                viewModel.triggerFreshChatGreetingIfNeeded(activeSessionId, loaded, isSuccess)
            }
            val listState = rememberLazyListState()
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val isImeOpen = imeBottomPx > 0
            var autoFollowStream by remember(activeSessionId) { mutableStateOf(true) }

            LaunchedEffect(listState) {
                snapshotFlow {
                    val info = listState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()
                    val isAtBottom = info.totalItemsCount == 0 ||
                        (lastVisible != null &&
                            lastVisible.index >= info.totalItemsCount - 1 &&
                            lastVisible.offset + lastVisible.size <= info.viewportEndOffset + 48)
                    Triple(listState.isScrollInProgress, listState.canScrollForward, isAtBottom)
                }.collect { (isScrolling, canForward, isAtBottom) ->
                    if (isScrolling && canForward) {
                        autoFollowStream = false
                    } else if (!isScrolling && isAtBottom) {
                        autoFollowStream = true
                    }
                }
            }

            LaunchedEffect(messages.lastOrNull()?.id) {
                if (messages.lastOrNull()?.role == "USER") {
                    autoFollowStream = true
                }
            }

            LaunchedEffect(messages.size, streamingReply, inlineMediaProgress.active, autoFollowStream) {
                if (autoFollowStream && !listState.isScrollInProgress && (messages.isNotEmpty() || inlineMediaProgress.active)) {
                    val targetIdx = if (streamingReply != null || inlineMediaProgress.active || activeAgentSteps.isNotEmpty()) {
                        messages.size
                    } else {
                        (messages.size - 1).coerceAtLeast(0)
                    }
                    if (streamingReply != null && !inlineMediaProgress.active) {
                        listState.scrollToItem(targetIdx)
                    } else {
                        listState.animateScrollToItem(targetIdx)
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(
                        WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)
                    )
            ) {
                val isWideSplitScreen = maxWidth >= 720.dp
                val splitWorkspacePayload = activeLiveWorkspace
                val activeOmniWorkspacePayload = activeOmniWorkspaceId?.let { omniTransitionPayloadsMap[it] }
                val showSideBySideWorkspace = isWideSplitScreen && liveWorkspaceOpen && splitWorkspacePayload != null
                val showSideBySideOmni = isWideSplitScreen && activeOmniWorkspacePayload != null
                val showSideBySideArtifact = isWideSplitScreen && activeArtifact != null && !showSideBySideWorkspace && !showSideBySideOmni

                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(if (showSideBySideWorkspace || showSideBySideOmni || showSideBySideArtifact) 0.53f else 1f)
                            .fillMaxHeight()
                    ) {
                        if (!isWideSplitScreen && liveWorkspaceOpen && splitWorkspacePayload != null) {
                            Surface(
                                onClick = { showCompactLiveWorkspace = true },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("compact_live_workspace_banner"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "LIVE WORKSPACE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldSuccess
                                        )
                                        Text(
                                            text = splitWorkspacePayload.title,
                                            style = MaterialTheme.typography.labelLarge.withMyanmarSupport(splitWorkspacePayload.title),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Open",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                    if (messages.isEmpty() && streamingReply == null && !inlineMediaProgress.active && activeAgentSteps.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Column(
                                modifier = Modifier.widthIn(max = 520.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                StarburstFlameEmblem(size = 56.dp)

                                Text(
                                    text = "Back at it, $greetingName",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (messages.size >= messagesLimit.toInt() && messagesLimit < 300L) {
                                item(key = "load_older_messages_button") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(
                                            onClick = { viewModel.loadMoreMessages() },
                                            modifier = Modifier.testTag("load_older_messages_button")
                                        ) {
                                            Text(
                                                text = "Load older messages",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                            items(messages, key = { it.id }) { msg ->
                                EditorialMessageItem(
                                    message = msg,
                                    isProChat = selectedTierMode == ChatTierMode.PRO_CHAT,
                                    isCopied = copiedMessageId == msg.id,
                                    showApiKeyAction = false,
                                    onOpenSplitWorkspace = { payload ->
                                        viewModel.openLiveWorkspacePanel(payload)
                                        if (!isWideSplitScreen) {
                                            showCompactLiveWorkspace = true
                                        }
                                    },
                                    originalImagePath = msg.localMediaPath?.let { editedImageOriginals[it] },
                                    workspaceConfig = workspaceConfig,
                                    availableWorkspaceFolders = availableWorkspaceFolders,
                                    workspaceUploadProgress = workspaceUploadProgress,
                                    codeExecutionResults = codeExecutionResults,
                                    runningCodeBlockKeys = runningCodeBlockKeys,
                                    highlightedCitationIndex = highlightedCitationByMessage[msg.id],
                                    onRunCodeBlock = { blockKey, lang, code ->
                                        viewModel.runCodeBlock(blockKey, lang, code)
                                    },
                                    onCitationClick = { idx ->
                                        highlightedCitationByMessage[msg.id] = idx
                                    },
                                    interactiveArtifactsMap = interactiveArtifactsMap,
                                    runningArtifactAiId = runningArtifactAiId,
                                    acetatePayloadsMap = acetatePayloadsMap,
                                    stickerPressPayloadsMap = stickerPressPayloadsMap,
                                    omniTransitionPayloadsMap = omniTransitionPayloadsMap,
                                    busyCreativeArtifactIds = busyCreativeArtifactIds,
                                    creativeArtifactStatuses = creativeArtifactStatuses,
                                    onUpdateAcetate = { updated -> viewModel.updateAcetatePayload(updated) },
                                    onApplyAcetateBackground = { payload, bgPrompt, isRelight, resolution ->
                                        viewModel.applyAcetateBackground(payload, bgPrompt, isRelight, resolution)
                                    },
                                    onDownloadAcetateLayerPng = { layer -> viewModel.downloadAcetateLayerPng(layer) },
                                    onDownloadAcetateZip = { payload -> viewModel.downloadAcetateZip(payload) },
                                    onAddSticker = { payload, customPrompt ->
                                        viewModel.addCustomStickerToPress(payload, customPrompt)
                                    },
                                    onRemoveSticker = { payload, stickerId ->
                                        viewModel.removeStickerFromPress(payload, stickerId)
                                    },
                                    onDownloadStickerPng = { sticker, border ->
                                        viewModel.downloadStickerPng(sticker, border)
                                    },
                                    onDownloadStickerSheetPng = { payload, guides ->
                                        viewModel.downloadStickerSheetPng(payload, guides)
                                    },
                                    onDownloadStickerZip = { payload ->
                                        viewModel.downloadStickerPressZip(payload)
                                    },
                                    onUpdateOmniTransition = { updated -> viewModel.updateOmniTransitionPayload(updated) },
                                    onRenderOmniTransition = { payload, technique, note ->
                                        viewModel.renderNewOmniTransitionTake(payload, technique, note)
                                    },
                                    onExtendOmni10s = { payload, takeIdx, note ->
                                        viewModel.extendOmniTransition10s(payload, takeIdx, note)
                                    },
                                    onDownloadOmniMp4 = { take -> viewModel.downloadOmniTakeMp4(take) },
                                    onExpandOmniWorkspace = { payloadId -> viewModel.openOmniWorkspace(payloadId) },
                                    onCopyMessage = { content ->
                                        val clean = cleanPlainTextForCopy(content)
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Firechat ai", clean))
                                        copiedMessageId = msg.id
                                    },
                                    onEditUserMessage = { prevText ->
                                        inputText = prevText
                                    },
                                    onRegenerateMessage = { viewModel.regenerateMessage(msg.id) },
                                    onReadAloudMessage = { viewModel.readAloudText(msg.text) },
                                    onExportMessage = { messageToShare ->
                                        val localPath = messageToShare.localMediaPath
                                        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
                                            val f = File(localPath)
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                            val mime = when {
                                                localPath.endsWith(".mp4") -> "video/mp4"
                                                localPath.endsWith(".mp3") -> "audio/mpeg"
                                                localPath.endsWith(".html") -> "text/html"
                                                localPath.endsWith(".pdf") -> "application/pdf"
                                                localPath.endsWith(".png") || localPath.endsWith(".jpg") -> "image/*"
                                                else -> "text/plain"
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = mime
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Export from Firechat ai"))
                                        } else {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, messageToShare.text)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share response"))
                                        }
                                    },
                                    onOpenArtifact = { openArtifactInSidePanel(it) },
                                    onOpenPdfArtifact = { art ->
                                        activePdfArtifact = msg.id to art
                                    },
                                    onApplyPdfLayout = { art, updatedDoc, downloadAfter ->
                                        viewModel.updatePdfLayoutAndRecompile(msg.id, art, updatedDoc, downloadAfter)
                                    },
                                    onUseWebImageInChat = { webImage ->
                                        viewModel.useWebImageInChat(webImage)
                                    },
                                    onOpenDocArtifact = { art ->
                                        activeEditableDocArtifact = msg.id to art
                                    },
                                    onDownloadArtifact = { art ->
                                        viewModel.downloadArtifactToDevice(art)
                                    },
                                    onTweakVideoSpec = { art, nextSpec ->
                                        viewModel.tweakInlineVideoSpec(msg.id, art, nextSpec)
                                    },
                                    onOpenProjectInEditor = { projId ->
                                        viewModel.openProjectById(projId)
                                    },
                                    onDownloadImage = { path ->
                                        viewModel.saveImageToGallery(path)
                                    },
                                    onEditAgain = { path ->
                                        viewModel.attachExistingImageForEdit(path)
                                    },
                                    onAnimateImage = { path ->
                                        viewModel.turnImageIntoVideoInChat(path)
                                    },
                                    onSelectFollowUp = { suggestion ->
                                        val attachedPath = msg.localMediaPath
                                            ?.takeIf { File(it).exists() && msg.attachmentType == "IMAGE" }
                                        if (attachedPath != null) {
                                            viewModel.runFollowUpWithOptionalImage(suggestion, attachedPath)
                                        } else {
                                            viewModel.submitInput(suggestion)
                                        }
                                    },
                                    onAllowPhonePermission = { art ->
                                        viewModel.respondToPhonePermission(msg.id, art, allow = true)
                                    },
                                    onDenyPhonePermission = { art ->
                                        viewModel.respondToPhonePermission(msg.id, art, allow = false)
                                    },
                                    onPairAdbWorkspace = { hostPort, code, bridge, tailscale, ssh ->
                                        viewModel.pairAndSaveAdbWorkspace(hostPort, code, bridge, tailscale, ssh)
                                    },
                                    onOpenWorkspaceFromAdb = {
                                        viewModel.openWorkspaceBrowserInChat()
                                    },
                                    onApproveCommand = { art ->
                                        viewModel.respondToCommandApproval(msg.id, art, approve = true)
                                    },
                                    onChangeAndApproveCommand = { art, editedCmd, editedTarget ->
                                        viewModel.respondToCommandApproval(
                                            msg.id,
                                            art,
                                            approve = true,
                                            editedCommand = editedCmd,
                                            editedTarget = editedTarget
                                        )
                                    },
                                    onRejectCommand = { art ->
                                        viewModel.respondToCommandApproval(msg.id, art, approve = false)
                                    },
                                    onSwitchWorkspaceFolder = { art, newFolder ->
                                        viewModel.switchWorkspaceFolder(msg.id, art, newFolder)
                                    },
                                    onNavigateWorkspacePath = { art, nextPath ->
                                        viewModel.browseWorkspacePath(msg.id, art, nextPath)
                                    },
                                    onInspectWorkspaceEntry = { entry, folder ->
                                        viewModel.inspectWorkspaceEntry(entry, folder)
                                    },
                                    onUploadToWorkspace = { art ->
                                        viewModel.registerActiveWorkspaceTarget(msg.id, art)
                                        workspaceUploadPicker.launch(arrayOf("*/*"))
                                    },
                                    onSaveWorkspaceUrls = { art, tsUrl, brUrl ->
                                        viewModel.saveWorkspaceConnectionUrls(msg.id, art, tsUrl, brUrl)
                                    },
                                    onRetryInlineError = { art ->
                                        viewModel.retryInlineError(art)
                                    },
                                    onOpenApiKeySettings = {
                                        if (isAdminUser) {
                                            viewModel.refreshAdminUsers()
                                            showAdminControlDialog = true
                                        }
                                    },
                                    onShareFile = { path ->
                                        val file = File(path)
                                        if (file.exists()) {
                                            val shareUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val mime = when {
                                                path.endsWith(".mp4") -> "video/mp4"
                                                path.endsWith(".mp3") -> "audio/mpeg"
                                                path.endsWith(".wav") -> "audio/wav"
                                                path.endsWith(".srt") -> "application/x-subrip"
                                                path.endsWith(".html") -> "text/html"
                                                path.endsWith(".pdf") -> "application/pdf"
                                                else -> "image/png"
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = mime
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share from Firechat ai"))
                                        }
                                    },
                                    onUpdateInteractiveArtifact = { updated ->
                                        viewModel.updateInteractiveArtifact(updated)
                                    },
                                    onRunInteractiveArtifactAi = { payload ->
                                        viewModel.runInteractiveArtifactAiAction(payload)
                                    },
                                    onDuplicateInteractiveArtifact = { payload ->
                                        viewModel.duplicateInteractiveArtifact(payload)
                                    },
                                    onResetInteractiveArtifact = { payload ->
                                        viewModel.resetInteractiveArtifact(payload)
                                    },
                                    onCopyShareLink = { targetMsg ->
                                        viewModel.createAndCopyShareLinkForMessage(targetMsg)
                                    },
                                    onSaveAsRoutine = { targetMsg ->
                                        viewModel.saveMessageAsRoutine(
                                            title = targetMsg.text.lineSequence().firstOrNull()?.take(36).orEmpty().ifBlank { "Saved Routine" },
                                            prompt = targetMsg.text.take(600)
                                        )
                                    },
                                    onOpenTeamPanel = {
                                        viewModel.setTeamPanelOpen(true)
                                    }
                                )
                            }

                            if (streamingReply != null || activeAgentSteps.isNotEmpty() || inlineMediaProgress.active) {
                                item(key = "streaming_reply") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 680.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Firechat Ai",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = EditorialSerifFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (activeAgentSteps.isNotEmpty()) {
                                            AgentStepTimelineCard(
                                                steps = activeAgentSteps,
                                                initiallyExpanded = true
                                            )
                                        }
                                        if (inlineMediaProgress.active) {
                                            InlineMediaProgressCard(
                                                title = inlineMediaProgress.title,
                                                stageLabel = inlineMediaProgress.stageLabel,
                                                progress = inlineMediaProgress.progress,
                                                aspectRatioLabel = inlineMediaProgress.aspectRatio,
                                                onCancel = { viewModel.cancelActiveTask() }
                                            )
                                        }
                                        if (!streamingReply.isNullOrBlank()) {
                                            ClaudeEditorialContent(
                                                rawText = streamingReply.orEmpty(),
                                                isStreaming = true,
                                                isProChat = selectedTierMode == ChatTierMode.PRO_CHAT,
                                                codeExecutionResults = codeExecutionResults,
                                                runningCodeBlockKeys = runningCodeBlockKeys,
                                                onRunCodeBlock = { blockKey, lang, code ->
                                                    viewModel.runCodeBlock(blockKey, lang, code)
                                                },
                                                onOpenArtifact = { openArtifactInSidePanel(it) }
                                            )
                                        } else if (!inlineMediaProgress.active) {
                                            Text(
                                                text = "Thinking…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                }

                if (selectedMode == StudioMode.RECAP) {
                    Surface(
                        onClick = { showRecapTransformDialog = true },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("recap_transform_banner_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Recap Shield · Dub:${if (recapTransformConfig.enableBurmeseDubbing) "ON" else "OFF"} · Blur:${if (recapTransformConfig.enableWatermarkBlurBox) "ON" else "OFF"} · ${recapTransformConfig.pacingSpeedMultiplier}x · ${recapTransformConfig.colorGrade.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Transform settings",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Controls",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                InteractiveGuideOverlay(
                    guide = interactiveGuideState,
                    onAdvance = { viewModel.advanceGuideStep() },
                    onDismiss = { viewModel.dismissGuide() }
                )

                // Compact grouped Studio & Workflow pill strip strictly outside/above the clean input capsule
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChatTierMode.entries.forEach { tier ->
                        CompactStripPill(
                            label = when (tier) {
                                ChatTierMode.LOW_CHAT -> "Low"
                                ChatTierMode.BALANCED_CHAT -> "Chat"
                                ChatTierMode.PRO_CHAT -> "Pro"
                                ChatTierMode.MAKE_CODE -> "MakeCode"
                            },
                            selected = selectedTierMode == tier,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = { viewModel.selectChatTierMode(tier) },
                            testTag = "strip_tier_${tier.name.lowercase()}"
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(16.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )
                    CompactStripPill(
                        label = "1Pro Advisor",
                        selected = selectedSpecialtyMode == StudioSpecialtyMode.ADVISOR_1PRO,
                        accentColor = Color(0xFF0EA5E9),
                        onClick = {
                            viewModel.selectSpecialtyMode(
                                if (selectedSpecialtyMode == StudioSpecialtyMode.ADVISOR_1PRO) StudioSpecialtyMode.NONE
                                else StudioSpecialtyMode.ADVISOR_1PRO
                            )
                        },
                        testTag = "strip_1pro_advisor"
                    )
                    CompactStripPill(
                        label = "Prompt Idea",
                        selected = selectedSpecialtyMode == StudioSpecialtyMode.PROMPT_IDEA,
                        accentColor = Color(0xFFF59E0B),
                        onClick = {
                            viewModel.selectSpecialtyMode(
                                if (selectedSpecialtyMode == StudioSpecialtyMode.PROMPT_IDEA) StudioSpecialtyMode.NONE
                                else StudioSpecialtyMode.PROMPT_IDEA
                            )
                        },
                        testTag = "strip_prompt_idea"
                    )
                    CompactStripPill(
                        label = "Music Studio",
                        selected = selectedSpecialtyMode == StudioSpecialtyMode.MUSIC_STUDIO,
                        accentColor = Color(0xFFEC4899),
                        onClick = {
                            viewModel.selectSpecialtyMode(
                                if (selectedSpecialtyMode == StudioSpecialtyMode.MUSIC_STUDIO) StudioSpecialtyMode.NONE
                                else StudioSpecialtyMode.MUSIC_STUDIO
                            )
                        },
                        testTag = "strip_music_studio"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(16.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )
                    CompactStripPill(
                        label = if (teamsModeEnabled) "Teams · ${selectedTeamTopology.shortLabel}" else "Teams",
                        selected = teamsModeEnabled || teamPanelOpen,
                        accentColor = Color(0xFF8B5CF6),
                        onClick = { viewModel.setTeamPanelOpen(true) },
                        testTag = "strip_teams_button"
                    )
                    CompactStripPill(
                        label = "Browser",
                        selected = browserState.isOpen,
                        accentColor = Color(0xFF10B981),
                        onClick = { viewModel.openBrowser(browserState.currentUrl) },
                        testTag = "strip_browser_button"
                    )
                    CompactStripPill(
                        label = "Workspace",
                        selected = showWorkspaceBridgeDialog,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = { showWorkspaceBridgeDialog = true },
                        testTag = "strip_workspace_button"
                    )
                    CompactStripPill(
                        label = "Guide",
                        selected = interactiveGuideState?.isActive == true,
                        accentColor = Color(0xFF38BDF8),
                        onClick = { viewModel.startInteractiveGuide("") },
                        testTag = "strip_guide_button"
                    )
                }

                UnifiedChatboxBar(
                    inputText = inputText,
                    onInputTextChange = { inputText = it },
                    selectedTierMode = selectedTierMode,
                    onSelectTierMode = { viewModel.selectChatTierMode(it) },
                    selectedSpecialtyMode = selectedSpecialtyMode,
                    onSelectSpecialtyMode = { viewModel.selectSpecialtyMode(it) },
                    allowProChat = byokSettings.sharedAdminConfig.allowProChat,
                    allowMakeCode = byokSettings.sharedAdminConfig.allowMakeCode,
                    selectedMode = selectedMode,
                    onSelectMode = { mode ->
                        if (mode == StudioMode.VIDEO_EDITOR) {
                            val latest = (projectsState as? UiState.Success)?.data?.firstOrNull()
                            if (latest != null) {
                                viewModel.openProjectInEditor(latest)
                            } else {
                                viewModel.selectMode(StudioMode.RECAP)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Import a video link or upload a clip first to open the Video Editor.")
                                }
                            }
                        } else {
                            viewModel.selectMode(mode)
                        }
                    },
                    selectedProvider = selectedProvider,
                    selectedModelId = selectedModelId,
                    onSelectProviderAndModel = { prov, model ->
                        viewModel.selectProviderAndModel(prov, model)
                    },
                    onOpenApiKeyModal = {
                        if (isAdminUser) {
                            viewModel.refreshAdminUsers()
                            showAdminControlDialog = true
                        }
                    },
                    selectedVoice = selectedVoice,
                    onSelectVoice = { viewModel.selectVoice(it) },
                    selectedAspectRatio = selectedAspectRatio,
                    onSelectAspectRatio = { viewModel.selectAspectRatio(it) },
                    selectedMotionStyle = selectedMotionStyle,
                    onSelectMotionStyle = { viewModel.selectMotionStyle(it) },
                    selectedPdfStyle = selectedPdfStyle,
                    onSelectPdfStyle = { viewModel.selectPdfStyle(it) },
                    pendingAttachments = pendingAttachments,
                    onRemoveAttachmentAt = { viewModel.removeAttachmentAt(it) },
                    onPickPhoto = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onTakePhoto = {
                        launchWithCameraPermission()
                    },
                    onPickVideo = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onPickAudio = {
                        audioPicker.launch(arrayOf("audio/*"))
                    },
                    onPickDocument = {
                        documentPicker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                "application/zip",
                                "application/x-zip-compressed",
                                "application/vnd.android.package-archive",
                                "application/json",
                                "text/*",
                                "*/*"
                            )
                        )
                    },
                    onAttachUrl = { viewModel.attachVideoUrl(it) },
                    onVoiceDictationClick = { launchWithMicPermission("DICTATE") },
                    onLiveVoiceClick = { launchWithMicPermission("LIVE") },
                    onSendClick = {
                        val submitted = viewModel.submitInput(inputText)
                        if (submitted) {
                            inputText = ""
                        }
                    },
                    onStopClick = { viewModel.cancelActiveTask() },
                    isBusy = streamingReply != null || pipelineProgress.active || inlineMediaProgress.active || activeAgentSteps.isNotEmpty(),
                    isMicListening = isListening
                )
                    }

                    if (showSideBySideWorkspace && splitWorkspacePayload != null) {
                        LiveWorkspaceSplitPanel(
                            payload = splitWorkspacePayload,
                            isRunningAiAction = runningArtifactAiId == splitWorkspacePayload.id,
                            onClosePanel = { viewModel.closeLiveWorkspacePanel() },
                            onUpdatePayload = { updated -> viewModel.updateInteractiveArtifact(updated) },
                            onRunAiAction = { payload -> viewModel.runInteractiveArtifactAiAction(payload) },
                            onDuplicate = { payload -> viewModel.duplicateInteractiveArtifact(payload) },
                            onReset = { payload -> viewModel.resetInteractiveArtifact(payload) },
                            onCopySummary = { summary ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Firechat Live Workspace", summary))
                                scope.launch { snackbarHostState.showSnackbar("Copied Live Workspace summary") }
                            },
                            modifier = Modifier
                                .weight(0.47f)
                                .fillMaxHeight()
                                .padding(top = 8.dp, end = 10.dp, bottom = 10.dp)
                        )
                    } else if (showSideBySideOmni && activeOmniWorkspacePayload != null) {
                        Box(
                            modifier = Modifier
                                .weight(0.47f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(top = 8.dp, end = 10.dp, bottom = 10.dp)
                        ) {
                            OmniTransitionCard(
                                payload = activeOmniWorkspacePayload,
                                isBusy = activeOmniWorkspacePayload.id in busyCreativeArtifactIds,
                                statusMessage = creativeArtifactStatuses[activeOmniWorkspacePayload.id],
                                isWorkspaceMode = true,
                                onUpdatePayload = { updated -> viewModel.updateOmniTransitionPayload(updated) },
                                onRenderTransition = { payload, technique, note ->
                                    viewModel.renderNewOmniTransitionTake(payload, technique, note)
                                },
                                onExtend10s = { payload, takeIdx, note ->
                                    viewModel.extendOmniTransition10s(payload, takeIdx, note)
                                },
                                onDownloadMp4 = { take -> viewModel.downloadOmniTakeMp4(take) },
                                onCloseWorkspace = { viewModel.closeOmniWorkspace() }
                            )
                        }
                    } else if (showSideBySideArtifact && activeArtifact != null) {
                        val panelArt = activeArtifact!!
                        ArtifactSidePanel(
                            artifact = panelArt,
                            versions = artifactVersions.filter { it.id == panelArt.id },
                            isStreaming = streamingReply != null,
                            onSelectVersion = { activeArtifact = it },
                            onCreateEditedVersion = { base, newCode ->
                                applyArtifactEditedVersion(base, newCode)
                            },
                            onExportBytes = { name, mime, bytes ->
                                viewModel.exportBytesToDownloads(name, mime, bytes)
                            },
                            onClose = { activeArtifact = null },
                            modifier = Modifier
                                .weight(0.47f)
                                .fillMaxHeight()
                                .padding(top = 8.dp, end = 10.dp, bottom = 10.dp)
                        )
                    }
                }
            }
        }
        }
    }

    if (showSettingsModal && isAdminUser) {
        ByokSettingsModal(
            currentSettings = byokSettings,
            isAdminUser = isAdminUser,
            testStatusMessage = byokTestResult,
            testSucceeded = byokTestSucceeded,
            isTesting = isTestingKey,
            liveModels = liveModels,
            isFetchingModels = isFetchingModels,
            liveModelsMessage = liveModelsMessage,
            mcpTestStatus = mcpTestStatus,
            isTestingMcp = isTestingMcp,
            onTestProviderKey = { prov, key -> viewModel.testProviderKey(prov, key) },
            onFetchLiveModels = { prov, key -> viewModel.fetchLiveModelsForProvider(prov, key) },
            onSaveHubConfiguration = { prov, pools, models ->
                viewModel.saveHubConfiguration(prov, pools, models)
                viewModel.clearByokTestMessage()
                showSettingsModal = false
            },
            onImportMcpJson = { viewModel.importMcpJson(it) },
            onSaveMcpServers = { viewModel.saveMcpServerList(it) },
            onTestMcpServer = { viewModel.testMcpServer(it) },
            onDismiss = {
                viewModel.clearByokTestMessage()
                showSettingsModal = false
            }
        )
    }

    if (showCoinInfoDialog) {
        AlertDialog(
            onDismissRequest = { showCoinInfoDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioCoinBadge(coinCount = byokSettings.coinBalance)
                    Text("Studio Coin Usage")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Balance is tracked per studio action across your account:", style = MaterialTheme.typography.bodyMedium)
                    CoinActionCost.entries.forEach { cost ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cost.label, style = MaterialTheme.typography.bodySmall)
                            Text("${cost.coins}c", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCoinInfoDialog = false }) { Text("Close") }
            }
        )
    }

    renamingSession?.let { targetSession ->
        var titleDraft by remember(targetSession.id) { mutableStateOf(targetSession.title) }
        AlertDialog(
            onDismissRequest = { renamingSession = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Conversation Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameSession(targetSession.id, titleDraft)
                        renamingSession = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingSession = null }) { Text("Cancel") }
            }
        )
    }

    if (showGreetingDialog) {
        var nameInput by remember(greetingName) { mutableStateOf(greetingName) }
        AlertDialog(
            onDismissRequest = { showGreetingDialog = false },
            title = { Text("Customize Greeting Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateGreetingName(nameInput)
                        showGreetingDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGreetingDialog = false }) { Text("Cancel") }
            }
        )
    }

    activeArtifact?.let { art ->
        BoxWithConstraints {
            val showCompactArtifactDialog = maxWidth < 720.dp || liveWorkspaceOpen || activeOmniWorkspaceId != null
            if (showCompactArtifactDialog) {
                Dialog(
                    onDismissRequest = { activeArtifact = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
                            .padding(8.dp)
                    ) {
                        ArtifactSidePanel(
                            artifact = art,
                            versions = artifactVersions.filter { it.id == art.id },
                            isStreaming = streamingReply != null,
                            onSelectVersion = { activeArtifact = it },
                            onCreateEditedVersion = { base, newCode ->
                                applyArtifactEditedVersion(base, newCode)
                            },
                            onExportBytes = { name, mime, bytes ->
                                viewModel.exportBytesToDownloads(name, mime, bytes)
                            },
                            onClose = { activeArtifact = null }
                        )
                    }
                }
            }
        }
    }

    activePdfArtifact?.let { (msgId, pdfArt) ->
        PdfMultiPagePreviewModal(
            artifact = pdfArt,
            onSwitchStyle = { newStyle ->
                viewModel.recompilePdfWithStyle(msgId, pdfArt, newStyle) { updated ->
                    activePdfArtifact = msgId to updated
                }
            },
            onDownloadPdf = { file, name ->
                viewModel.downloadPdfFileToDownloads(file, name)
            },
            onSharePdf = { file ->
                if (file.exists()) {
                    val shareUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share PDF from Firechat ai"))
                }
            },
            onDismiss = { activePdfArtifact = null }
        )
    }

    activeEditableDocArtifact?.let { (msgId, docArt) ->
        DocumentDiffEditorModal(
            artifact = docArt,
            onSaveEditedContent = { updatedText ->
                viewModel.saveEditedDocumentContent(msgId, docArt, updatedText) { updated ->
                    activeEditableDocArtifact = msgId to updated
                }
            },
            onDownloadDocument = { title, ext, content ->
                viewModel.exportRawTextDocumentToDownloads(title, ext, content)
            },
            onCompilePdf = { title, content, style ->
                viewModel.compileDocumentTextToPdf(title, content, style)
            },
            onDismiss = { activeEditableDocArtifact = null }
        )
    }

    if (showPreferencesDialog) {
        PersonalPreferencesDialog(
            currentPreferences = profile?.personalPreferences.orEmpty(),
            onSave = { updated ->
                viewModel.updatePersonalPreferences(updated)
                showPreferencesDialog = false
            },
            onDismiss = { showPreferencesDialog = false }
        )
    }

    if (showArchitectureDialog) {
        SystemArchitectureScreen(
            byokSettings = byokSettings,
            onDismiss = { showArchitectureDialog = false }
        )
    }

    if (showVoiceStudioSheet) {
        VoiceStudioModalSheet(
            settings = voiceStudioSettings,
            onUpdateSettings = { transform -> viewModel.updateVoiceStudioSettings(transform) },
            onPickReferenceSample = { voiceReferencePicker.launch(arrayOf("audio/*", "video/*")) },
            onSaveRecordedSample = { wavFile -> viewModel.saveRecordedVoiceSample(wavFile) },
            onRecordingError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onGenerateAudioInChat = { text -> viewModel.generateVoiceStudioClipInChat(text) },
            onDismiss = { showVoiceStudioSheet = false }
        )
    }

    if (showAutoTasksSheet) {
        ScheduledAutoTasksSheet(
            tasks = scheduledAutoTasks,
            onCreateTask = { title, prompt, cadence ->
                viewModel.createOrSaveAutoTask(title, prompt, cadence)
            },
            onCreateRoutine = { title, prompt, cadence, requiresApproval, autoCountdownSec ->
                viewModel.createRoutine(title, prompt, cadence, requiresApproval, autoCountdownSec)
            },
            onToggleTask = { id, enabled -> viewModel.toggleScheduledAutoTask(id, enabled) },
            onRunTaskNow = { task -> viewModel.runScheduledAutoTaskNow(task) },
            onRunRoutineWithVars = { task, values -> viewModel.runRoutineWithVariables(task, values) },
            onDeleteTask = { id -> viewModel.deleteScheduledAutoTask(id) },
            onDismiss = { showAutoTasksSheet = false }
        )
    }

    if (teamPanelOpen) {
        ModalBottomSheet(onDismissRequest = { viewModel.setTeamPanelOpen(false) }) {
            TeamPanelContent(
                selectedTopology = selectedTeamTopology,
                teamsModeEnabled = teamsModeEnabled,
                teamRun = activeTeamRun,
                onToggleTeamsMode = { viewModel.toggleTeamsMode(it) },
                onSelectTopology = { viewModel.selectTeamTopology(it) },
                onClose = { viewModel.setTeamPanelOpen(false) }
            )
        }
    }

    if (showWorkspaceBridgeDialog) {
        WorkspaceBridgeDialog(
            workspaceConfig = workspaceConfig,
            availableFolders = availableWorkspaceFolders,
            onSwitchFolder = { folder -> viewModel.switchWorkspaceFolderDirectly(folder) },
            onSaveBridgeConfig = { hostPort, code, bridge, tailscale, ssh ->
                viewModel.pairAndSaveAdbWorkspace(hostPort, code, bridge, tailscale, ssh)
            },
            onProbeBridgeHealth = { url, cb ->
                viewModel.probeWorkspaceBridge(url, cb)
            },
            onOpenFullWorkspaceInChat = { viewModel.openWorkspaceBrowserInChat() },
            onDismiss = { showWorkspaceBridgeDialog = false }
        )
    }

    if (browserState.isOpen) {
        Dialog(
            onDismissRequest = { viewModel.closeBrowser() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            EmbeddedBrowserPanel(
                state = browserState,
                onUpdateState = { viewModel.updateBrowserState(it) },
                onClose = { viewModel.closeBrowser() },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showCompactLiveWorkspace) {
        val compactPayload = activeLiveWorkspace
        if (compactPayload != null) {
            InteractiveWorkspaceFullDialog(
                payload = compactPayload,
                isRunningAiAction = runningArtifactAiId == compactPayload.id,
                onDismiss = { showCompactLiveWorkspace = false },
                onUpdatePayload = { updated -> viewModel.updateInteractiveArtifact(updated) },
                onRunAiAction = { payload -> viewModel.runInteractiveArtifactAiAction(payload) },
                onDuplicate = { payload -> viewModel.duplicateInteractiveArtifact(payload) },
                onReset = { payload -> viewModel.resetInteractiveArtifact(payload) },
                onCopySummary = { summary ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Firechat Live Workspace", summary))
                    scope.launch { snackbarHostState.showSnackbar("Copied Live Workspace summary") }
                }
            )
        } else {
            showCompactLiveWorkspace = false
        }
    }

    val compactOmniPayload = activeOmniWorkspaceId?.let { omniTransitionPayloadsMap[it] }
    if (compactOmniPayload != null) {
        BoxWithConstraints {
            val needsCompactDialog = maxWidth < 720.dp
            if (needsCompactDialog) {
                Dialog(
                    onDismissRequest = { viewModel.closeOmniWorkspace() },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            OmniTransitionCard(
                                payload = compactOmniPayload,
                                isBusy = compactOmniPayload.id in busyCreativeArtifactIds,
                                statusMessage = creativeArtifactStatuses[compactOmniPayload.id],
                                isWorkspaceMode = true,
                                onUpdatePayload = { updated -> viewModel.updateOmniTransitionPayload(updated) },
                                onRenderTransition = { payload, technique, note ->
                                    viewModel.renderNewOmniTransitionTake(payload, technique, note)
                                },
                                onExtend10s = { payload, takeIdx, note ->
                                    viewModel.extendOmniTransition10s(payload, takeIdx, note)
                                },
                                onDownloadMp4 = { take -> viewModel.downloadOmniTakeMp4(take) },
                                onCloseWorkspace = { viewModel.closeOmniWorkspace() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (liveVoiceOpen) {
        LiveVoiceOverlay(
            isListening = isListening,
            isSpeaking = isSpeaking || isLiveVoiceSpeaking,
            isTaskRunning = isAgentTaskRunning,
            isMuted = liveVoiceMuted,
            isSpeakerOn = liveVoiceSpeakerOn,
            activeExecutionTier = selectedTierMode,
            rmsLevel = rmsLevel,
            partialTranscript = partialTranscript,
            streamingReply = streamingReply,
            lastReplyText = liveVoiceLastReply,
            voiceLanguageCode = voiceLanguageCode,
            voiceError = liveVoiceError ?: voiceError,
            onSelectLanguage = { viewModel.setVoiceLanguage(it) },
            onSelectExecutionTier = { viewModel.selectChatTierMode(it) },
            onToggleMute = { viewModel.toggleLiveVoiceMute() },
            onToggleSpeaker = { viewModel.toggleLiveVoiceSpeaker() },
            onStartListening = { viewModel.startVoiceTurn() },
            onStopListening = { viewModel.voiceController.stopListening() },
            onInterruptAndSteer = { viewModel.interruptVoiceOrTaskAndListen() },
            onRetryLastTurn = { viewModel.retryLiveVoice() },
            onClose = { viewModel.setLiveVoiceOpen(false) }
        )
    }
    if (showRecapTransformDialog) {
        AlertDialog(
            onDismissRequest = { showRecapTransformDialog = false },
            title = { Text("Recap Transform & Copyright Shield") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Configure transformation options for /recapvideo exports. Visual & audio transforms help reduce automated fingerprint similarity, though they cannot guarantee 100% copyright immunity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Burmese Dubbing (Firechat ai)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = recapTransformConfig.enableBurmeseDubbing,
                            onCheckedChange = { checked ->
                                viewModel.updateRecapTransformConfig { it.copy(enableBurmeseDubbing = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Burmese Subtitles (.srt + Burn)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = recapTransformConfig.enableBurmeseSubtitles,
                            onCheckedChange = { checked ->
                                viewModel.updateRecapTransformConfig { it.copy(enableBurmeseSubtitles = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Watermark Blur Cover Box", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = recapTransformConfig.enableWatermarkBlurBox,
                            onCheckedChange = { checked ->
                                viewModel.updateRecapTransformConfig { it.copy(enableWatermarkBlurBox = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Moving Anti-Copy Watermark", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = recapTransformConfig.enableMovingAntiCopyWatermark,
                            onCheckedChange = { checked ->
                                viewModel.updateRecapTransformConfig { it.copy(enableMovingAntiCopyWatermark = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Micro-Crop & LUT Transform", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = recapTransformConfig.antiCopyrightTransformEnabled,
                            onCheckedChange = { checked ->
                                viewModel.updateRecapTransformConfig { it.copy(antiCopyrightTransformEnabled = checked) }
                            }
                        )
                    }
                    if (recapTransformConfig.enableMovingAntiCopyWatermark) {
                        OutlinedTextField(
                            value = recapTransformConfig.watermarkText,
                            onValueChange = { txt ->
                                viewModel.updateRecapTransformConfig { it.copy(watermarkText = txt.take(40)) }
                            },
                            label = { Text("Watermark Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("Pacing Speed", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1.0f, 1.1f, 1.15f, 1.25f).forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(recapTransformConfig.pacingSpeedMultiplier - spd) < 0.02f,
                                onClick = {
                                    viewModel.updateRecapTransformConfig { it.copy(pacingSpeedMultiplier = spd) }
                                },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                    Text("Color Grade", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoColorGrade.entries.forEach { grade ->
                            FilterChip(
                                selected = recapTransformConfig.colorGrade == grade,
                                onClick = {
                                    viewModel.updateRecapTransformConfig { it.copy(colorGrade = grade) }
                                },
                                label = { Text(grade.label) }
                            )
                        }
                    }
                    Text("Aspect Ratio & Resolution", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("" to "Auto", "9:16" to "9:16", "16:9" to "16:9", "1:1" to "1:1").forEach { (ratioVal, ratioLabel) ->
                            FilterChip(
                                selected = recapTransformConfig.aspectRatioOverride == ratioVal,
                                onClick = {
                                    viewModel.updateRecapTransformConfig { it.copy(aspectRatioOverride = ratioVal) }
                                },
                                label = { Text(ratioLabel) }
                            )
                        }
                        listOf("1080p", "4K").forEach { resOpt ->
                            FilterChip(
                                selected = recapTransformConfig.resolution == resOpt,
                                onClick = {
                                    viewModel.updateRecapTransformConfig { it.copy(resolution = resOpt) }
                                },
                                label = { Text(resOpt) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecapTransformDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
    if (showOpenLinkDialog) {
        var linkInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpenLinkDialog = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6), Color(0xFF60A5FA))
                                ),
                                RoundedCornerShape(999.dp)
                            )
                    )
                    Text("Open Shared Message Link")
                }
            },
            text = {
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    label = { Text("Paste firechat.ai/m/... link or share ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = linkInput.trim()
                        if (trimmed.isNotBlank()) {
                            viewModel.openSharedMessageLink(trimmed)
                            showOpenLinkDialog = false
                        }
                    }
                ) { Text("Open Link") }
            },
            dismissButton = {
                TextButton(onClick = { showOpenLinkDialog = false }) { Text("Close") }
            }
        )
    }

    viewedSharedLink?.let { sharedLink ->
        SharedMessageLinkViewerDialog(
            sharedLink = sharedLink,
            onCopyLink = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Firechat Message Link", sharedLink.shareUrl))
                scope.launch { snackbarHostState.showSnackbar("Copied link: ${sharedLink.shareUrl}") }
            },
            onContinueInChat = {
                val promptSeed = if (sharedLink.promptText.isNotBlank()) {
                    "Following up on this shared reply:\n\"${sharedLink.promptText}\"\n\n"
                } else {
                    "Following up on shared message (${sharedLink.shareId}):\n"
                }
                inputText = promptSeed
                viewModel.dismissViewedSharedLink()
            },
            onDismiss = { viewModel.dismissViewedSharedLink() }
        )
    }
}

@Composable
private fun EditorialMessageItem(
    message: ChatMessage,
    isProChat: Boolean,
    isCopied: Boolean,
    showApiKeyAction: Boolean = false,
    onOpenSplitWorkspace: (InteractiveArtifactPayload) -> Unit = {},
    originalImagePath: String?,
    workspaceConfig: WorkspaceConfig,
    availableWorkspaceFolders: List<String>,
    workspaceUploadProgress: Float?,
    onCopyMessage: (String) -> Unit,
    onEditUserMessage: (String) -> Unit,
    onRegenerateMessage: () -> Unit,
    onReadAloudMessage: () -> Unit,
    onExportMessage: (ChatMessage) -> Unit,
    onOpenArtifact: (ArtifactPayload) -> Unit,
    onOpenPdfArtifact: (MessageArtifactInfo) -> Unit,
    onApplyPdfLayout: (MessageArtifactInfo, StructuredPdfDocument, Boolean) -> Unit,
    onUseWebImageInChat: (WebImageResult) -> Unit,
    onOpenDocArtifact: (MessageArtifactInfo) -> Unit,
    onDownloadArtifact: (MessageArtifactInfo) -> Unit,
    onTweakVideoSpec: (MessageArtifactInfo, VideoEditSpec) -> Unit,
    onOpenProjectInEditor: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
    onEditAgain: (String) -> Unit,
    onAnimateImage: (String) -> Unit,
    onSelectFollowUp: (String) -> Unit,
    onAllowPhonePermission: (MessageArtifactInfo) -> Unit,
    onDenyPhonePermission: (MessageArtifactInfo) -> Unit,
    onPairAdbWorkspace: (String, String, String, String, String) -> Unit,
    onOpenWorkspaceFromAdb: () -> Unit,
    onApproveCommand: (MessageArtifactInfo) -> Unit,
    onChangeAndApproveCommand: (MessageArtifactInfo, String, String) -> Unit = { art, _, _ -> onApproveCommand(art) },
    onRejectCommand: (MessageArtifactInfo) -> Unit,
    onSwitchWorkspaceFolder: (MessageArtifactInfo, String) -> Unit,
    onNavigateWorkspacePath: (MessageArtifactInfo, String) -> Unit,
    onInspectWorkspaceEntry: (WorkspaceFileEntry, String) -> Unit,
    onUploadToWorkspace: (MessageArtifactInfo) -> Unit,
    onSaveWorkspaceUrls: (MessageArtifactInfo, String, String) -> Unit,
    onRetryInlineError: (MessageArtifactInfo) -> Unit,
    onOpenApiKeySettings: () -> Unit,
    onShareFile: (String) -> Unit,
    codeExecutionResults: Map<String, CodeExecutionResult> = emptyMap(),
    runningCodeBlockKeys: Set<String> = emptySet(),
    highlightedCitationIndex: Int? = null,
    onRunCodeBlock: (String, String, String) -> Unit = { _, _, _ -> },
    onCitationClick: (Int) -> Unit = {},
    interactiveArtifactsMap: Map<String, InteractiveArtifactPayload>,
    runningArtifactAiId: String?,
    acetatePayloadsMap: Map<String, AcetateLightTablePayload> = emptyMap(),
    stickerPressPayloadsMap: Map<String, StickerPressPayload> = emptyMap(),
    omniTransitionPayloadsMap: Map<String, OmniTransitionPayload> = emptyMap(),
    busyCreativeArtifactIds: Set<String> = emptySet(),
    creativeArtifactStatuses: Map<String, String> = emptyMap(),
    onUpdateAcetate: (AcetateLightTablePayload) -> Unit = {},
    onApplyAcetateBackground: (AcetateLightTablePayload, String, Boolean, String) -> Unit = { _, _, _, _ -> },
    onDownloadAcetateLayerPng: (AcetateLayerItem) -> Unit = {},
    onDownloadAcetateZip: (AcetateLightTablePayload) -> Unit = {},
    onAddSticker: (StickerPressPayload, String) -> Unit = { _, _ -> },
    onRemoveSticker: (StickerPressPayload, String) -> Unit = { _, _ -> },
    onDownloadStickerPng: (StickerItem, Boolean) -> Unit = { _, _ -> },
    onDownloadStickerSheetPng: (StickerPressPayload, Boolean) -> Unit = { _, _ -> },
    onDownloadStickerZip: (StickerPressPayload) -> Unit = {},
    onUpdateOmniTransition: (OmniTransitionPayload) -> Unit = {},
    onRenderOmniTransition: (OmniTransitionPayload, OmniTransitionTechnique, String) -> Unit = { _, _, _ -> },
    onExtendOmni10s: (OmniTransitionPayload, Int, String) -> Unit = { _, _, _ -> },
    onDownloadOmniMp4: (OmniTransitionTake) -> Unit = {},
    onExpandOmniWorkspace: (String) -> Unit = {},
    onUpdateInteractiveArtifact: (InteractiveArtifactPayload) -> Unit,
    onRunInteractiveArtifactAi: (InteractiveArtifactPayload) -> Unit,
    onDuplicateInteractiveArtifact: (InteractiveArtifactPayload) -> Unit,
    onResetInteractiveArtifact: (InteractiveArtifactPayload) -> Unit,
    onCopyShareLink: (ChatMessage) -> Unit = {},
    onSaveAsRoutine: (ChatMessage) -> Unit = {},
    onOpenTeamPanel: () -> Unit = {}
) {
    if (message.role == "USER") {
        val parsedUserArtifact = remember(message.artifactJson) {
            message.artifactJson?.let { raw ->
                runCatching { screenArtifactJson.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull()
            }
        }
        val userImagePaths = remember(message.id, parsedUserArtifact, message.localMediaPath, message.attachmentType) {
            val fromArtifact = parsedUserArtifact?.attachedMediaPaths.orEmpty()
            val combined = if (fromArtifact.isNotEmpty()) {
                fromArtifact
            } else if (message.attachmentType == "IMAGE" && !message.localMediaPath.isNullOrBlank()) {
                listOf(message.localMediaPath)
            } else {
                emptyList()
            }
            combined.filter { path ->
                val ext = File(path).extension.lowercase()
                ext in setOf("png", "jpg", "jpeg", "webp") && File(path).exists()
            }
        }

        val userVideoPaths = remember(message.id, parsedUserArtifact, message.localMediaPath, message.attachmentType) {
            val fromArtifact = parsedUserArtifact?.attachedMediaPaths.orEmpty()
            val combined = if (fromArtifact.isNotEmpty()) {
                fromArtifact
            } else if (message.attachmentType == "VIDEO" && !message.localMediaPath.isNullOrBlank()) {
                listOf(message.localMediaPath)
            } else {
                emptyList()
            }
            combined.filter { path ->
                val ext = File(path).extension.lowercase()
                (ext in setOf("mp4", "mov", "mkv", "webm") || message.attachmentType == "VIDEO") && File(path).exists()
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StarburstFlameEmblem(
                        size = 16.dp,
                        animateSpin = false,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (userImagePaths.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val thumbSize = if (userImagePaths.size == 1) 128.dp else 76.dp
                                userImagePaths.forEachIndexed { idx, imgPath ->
                                    val thumbBmp = remember(imgPath) {
                                        ImageMemoryHelper.decodeSampledBitmap(imgPath, 480)
                                    }
                                    if (thumbBmp != null) {
                                        Image(
                                            bitmap = thumbBmp.asImageBitmap(),
                                            contentDescription = "Attached photo ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(thumbSize)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        } else if (userVideoPaths.isNotEmpty()) {
                            userVideoPaths.forEach { vidPath ->
                                UserInlineVideoPlayerCard(
                                    videoPath = vidPath,
                                    label = message.attachmentLabel ?: File(vidPath).name
                                )
                            }
                        } else if (message.attachmentType == "VIDEO") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MovieCreation,
                                        contentDescription = "Attached video",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = message.attachmentLabel ?: "Attached Video",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (message.attachmentType != "NONE" && !message.attachmentLabel.isNullOrBlank()) {
                            Text(
                                text = "[${message.attachmentType}] ${message.attachmentLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge.withMyanmarSupport(message.text),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onCopyMessage(message.text) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (isCopied) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isCopied) "Copied ✓" else "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCopied) EmeraldSuccess else MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(
                    onClick = { onEditUserMessage(message.text) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit & Resend", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    } else {
        val parsedSteps = remember(message.stepsJson) {
            message.stepsJson?.let { raw ->
                runCatching { screenArtifactJson.decodeFromString<List<AgentStepItem>>(raw) }.getOrNull()
            }.orEmpty()
        }
        val parsedArtifact = remember(message.artifactJson) {
            message.artifactJson?.let { raw ->
                runCatching { screenArtifactJson.decodeFromString<MessageArtifactInfo>(raw) }.getOrNull()
            }
        }
        val isErrorCard = parsedArtifact?.type == MessageArtifactType.ERROR || message.attachmentType == "ERROR"

        // Claude-inspired NO-BACKGROUND clean editorial reply; header ALWAYS reads ONLY "Firechat Ai"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StarburstFlameEmblem(size = 18.dp, animateSpin = false)
                Text(
                    text = "Firechat Ai",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = EditorialSerifFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (parsedSteps.isNotEmpty()) {
                AgentStepTimelineCard(
                    steps = parsedSteps,
                    initiallyExpanded = true
                )
            }

            if (!isErrorCard && message.text.isNotBlank()) {
                ClaudeEditorialContent(
                    rawText = message.text,
                    isStreaming = false,
                    isProChat = isProChat,
                    codeExecutionResults = codeExecutionResults,
                    runningCodeBlockKeys = runningCodeBlockKeys,
                    onRunCodeBlock = onRunCodeBlock,
                    onCitationClick = onCitationClick,
                    onOpenArtifact = onOpenArtifact
                )
            }

            // Clean Editorial Image Result (no bulky video-style header/divider wrapper)
            if (message.attachmentType == "IMAGE" && !message.localMediaPath.isNullOrBlank()) {
                var showBeforeOriginal by remember(message.localMediaPath) { mutableStateOf(false) }
                val hasOriginal = !originalImagePath.isNullOrBlank() && File(originalImagePath).exists()
                val displayedPath = if (showBeforeOriginal && hasOriginal) originalImagePath!! else message.localMediaPath
                val isTransparentPreview = parsedArtifact?.isTransparentPng == true && !showBeforeOriginal

                val bmp = remember(displayedPath) {
                    ImageMemoryHelper.decodeSampledBitmap(displayedPath, 1024)
                }
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inline_generated_image_card"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp, max = 330.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable {
                                    if (hasOriginal) showBeforeOriginal = !showBeforeOriginal
                                }
                        ) {
                            if (isTransparentPreview) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val tile = 14.dp.toPx()
                                    val cols = (size.width / tile).toInt() + 1
                                    val rows = (size.height / tile).toInt() + 1
                                    val light = Color(0xFF3E3D3A)
                                    val dark = Color(0xFF282725)
                                    for (r in 0 until rows) {
                                        for (c in 0 until cols) {
                                            drawRect(
                                                color = if ((r + c) % 2 == 0) light else dark,
                                                topLeft = Offset(c * tile, r * tile),
                                                size = Size(tile, tile)
                                            )
                                        }
                                    }
                                }
                            }
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "AI Generated or Edited Photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = if (isTransparentPreview) ContentScale.Fit else ContentScale.Crop
                            )
                            if (hasOriginal) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (showBeforeOriginal) "BEFORE" else "AFTER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDownloadImage(message.localMediaPath) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (parsedArtifact?.isTransparentPng == true) "Download PNG" else "Download HD",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            OutlinedButton(
                                onClick = { onEditAgain(message.localMediaPath) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onAnimateImage(message.localMediaPath) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("To Video", style = MaterialTheme.typography.labelMedium)
                            }
                            if (hasOriginal) {
                                OutlinedButton(
                                    onClick = { showBeforeOriginal = !showBeforeOriginal },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Compare, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (showBeforeOriginal) "After" else "Before/After",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Rich Inline Artifacts (Playable Video SPEC, Touch-Drag PDF, Web Gallery & Links, Editable Doc, Skill, Pro Diagnostic)
            when (parsedArtifact?.type) {
                MessageArtifactType.VIDEO -> {
                    InlineVideoArtifactCard(
                        artifact = parsedArtifact,
                        onApplyUpdatedSpec = { nextSpec -> onTweakVideoSpec(parsedArtifact, nextSpec) },
                        onDownloadVideo = { path -> onDownloadArtifact(parsedArtifact.copy(filePath = path)) },
                        onOpenFullEditor = { projId -> onOpenProjectInEditor(projId) }
                    )
                }
                MessageArtifactType.PDF -> {
                    InlineInteractivePdfCard(
                        artifact = parsedArtifact,
                        onOpenFullModal = { onOpenPdfArtifact(parsedArtifact) },
                        onDownloadCurrent = { onDownloadArtifact(parsedArtifact) },
                        onApplyUpdatedDocument = { updatedDoc, downloadAfter ->
                            onApplyPdfLayout(parsedArtifact, updatedDoc, downloadAfter)
                        },
                        onOpenDiffEditor = if (!parsedArtifact.editableContent.isNullOrBlank()) {
                            { onOpenDocArtifact(parsedArtifact) }
                        } else null
                    )
                }
                MessageArtifactType.WEB_BUNDLE -> {
                    if (parsedArtifact.webImages.isNotEmpty() || parsedArtifact.webLinks.isNotEmpty()) {
                        InlineWebGalleryAndLinksCard(
                            artifact = parsedArtifact,
                            onUseImageInChat = onUseWebImageInChat,
                            highlightedCitationIndex = highlightedCitationIndex
                        )
                    }
                }
                MessageArtifactType.PRO_DIAGNOSTIC -> {
                    InlineProDiagnosticCard(
                        diagnosticJson = parsedArtifact.diagnosticJson,
                        onSelectFollowUp = onSelectFollowUp
                    )
                }
                MessageArtifactType.EDITABLE_DOC,
                MessageArtifactType.SKILL -> {
                    DownloadableArtifactCard(
                        artifact = parsedArtifact,
                        onOpen = { onOpenDocArtifact(parsedArtifact) },
                        onDownload = { onDownloadArtifact(parsedArtifact) }
                    )
                }
                MessageArtifactType.PHONE_PERMISSION -> {
                    InlinePhonePermissionCard(
                        permissionJson = parsedArtifact.permissionJson,
                        onAllow = { onAllowPhonePermission(parsedArtifact) },
                        onDeny = { onDenyPhonePermission(parsedArtifact) }
                    )
                }
                MessageArtifactType.ADB_WORKSPACE -> {
                    InlineAdbSetupCard(
                        workspaceConfig = workspaceConfig,
                        onPairAndSave = onPairAdbWorkspace,
                        onOpenWorkspace = onOpenWorkspaceFromAdb
                    )
                }
                MessageArtifactType.COMMAND_APPROVAL -> {
                    InlineCommandApprovalCard(
                        commandApprovalJson = parsedArtifact.commandApprovalJson,
                        onApprove = { onApproveCommand(parsedArtifact) },
                        onChangeAndApprove = { editedCmd, editedTarget ->
                            onChangeAndApproveCommand(parsedArtifact, editedCmd, editedTarget)
                        },
                        onReject = { onRejectCommand(parsedArtifact) }
                    )
                }
                MessageArtifactType.TEAM_RUN -> {
                    MultiAgentTeamCard(
                        teamRunJson = parsedArtifact.teamRunJson,
                        onOpenTeamPanel = onOpenTeamPanel
                    )
                }
                MessageArtifactType.WORKSPACE_BROWSER -> {
                    InlineLinuxWorkspaceCard(
                        workspaceJson = parsedArtifact.workspaceJson,
                        workspaceConfig = workspaceConfig,
                        availableFolders = availableWorkspaceFolders,
                        uploadProgress = workspaceUploadProgress,
                        onSwitchFolder = { newFolder -> onSwitchWorkspaceFolder(parsedArtifact, newFolder) },
                        onNavigatePath = { nextPath -> onNavigateWorkspacePath(parsedArtifact, nextPath) },
                        onInspectEntry = { entry ->
                            onInspectWorkspaceEntry(entry, workspaceConfig.projectFolder)
                        },
                        onUploadFile = { onUploadToWorkspace(parsedArtifact) },
                        onRefresh = { onNavigateWorkspacePath(parsedArtifact, "/") },
                        onSaveConnectionUrls = { tsUrl, brUrl -> onSaveWorkspaceUrls(parsedArtifact, tsUrl, brUrl) }
                    )
                }
                MessageArtifactType.ANIMATED_REEL -> {
                    InlineAnimatedReelCard(
                        artifact = parsedArtifact,
                        onOpenFullscreen = onOpenArtifact,
                        onDownloadHtml = onDownloadArtifact
                    )
                }
                MessageArtifactType.INTERACTIVE_WORKSPACE -> {
                    val decodedPayload = remember(parsedArtifact.interactiveArtifactJson) {
                        parsedArtifact.interactiveArtifactJson?.let { raw ->
                            runCatching { screenArtifactJson.decodeFromString<InteractiveArtifactPayload>(raw) }.getOrNull()
                        }
                    }
                    val livePayload = decodedPayload?.let { interactiveArtifactsMap[it.id] ?: it }
                    if (livePayload != null) {
                        InlineInteractiveWorkspaceCard(
                            payload = livePayload,
                            isRunningAiAction = runningArtifactAiId == livePayload.id,
                            onUpdatePayload = onUpdateInteractiveArtifact,
                            onRunAiAction = onRunInteractiveArtifactAi,
                            onDuplicate = onDuplicateInteractiveArtifact,
                            onReset = onResetInteractiveArtifact,
                            onCopySummary = onCopyMessage,
                            onOpenSplitWorkspace = { onOpenSplitWorkspace(livePayload) }
                        )
                    }
                }
                MessageArtifactType.ACETATE_LIGHT_TABLE -> {
                    val decodedPayload = remember(parsedArtifact.acetateJson) {
                        parsedArtifact.acetateJson?.let { raw ->
                            runCatching { screenArtifactJson.decodeFromString<AcetateLightTablePayload>(raw) }.getOrNull()
                        }
                    }
                    val livePayload = decodedPayload?.let { acetatePayloadsMap[it.id] ?: it }
                    if (livePayload != null) {
                        AcetateLightTableCard(
                            payload = livePayload,
                            isUpdatingBackground = livePayload.id in busyCreativeArtifactIds,
                            statusMessage = creativeArtifactStatuses[livePayload.id],
                            onUpdatePayload = onUpdateAcetate,
                            onDownloadLayerPng = onDownloadAcetateLayerPng,
                            onDownloadZip = onDownloadAcetateZip,
                            onApplyBackground = onApplyAcetateBackground
                        )
                    }
                }
                MessageArtifactType.STICKER_PRESS -> {
                    val decodedPayload = remember(parsedArtifact.stickerPressJson) {
                        parsedArtifact.stickerPressJson?.let { raw ->
                            runCatching { screenArtifactJson.decodeFromString<StickerPressPayload>(raw) }.getOrNull()
                        }
                    }
                    val livePayload = decodedPayload?.let { stickerPressPayloadsMap[it.id] ?: it }
                    if (livePayload != null) {
                        StickerPressCard(
                            payload = livePayload,
                            isBusy = livePayload.id in busyCreativeArtifactIds,
                            statusMessage = creativeArtifactStatuses[livePayload.id],
                            onAddSticker = onAddSticker,
                            onRemoveSticker = onRemoveSticker,
                            onDownloadStickerPng = onDownloadStickerPng,
                            onDownloadSheetPng = onDownloadStickerSheetPng,
                            onDownloadAllZip = onDownloadStickerZip
                        )
                    }
                }
                MessageArtifactType.OMNI_TRANSITION -> {
                    val decodedPayload = remember(parsedArtifact.omniTransitionJson) {
                        parsedArtifact.omniTransitionJson?.let { raw ->
                            runCatching { screenArtifactJson.decodeFromString<OmniTransitionPayload>(raw) }.getOrNull()
                        }
                    }
                    val livePayload = decodedPayload?.let { omniTransitionPayloadsMap[it.id] ?: it }
                    if (livePayload != null) {
                        OmniTransitionCard(
                            payload = livePayload,
                            isBusy = livePayload.id in busyCreativeArtifactIds,
                            statusMessage = creativeArtifactStatuses[livePayload.id],
                            isWorkspaceMode = false,
                            onUpdatePayload = onUpdateOmniTransition,
                            onRenderTransition = onRenderOmniTransition,
                            onExtend10s = onExtendOmni10s,
                            onDownloadMp4 = onDownloadOmniMp4,
                            onExpandToWorkspace = onExpandOmniWorkspace
                        )
                    }
                }
                MessageArtifactType.ERROR -> {
                    InlineErrorMessageCard(
                        errorJson = parsedArtifact.errorJson,
                        fallbackText = message.text,
                        showApiKeyAction = showApiKeyAction,
                        onRetry = { onRetryInlineError(parsedArtifact) },
                        onOpenApiKeySettings = onOpenApiKeySettings
                    )
                }
                null -> {
                    if (isErrorCard) {
                        InlineErrorMessageCard(
                            errorJson = null,
                            fallbackText = message.text,
                            showApiKeyAction = showApiKeyAction,
                            onRetry = {
                                onRetryInlineError(
                                    MessageArtifactInfo(
                                        type = MessageArtifactType.ERROR,
                                        title = "Request Issue"
                                    )
                                )
                            },
                            onOpenApiKeySettings = onOpenApiKeySettings
                        )
                    } else if (message.attachmentType == "AUDIO" && !message.localMediaPath.isNullOrBlank() && File(message.localMediaPath).exists()) {
                        InlineAudioPlayerCard(
                            audioPath = message.localMediaPath,
                            label = "Firechat ai",
                            onShare = { onShareFile(message.localMediaPath) },
                            onDownload = {
                                onDownloadArtifact(
                                    MessageArtifactInfo(
                                        type = MessageArtifactType.EDITABLE_DOC,
                                        title = "Firechat_ai_Audio",
                                        filePath = message.localMediaPath,
                                        fileExtension = File(message.localMediaPath).extension.ifBlank { "mp3" }
                                    )
                                )
                            }
                        )
                    } else if (message.attachmentType == "VIDEO" && !message.localMediaPath.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Studio Video Ready", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = File(message.localMediaPath).name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onShareFile(message.localMediaPath) }) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share MP4")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (parsedArtifact != null && parsedArtifact.linkedItems.isNotEmpty()) {
                InlineLinkedItemsStrip(
                    items = parsedArtifact.linkedItems,
                    onSelectAction = onSelectFollowUp
                )
            }

            if (parsedArtifact != null &&
                parsedArtifact.type != MessageArtifactType.PRO_DIAGNOSTIC &&
                parsedArtifact.type != MessageArtifactType.ERROR &&
                parsedArtifact.followUpSuggestions.isNotEmpty()
            ) {
                FollowUpSuggestionPillsRow(
                    suggestions = parsedArtifact.followUpSuggestions,
                    onSelectFollowUp = onSelectFollowUp
                )
            }

            if (!isErrorCard) {
                // AI Message Quick Action Row: Copy, Regenerate, Read Aloud, Export + subtle Firechat emblem
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { onCopyMessage(message.text) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (isCopied) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isCopied) "Copied ✓" else "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCopied) EmeraldSuccess else MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(
                            onClick = onRegenerateMessage,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = onReadAloudMessage,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Read Aloud", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { onExportMessage(message) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { onCopyShareLink(message) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = Color(0xFF3B82F6),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Link",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF3B82F6)
                            )
                        }
                        TextButton(
                            onClick = { onSaveAsRoutine(message) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("save_as_routine_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save as Routine", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    StarburstFlameEmblem(
                        size = 13.dp,
                        animateSpin = false,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineAudioPlayerCard(
    audioPath: String,
    label: String,
    onShare: () -> Unit,
    onDownload: () -> Unit
) {
    var isPlaying by remember(audioPath) { mutableStateOf(false) }
    var currentPosMs by remember(audioPath) { mutableIntStateOf(0) }
    var durationMs by remember(audioPath) { mutableIntStateOf(0) }
    val mediaPlayer = remember(audioPath) {
        runCatching {
            MediaPlayer().apply {
                setDataSource(audioPath)
                prepare()
                setOnCompletionListener {
                    isPlaying = false
                    currentPosMs = 0
                }
            }
        }.getOrNull()
    }

    LaunchedEffect(mediaPlayer) {
        durationMs = runCatching { mediaPlayer?.duration ?: 0 }.getOrDefault(0).coerceAtLeast(0)
    }

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isPlaying && mediaPlayer != null) {
            currentPosMs = runCatching { mediaPlayer.currentPosition }.getOrDefault(currentPosMs)
            durationMs = runCatching { mediaPlayer.duration }.getOrDefault(durationMs).coerceAtLeast(1)
            delay(200)
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose {
            runCatching {
                if (mediaPlayer?.isPlaying == true) mediaPlayer.stop()
                mediaPlayer?.release()
            }
        }
    }

    fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inline_audio_player_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label.ifBlank { "Firechat ai" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (durationMs > 0) "Voice Audio · ${formatMs(durationMs)}" else "Voice Audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        mediaPlayer?.let { mp ->
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                mp.start()
                                isPlaying = true
                            }
                        }
                    },
                    enabled = mediaPlayer != null,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isPlaying) "Pause" else "Play")
                }
            }

            if (durationMs > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Slider(
                        value = currentPosMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                        onValueChange = { target ->
                            val targetMs = target.toInt()
                            currentPosMs = targetMs
                            runCatching { mediaPlayer?.seekTo(targetMs) }
                        },
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_player_seek_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatMs(currentPosMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatMs(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDownload,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("audio_player_download_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Audio")
                }
                OutlinedButton(
                    onClick = onShare,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("audio_player_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Audio")
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun UserInlineVideoPlayerCard(
    videoPath: String,
    label: String
) {
    val context = LocalContext.current
    val videoFile = remember(videoPath) { File(videoPath) }
    val exoPlayer = remember(videoPath) {
        if (videoFile.exists()) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = false
            }
        } else null
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer?.release()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_inline_video_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (exoPlayer != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { pv ->
                        if (pv.player !== exoPlayer) {
                            pv.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedMessageLinkViewerDialog(
    sharedLink: SharedMessageLink,
    onCopyLink: () -> Unit,
    onContinueInChat: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF1D4ED8),
                                        Color(0xFF2563EB),
                                        Color(0xFF60A5FA)
                                    )
                                )
                            )
                    )
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color(0xFF1E3A8A).copy(alpha = 0.25f)
                        ),
                        title = {
                            Column {
                                Text(
                                    text = "Shared Message",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = sharedLink.shareUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF93C5FD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            TextButton(onClick = onCopyLink) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Link",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy Link", color = Color(0xFF93C5FD))
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close shared message")
                            }
                        }
                    )
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, Color(0xFF2563EB).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyLink,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copy URL")
                        }
                        Button(
                            onClick = onContinueInChat,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2563EB),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Continue in Chat")
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (sharedLink.promptText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.8.dp, Color(0xFF3B82F6).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${sharedLink.authorName.ifBlank { "User" }} asked",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = sharedLink.promptText,
                                style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(sharedLink.promptText),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                ClaudeEditorialContent(
                    rawText = sharedLink.messageText,
                    isStreaming = false,
                    isProChat = true,
                    onOpenArtifact = {}
                )
            }
        }
    }
}

@Composable
private fun CompactStripPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor = if (selected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = if (selected) accentColor.copy(alpha = 0.62f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val textColor = if (selected) {
        val isDark = MaterialTheme.colorScheme.background.red < 0.5f &&
            MaterialTheme.colorScheme.background.green < 0.5f &&
            MaterialTheme.colorScheme.background.blue < 0.5f
        if (isDark) accentColor.copy(alpha = 0.95f) else MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = bgColor,
            border = BorderStroke(if (selected) 1.dp else 0.7.dp, borderColor),
            modifier = Modifier.height(30.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
