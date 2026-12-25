package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.AspectRatioOption
import com.example.data.model.BurmeseVoiceProfile
import com.example.data.model.ThemePreference
import com.example.data.model.VipTier
import com.example.data.model.VoiceStudioSettings
import com.example.data.model.WorkspaceConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSettingsScreen(
    displayName: String,
    email: String,
    photoUrl: String?,
    isAdminUser: Boolean,
    greetingName: String,
    themePreference: ThemePreference,
    personalPreferences: String,
    voiceStudioSettings: VoiceStudioSettings = VoiceStudioSettings(),
    selectedVoice: BurmeseVoiceProfile = BurmeseVoiceProfile.STORYTELLING_MALE,
    selectedAspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    scheduledTasksCount: Int = 0,
    liveWorkspaceAvailable: Boolean = false,
    workspaceConfig: WorkspaceConfig = WorkspaceConfig(),
    micGranted: Boolean = false,
    cameraGranted: Boolean = false,
    connectedPluginsCount: Int = 0,
    effectiveVipTier: VipTier = VipTier.FREE,
    vipRemainingDays: Int = 0,
    vipIsExpired: Boolean = false,
    remainingCredits: Int = 0,
    dailyCreditQuota: Int = 0,
    onSelectTheme: (ThemePreference) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit = {},
    onSelectAspectRatio: (AspectRatioOption) -> Unit = {},
    onOpenGreetingDialog: () -> Unit,
    onOpenPersonalPreferences: () -> Unit,
    onOpenVipMembership: () -> Unit = {},
    onOpenPlugins: () -> Unit = {},
    onOpenVoiceStudio: () -> Unit = {},
    onOpenAutoTasks: () -> Unit = {},
    onOpenLiveWorkspace: () -> Unit = {},
    onOpenWorkspaceBridge: () -> Unit = {},
    onOpenSystemAppPermissions: () -> Unit = {},
    onTestAndroidControlInChat: () -> Unit = {},
    onOpenAdminControl: () -> Unit = {},
    onOpenAiHubKeys: () -> Unit = {},
    onClearChatHistory: () -> Unit,
    onClearMediaCache: () -> Unit,
    onOpenSystemArchitecture: () -> Unit,
    onSignOutSwitchAccount: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showClearChatsConfirm by remember { mutableStateOf(false) }
    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val liveMicGranted = remember(permissionRefreshTick, micGranted) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val liveCameraGranted = remember(permissionRefreshTick, cameraGranted) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val notificationsRequiredOnOs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val liveNotificationsGranted = remember(permissionRefreshTick) {
        if (!notificationsRequiredOnOs) true
        else ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    val requestMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissionRefreshTick++ }
    val requestCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissionRefreshTick++ }
    val requestNotificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissionRefreshTick++ }

    val initialChar = remember(displayName, greetingName, email) {
        val candidate = displayName.trim().ifBlank { greetingName.trim() }.ifBlank { email.trim() }
        candidate.firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                        onClick = onBack,
                        modifier = Modifier.testTag("profile_settings_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to chat"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Account Profile Card
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initialChar,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (!photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = "Google account avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = displayName.ifBlank { greetingName },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isAdminUser) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.VerifiedUser,
                                                    contentDescription = "Admin verified",
                                                    tint = EmeraldSuccess,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "Admin",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = email.ifBlank { "Signed-in account" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOutSwitchAccount,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_switch_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Switch Account / Sign Out")
                        }
                    }
                }

                // 1a. VIP Paid Membership & Key Redemption
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = if (effectiveVipTier != VipTier.FREE || isAdminUser) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenVipMembership)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("settings_vip_membership_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD97706).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "VIP Membership",
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VIP Plans & Key Redeem",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    isAdminUser -> "Admin Pro Active · Manage in Admin Control"
                                    vipIsExpired -> "VIP Expired · Renew with MMK (45k / 75k / 250k) or VIP Key"
                                    effectiveVipTier != VipTier.FREE -> buildString {
                                        append("${effectiveVipTier.displayName} Active · $vipRemainingDays day(s) left")
                                        if (dailyCreditQuota > 0) append(" · $remainingCredits/$dailyCreditQuota Credits")
                                    }
                                    else -> "Free Tier · Upgrade with MMK (45k / 75k / 250k) or VIP Key"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    vipIsExpired -> com.example.ui.theme.AmberWarning
                                    effectiveVipTier != VipTier.FREE || isAdminUser -> EmeraldSuccess
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = when {
                                vipIsExpired -> "Expired"
                                effectiveVipTier != VipTier.FREE || isAdminUser -> if (vipRemainingDays > 0 && !isAdminUser) "${effectiveVipTier.badge} · ${vipRemainingDays}d" else effectiveVipTier.badge
                                else -> "Upgrade"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (vipIsExpired) com.example.ui.theme.AmberWarning else Color(0xFFD97706)
                        )
                    }
                }

                // 1b. Connected Plugins (Google Drive, Gmail, Calendar, Docs & more)
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenPlugins)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("settings_plugins_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Power,
                                contentDescription = "Plugins",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Plugins",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (connectedPluginsCount > 0) {
                                    "$connectedPluginsCount of 12 Google Workspace apps connected"
                                } else {
                                    "Connect Google Drive, Gmail, Calendar, Docs & more"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (connectedPluginsCount > 0) {
                                    EmeraldSuccess
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (connectedPluginsCount > 0) "Manage" else "Open",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // 2. Appearance & Workspace Display Preferences
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Appearance & Workspace",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "App Theme",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ThemePreference.entries.forEach { pref ->
                                    FilterChip(
                                        selected = pref == themePreference,
                                        onClick = { onSelectTheme(pref) },
                                        label = { Text(pref.label) },
                                        modifier = Modifier.testTag("settings_theme_${pref.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenGreetingDialog)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Greeting Name",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = greetingName.ifBlank { "Ko" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit greeting name",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenPersonalPreferences)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("settings_personal_preferences_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Personal Preferences",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = personalPreferences.trim().ifBlank { "Tap to tailor reply tone, Burmese/English mix & study role" },
                                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(personalPreferences),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = "Edit personal preferences",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        if (liveWorkspaceAvailable) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onOpenLiveWorkspace()
                                        onBack()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("settings_open_live_workspace_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Open Active Live Workspace",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Return to side-by-side interactive board",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ViewSidebar,
                                    contentDescription = "Open live workspace",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Voice Studio & /recapvideo Defaults
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Voice Studio & Media Defaults",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Speak AI Replies",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Read responses aloud using Voice Studio profile",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = voiceStudioSettings.speakRepliesAutomatically,
                                onCheckedChange = onToggleAutoSpeak,
                                modifier = Modifier.testTag("settings_auto_speak_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenVoiceStudio)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("settings_voice_studio_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Voice Studio & Cloning",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${selectedVoice.displayName} · ${String.format("%.1f", voiceStudioSettings.pace)}x speed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Configure",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Video & Image Aspect Ratio (/recapvideo)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    AspectRatioOption.PORTRAIT_9_16,
                                    AspectRatioOption.LANDSCAPE_16_9,
                                    AspectRatioOption.SQUARE_1_1
                                ).forEach { ratio ->
                                    FilterChip(
                                        selected = ratio == selectedAspectRatio,
                                        onClick = { onSelectAspectRatio(ratio) },
                                        label = { Text(ratio.label) },
                                        modifier = Modifier.testTag("settings_ratio_${ratio.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenAutoTasks)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("settings_auto_tasks_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Routines & Scheduled Auto-Tasks",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (scheduledTasksCount > 0) "$scheduledTasksCount saved routine(s) with {{variables}} & approvals" else "Save reusable prompts, fill blanks & require Approve/Deny/Change",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Open Auto-Tasks",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // 4. Allow Devices (Settings -> Permissions, Lazy On-Demand)
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Allow Devices (Permissions)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { permissionRefreshTick++ },
                                modifier = Modifier.testTag("settings_recheck_permissions_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Re-check")
                            }
                        }

                        Text(
                            text = "Permissions are never requested at startup. Tap Allow only for features you want to use, or re-check after updating OS Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        DevicePermissionActionRow(
                            label = "Microphone (Voice & /livecall)",
                            status = if (liveMicGranted) "Allowed" else "Not allowed yet",
                            granted = liveMicGranted,
                            testTag = "allow_device_mic_button",
                            onAllow = { requestMicLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        )
                        DevicePermissionActionRow(
                            label = "Camera (Live Camera & Photos)",
                            status = if (liveCameraGranted) "Allowed" else "Not allowed yet",
                            granted = liveCameraGranted,
                            testTag = "allow_device_camera_button",
                            onAllow = { requestCameraLauncher.launch(Manifest.permission.CAMERA) }
                        )
                        DevicePermissionActionRow(
                            label = "Notifications (Alerts)",
                            status = when {
                                !notificationsRequiredOnOs -> "Enabled on this Android version"
                                liveNotificationsGranted -> "Allowed"
                                else -> "Not allowed yet"
                            },
                            granted = liveNotificationsGranted,
                            testTag = "allow_device_notifications_button",
                            onAllow = {
                                if (notificationsRequiredOnOs) {
                                    requestNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    permissionRefreshTick++
                                }
                            }
                        )
                        StatusCheckRow(
                            label = "Gallery Photo & Video Picker",
                            status = "Zero-permission Android Photo Picker ready",
                            active = true
                        )
                        StatusCheckRow(
                            label = "Direct OS Intents (/control)",
                            status = "Ready (Settings, Clock, Dialer, Browser)",
                            active = true
                        )
                        StatusCheckRow(
                            label = "External Screen Automation Bridge",
                            status = if (workspaceConfig.adbPaired && (workspaceConfig.bridgeUrl.isNotBlank() || workspaceConfig.tailscaleUrl.isNotBlank())) {
                                "Paired (${workspaceConfig.adbHostPort})"
                            } else {
                                "Not paired (100% No Fake: uses Wireless ADB / Companion Bridge only)"
                            },
                            active = workspaceConfig.adbPaired && (workspaceConfig.bridgeUrl.isNotBlank() || workspaceConfig.tailscaleUrl.isNotBlank())
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onTestAndroidControlInChat()
                                    onBack()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_run_control_check_button")
                            ) {
                                Text("Control", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onOpenWorkspaceBridge,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_bridge_button")
                            ) {
                                Text("Bridge", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onOpenSystemAppPermissions,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_os_permissions_button")
                            ) {
                                Text("Device Settings", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // 5. Role-Gated Admin Control (Strictly visible only to authorized Admins)
                if (isAdminUser) {
                    ClaySurface(
                        cornerRadius = 18.dp,
                        accentColor = Color(0xFF7C3AED),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Color(0xFF7C3AED),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Admin Access",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = onOpenAdminControl,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF7C3AED),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_admin_control_button")
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Admin Control & Key Pool")
                            }

                            OutlinedButton(
                                onClick = onOpenAiHubKeys,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_ai_hub_keys_button")
                            ) {
                                Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("AI Hub, Model Selection & MCP")
                            }
                        }
                    }
                }

                // 6. Privacy, Storage & Architecture Section
                ClaySurface(
                    cornerRadius = 18.dp,
                    accentColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Privacy & Data Controls",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedButton(
                            onClick = onClearMediaCache,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_clear_cache_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Temporary Media Cache")
                        }

                        OutlinedButton(
                            onClick = { showClearChatsConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Local Chat History")
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenSystemArchitecture)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("settings_system_architecture_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "System Architecture",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "View active Firechat ai workflow & data flow overview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = "Open system architecture",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showClearChatsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatsConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Clear Chat History?") },
            text = {
                Text("This removes your saved chat conversations from this session. Your account settings and preferences stay intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatsConfirm = false
                        onClearChatHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text("Clear Chats")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatsConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DevicePermissionActionRow(
    label: String,
    status: String,
    granted: Boolean,
    testTag: String,
    onAllow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            if (granted) EmeraldSuccess.copy(alpha = 0.4f) else AmberWarning.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (granted) EmeraldSuccess else AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!granted) {
                Button(
                    onClick = onAllow,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    Text("Allow", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EmeraldSuccess.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Allowed",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCheckRow(
    label: String,
    status: String,
    active: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (active) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
