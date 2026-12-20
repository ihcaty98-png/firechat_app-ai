package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminUserSummary
import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.ByokSettings
import com.example.data.model.ProviderCapabilityCategory
import com.example.data.model.SharedAdminConfig
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val AdminAccent = Color(0xFF7C3AED)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalPreferencesDialog(
    currentPreferences: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(currentPreferences) { mutableStateOf(currentPreferences) }
    val presetSnippets = remember {
        listOf(
            "Explain step-by-step in clear Burmese + English",
            "Speaking / IELTS learner with cue cards & ✓ vs ✗ tips",
            "STEM student: show full formulas, units & SVG figures",
            "Creator & Developer: production-ready scripts & video ideas"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PersonOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Personal Preferences") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Saved context used by Firechat Ai to tailor tone, examples, and language in your replies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetSnippets.forEach { snippet ->
                        FilterChip(
                            selected = draft.contains(snippet, ignoreCase = true),
                            onClick = {
                                draft = if (draft.contains(snippet, ignoreCase = true)) {
                                    draft.replace(snippet, "").replace("\n\n", "\n").trim()
                                } else {
                                    if (draft.isBlank()) snippet else "$draft\n$snippet"
                                }
                            },
                            label = {
                                Text(
                                    text = snippet,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(1500) },
                    label = { Text("Your role, goals, or study preferences") },
                    placeholder = { Text("e.g. Grade 11 student, teach Physics formulas simply in Burmese with real-world examples…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_preferences_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft.trim()) },
                modifier = Modifier.testTag("save_personal_preferences_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlDialog(
    currentUserEmail: String,
    currentSettings: ByokSettings,
    adminUsers: List<AdminUserSummary>,
    isLoadingUsers: Boolean,
    keyTestResults: Map<String, Pair<Boolean, String>>,
    testingKeyId: String?,
    onTestSharedKey: (testId: String, provider: AiProvider, apiKey: String, endpointUrl: String) -> Unit,
    onTestRuncrateMcp: (url: String, token: String) -> Unit,
    onRefreshUsers: () -> Unit,
    onSaveAdminConfig: (SharedAdminConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val existingConfig = currentSettings.sharedAdminConfig
    val isGlobalAdmin = SharedAdminConfig.isAdminEmail(currentUserEmail)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<ProviderCapabilityCategory?>(ProviderCapabilityCategory.CHAT_REASONING) }
    var selectedProvider by remember { mutableStateOf<AiProvider?>(AiProvider.GEMINI) } // null == Runcrate AI/MCP

    var allowZeroKeyUserAccess by remember(existingConfig.allowZeroKeyUserAccess) {
        mutableStateOf(existingConfig.allowZeroKeyUserAccess)
    }
    var allowProChat by remember(existingConfig.allowProChat) {
        mutableStateOf(existingConfig.allowProChat)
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

    var sharedRuncrateEnabled by remember(existingConfig.sharedRuncrateEnabled) {
        mutableStateOf(existingConfig.sharedRuncrateEnabled)
    }
    var sharedRuncrateUrl by remember(existingConfig.sharedRuncrateUrl) {
        mutableStateOf(existingConfig.sharedRuncrateUrl.ifBlank { com.example.data.model.McpServerConfig.RUNCRATE_URL })
    }
    var sharedRuncrateToken by remember(existingConfig.sharedRuncrateToken) {
        mutableStateOf(existingConfig.sharedRuncrateToken)
    }
    var showRuncrateToken by remember { mutableStateOf(false) }

    var newKeyInput by remember(selectedProvider) { mutableStateOf("") }
    var newKeyLabel by remember(selectedProvider) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    var editingKeyId by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var editKeyLabelDraft by remember { mutableStateOf("") }
    var editKeyValueDraft by remember { mutableStateOf("") }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClaySurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = 600.dp)
                .imePadding(),
            cornerRadius = 26.dp,
            accentColor = AdminAccent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AdminAccent.copy(alpha = 0.14f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = AdminAccent,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Admin Control",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = currentUserEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Admin Control")
                    }
                }

                ClaySurface(
                    cornerRadius = 16.dp,
                    accentColor = if (allowZeroKeyUserAccess) EmeraldSuccess else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Instant Zero-Key User Access",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Allow regular users to run Firechat Ai immediately using shared & built-in keys without adding personal keys.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = allowZeroKeyUserAccess,
                                onCheckedChange = { allowZeroKeyUserAccess = it },
                                modifier = Modifier.testTag("admin_zero_key_switch")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        val configuredSharedCount = sharedPoolsState.values.flatten().count { it.enabled }
                        Text(
                            text = "Shared Keys: $configuredSharedCount · Active Pool: ${currentSettings.totalActiveKeyCount} · Firestore Sync Ready",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isGlobalAdmin) EmeraldSuccess else MaterialTheme.colorScheme.error
                        )
                    }
                }

                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Keys & MCP") },
                        icon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Governance") },
                        icon = { Icon(Icons.Rounded.ToggleOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            onRefreshUsers()
                        },
                        text = { Text("Users (${adminUsers.size})") },
                        icon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                when (selectedTab) {
                    0 -> {
                        val categoryProviders: Map<ProviderCapabilityCategory, List<AiProvider>> = remember {
                            mapOf(
                                ProviderCapabilityCategory.CHAT_REASONING to listOf(
                                    AiProvider.GEMINI, AiProvider.OPENAI, AiProvider.APINEX,
                                    AiProvider.OPENROUTER, AiProvider.ANTHROPIC, AiProvider.GROK,
                                    AiProvider.GROQ, AiProvider.KILO, AiProvider.CLOUDFLARE,
                                    AiProvider.Z_AI, AiProvider.KIMI
                                ),
                                ProviderCapabilityCategory.IMAGE_EDIT to listOf(
                                    AiProvider.NANO_BANANA, AiProvider.SEEDREAM_ARK, AiProvider.GEMINI,
                                    AiProvider.OPENROUTER, AiProvider.OPENAI, AiProvider.KILO,
                                    AiProvider.GROK, AiProvider.ATLASCLOUD
                                ),
                                ProviderCapabilityCategory.VIDEO_I2V to listOf(
                                    AiProvider.PIAPI_MINIMAX, AiProvider.SEEDREAM_ARK,
                                    AiProvider.ATLASCLOUD, AiProvider.MINIMAX_MUSIC, AiProvider.GEMINI
                                ),
                                ProviderCapabilityCategory.STOCK_MEDIA to listOf(
                                    AiProvider.PEXELS, AiProvider.PIXABAY
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProviderCapabilityCategory.entries.forEach { cat ->
                                val provsInCat = categoryProviders[cat].orEmpty()
                                val catKeyCount = provsInCat.sumOf { prov ->
                                    sharedPoolsState[prov.name].orEmpty().count { it.enabled }
                                }
                                FilterChip(
                                    selected = selectedCategory == cat && selectedProvider != null,
                                    onClick = {
                                        selectedCategory = cat
                                        val firstProv = provsInCat.firstOrNull()
                                        if (firstProv != null && selectedProvider !in provsInCat) {
                                            selectedProvider = firstProv
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (catKeyCount > 0) "${cat.label} ($catKeyCount)" else cat.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                )
                            }
                            FilterChip(
                                selected = selectedProvider == null,
                                onClick = {
                                    selectedCategory = null
                                    selectedProvider = null
                                },
                                leadingIcon = {
                                    BrandLogoImage(
                                        resId = com.example.R.drawable.ic_brand_runcrate,
                                        contentDescription = "Runcrate AI/MCP",
                                        size = 18.dp,
                                        isCircular = true
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (sharedRuncrateEnabled) "Runcrate MCP (On)" else "Runcrate MCP",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }

                        selectedCategory?.let { activeCat ->
                            Text(
                                text = activeCat.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categoryProviders[activeCat].orEmpty().forEach { prov ->
                                    val count = sharedPoolsState[prov.name].orEmpty().count { it.enabled }
                                    FilterChip(
                                        selected = selectedProvider == prov,
                                        onClick = { selectedProvider = prov },
                                        leadingIcon = {
                                            BrandLogoImage(
                                                resId = prov.iconRes(),
                                                contentDescription = prov.displayName,
                                                size = 18.dp,
                                                isCircular = true
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (count > 0) "${prov.displayName} ($count)" else prov.displayName,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        val activeProv = selectedProvider
                        if (activeProv == null) {
                            ClaySurface(
                                cornerRadius = 16.dp,
                                accentColor = AdminAccent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            BrandLogoImage(
                                                resId = com.example.R.drawable.ic_brand_runcrate,
                                                contentDescription = "Runcrate AI/MCP",
                                                size = 24.dp,
                                                isCircular = true
                                            )
                                            Column {
                                                Text("Runcrate AI / MCP Endpoint", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Shared tool connector for Chatbox Pro",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = sharedRuncrateEnabled,
                                            onCheckedChange = { sharedRuncrateEnabled = it }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = sharedRuncrateUrl,
                                        onValueChange = { sharedRuncrateUrl = it },
                                        label = { Text("Runcrate Endpoint URL") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = sharedRuncrateToken,
                                        onValueChange = { sharedRuncrateToken = it },
                                        label = { Text("Shared Bearer Token (optional)") },
                                        visualTransformation = if (showRuncrateToken) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            TextButton(onClick = { showRuncrateToken = !showRuncrateToken }) {
                                                Text(if (showRuncrateToken) "Hide" else "Show")
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    val runcrateResult = keyTestResults["__runcrate"]
                                    if (runcrateResult != null) {
                                        Text(
                                            text = runcrateResult.second,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (runcrateResult.first) EmeraldSuccess else MaterialTheme.colorScheme.error
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onTestRuncrateMcp(sharedRuncrateUrl, sharedRuncrateToken) },
                                        enabled = sharedRuncrateUrl.isNotBlank() && testingKeyId != "__runcrate",
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (testingKeyId == "__runcrate") {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text("Test Runcrate Endpoint")
                                    }
                                }
                            }
                        } else {
                            val currentEndpoint = providerEndpointsState[activeProv.name].orEmpty()
                            OutlinedTextField(
                                value = currentEndpoint,
                                onValueChange = { providerEndpointsState[activeProv.name] = it },
                                label = { Text("${activeProv.displayName} Endpoint URL (optional)") },
                                placeholder = { Text(activeProv.baseUrl) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (activeProv == AiProvider.APINEX) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "https://api.apinex.bond/v1",
                                        "https://api.apinex.bond"
                                    ).forEach { urlPreset ->
                                        FilterChip(
                                            selected = currentEndpoint.equals(urlPreset, ignoreCase = true) ||
                                                (currentEndpoint.isBlank() && urlPreset == activeProv.baseUrl),
                                            onClick = { providerEndpointsState[activeProv.name] = urlPreset },
                                            label = { Text(urlPreset, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            if (activeProv.presetModels.size > 1) {
                                val currentModelOverride = modelOverridesState[activeProv.name].orEmpty().ifBlank { activeProv.defaultModel }
                                Text(
                                    text = "Default Model (${activeProv.displayName})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    activeProv.presetModels.forEach { presetModel ->
                                        FilterChip(
                                            selected = currentModelOverride == presetModel,
                                            onClick = { modelOverridesState[activeProv.name] = presetModel },
                                            label = { Text(presetModel, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            val activePool = sharedPoolsState[activeProv.name].orEmpty()
                            if (activePool.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    activePool.forEach { entry ->
                                        val isEditing = editingKeyId == entry.id
                                        val testStatus = keyTestResults[entry.id]
                                        ClaySurface(
                                            cornerRadius = 14.dp,
                                            accentColor = when (testStatus?.first) {
                                                true -> EmeraldSuccess
                                                false -> MaterialTheme.colorScheme.error
                                                null -> MaterialTheme.colorScheme.outline
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isEditing) {
                                                    OutlinedTextField(
                                                        value = editKeyLabelDraft,
                                                        onValueChange = { editKeyLabelDraft = it },
                                                        label = { Text("Key Label") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = editKeyValueDraft,
                                                        onValueChange = { editKeyValueDraft = it },
                                                        label = { Text("API Key") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End
                                                    ) {
                                                        TextButton(onClick = { editingKeyId = null }) { Text("Cancel") }
                                                        Button(
                                                            onClick = {
                                                                val trimmedKey = editKeyValueDraft.trim()
                                                                if (trimmedKey.isNotEmpty()) {
                                                                    sharedPoolsState[activeProv.name] = activePool.map {
                                                                        if (it.id == entry.id) {
                                                                            it.copy(
                                                                                label = editKeyLabelDraft.trim().ifBlank { entry.label },
                                                                                apiKey = trimmedKey
                                                                            )
                                                                        } else it
                                                                    }
                                                                    editingKeyId = null
                                                                }
                                                            }
                                                        ) { Text("Save Key") }
                                                    }
                                                } else {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(entry.label, style = MaterialTheme.typography.labelLarge)
                                                            val masked = if (entry.apiKey.length > 10) {
                                                                "${entry.apiKey.take(6)}••••${entry.apiKey.takeLast(4)}"
                                                            } else "••••••••"
                                                            Text(
                                                                text = masked,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontFamily = StudioMonoFamily,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Switch(
                                                            checked = entry.enabled,
                                                            onCheckedChange = { checked ->
                                                                sharedPoolsState[activeProv.name] = activePool.map {
                                                                    if (it.id == entry.id) it.copy(enabled = checked) else it
                                                                }
                                                            }
                                                        )
                                                    }
                                                    if (testStatus != null) {
                                                        Text(
                                                            text = testStatus.second,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (testStatus.first) EmeraldSuccess else MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                onTestSharedKey(
                                                                    entry.id,
                                                                    activeProv,
                                                                    entry.apiKey,
                                                                    currentEndpoint
                                                                )
                                                            },
                                                            enabled = testingKeyId != entry.id,
                                                            modifier = Modifier.height(36.dp)
                                                        ) {
                                                            if (testingKeyId == entry.id) {
                                                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                            }
                                                            Text("Test Key", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                        TextButton(
                                                            onClick = {
                                                                editingKeyId = entry.id
                                                                editKeyLabelDraft = entry.label
                                                                editKeyValueDraft = entry.apiKey
                                                            }
                                                        ) { Text("Edit", style = MaterialTheme.typography.labelSmall) }
                                                        Spacer(modifier = Modifier.weight(1f))
                                                        IconButton(
                                                            onClick = {
                                                                sharedPoolsState[activeProv.name] =
                                                                    activePool.filterNot { it.id == entry.id }
                                                            },
                                                            modifier = Modifier.size(34.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.DeleteOutline,
                                                                contentDescription = "Delete shared key",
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

                            OutlinedTextField(
                                value = newKeyLabel,
                                onValueChange = { newKeyLabel = it },
                                label = { Text("Shared Key Label (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newKeyInput,
                                onValueChange = { newKeyInput = it },
                                label = { Text("Add ${activeProv.displayName} Shared Key") },
                                placeholder = { Text(activeProv.keyHint) },
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    TextButton(onClick = { showKey = !showKey }) {
                                        Text(if (showKey) "Hide" else "Show")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val draftTestResult = keyTestResults["draft_${activeProv.name}"]
                            if (draftTestResult != null) {
                                Text(
                                    text = draftTestResult.second,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (draftTestResult.first) EmeraldSuccess else MaterialTheme.colorScheme.error
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onTestSharedKey(
                                            "draft_${activeProv.name}",
                                            activeProv,
                                            newKeyInput.trim(),
                                            currentEndpoint
                                        )
                                    },
                                    enabled = newKeyInput.isNotBlank() && testingKeyId != "draft_${activeProv.name}",
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    if (testingKeyId == "draft_${activeProv.name}") {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text("Test Key")
                                }
                                Button(
                                    onClick = {
                                        val clean = newKeyInput.trim()
                                        if (clean.isNotEmpty() && activePool.none { it.apiKey == clean }) {
                                            sharedPoolsState[activeProv.name] = activePool + ApiKeyEntry(
                                                id = UUID.randomUUID().toString().take(8),
                                                label = newKeyLabel.trim().ifBlank {
                                                    "Shared ${activeProv.displayName} #${activePool.size + 1}"
                                                },
                                                apiKey = clean,
                                                enabled = true
                                            )
                                            newKeyInput = ""
                                            newKeyLabel = ""
                                        }
                                    },
                                    enabled = newKeyInput.isNotBlank(),
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Key")
                                }
                            }
                        }
                    }

                    1 -> {
                        Text(
                            text = "Feature & Mode Governance (Live Firestore Enforcement)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GovernanceToggleRow(
                                title = "Pro Mode (Firechat Ai 1pro)",
                                subtitle = "Full-power reasoning, AI diagnostics & Pro inline suite",
                                checked = allowProChat,
                                onCheckedChange = { allowProChat = it },
                                testTag = "gov_toggle_pro"
                            )
                            GovernanceToggleRow(
                                title = "Image Generation & Photo Editing",
                                subtitle = "AI portrait edits, 2-photo fusion & studio image synthesis",
                                checked = allowImageGeneration,
                                onCheckedChange = { allowImageGeneration = it },
                                testTag = "gov_toggle_image"
                            )
                            GovernanceToggleRow(
                                title = "Burmese Video Recap & Dubbing",
                                subtitle = "TikTok/YT link import, Burmese dubbing & subtitle pipelines",
                                checked = allowBurmeseRecap,
                                onCheckedChange = { allowBurmeseRecap = it },
                                testTag = "gov_toggle_recap"
                            )
                            GovernanceToggleRow(
                                title = "Video Workflows & AtlasCloud I2V",
                                subtitle = "Image-to-Video, Motion Reels & inline effects editor",
                                checked = allowVideoWorkflows,
                                onCheckedChange = { allowVideoWorkflows = it },
                                testTag = "gov_toggle_video"
                            )
                        }

                        HorizontalDivider()

                        Text(
                            text = "Connected AI Providers",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                                val isOn = enabledProvidersState[prov.name] ?: true
                                ClaySurface(
                                    cornerRadius = 16.dp,
                                    accentColor = if (isOn) AdminAccent else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BrandLogoImage(
                                            resId = prov.iconRes(),
                                            contentDescription = prov.displayName,
                                            size = 24.dp,
                                            isCircular = true
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prov.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = providerEndpointsState[prov.name]?.takeIf { it.isNotBlank() } ?: prov.defaultModel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Switch(
                                            checked = isOn,
                                            onCheckedChange = { checked ->
                                                enabledProvidersState[prov.name] = checked
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Synced Firebase Accounts (${adminUsers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = onRefreshUsers, enabled = !isLoadingUsers) {
                                if (isLoadingUsers) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Refresh")
                            }
                        }
                        if (adminUsers.isEmpty() && !isLoadingUsers) {
                            Text(
                                text = "No Firestore user documents loaded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
                            Column(
                                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                adminUsers.forEach { usr ->
                                    ClaySurface(
                                        cornerRadius = 16.dp,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = usr.greetingName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (usr.updatedAtMs > 0L) {
                                                    Text(
                                                        text = dateFmt.format(Date(usr.updatedAtMs)),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "ID: ${usr.uid.take(12)} · ${usr.preferredMode} · ${usr.preferredModel}",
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
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Button(
                    onClick = {
                        val typed = newKeyInput.trim()
                        val targetProv = selectedProvider
                        if (targetProv != null && typed.isNotEmpty()) {
                            val curr = sharedPoolsState[targetProv.name].orEmpty()
                            if (curr.none { it.apiKey == typed }) {
                                sharedPoolsState[targetProv.name] = curr + ApiKeyEntry(
                                    id = UUID.randomUUID().toString().take(8),
                                    label = newKeyLabel.trim().ifBlank { "Shared ${targetProv.displayName}" },
                                    apiKey = typed,
                                    enabled = true
                                )
                            }
                        }
                        onSaveAdminConfig(
                            SharedAdminConfig(
                                allowZeroKeyUserAccess = allowZeroKeyUserAccess,
                                allowProChat = allowProChat,
                                allowImageGeneration = allowImageGeneration,
                                allowBurmeseRecap = allowBurmeseRecap,
                                allowVideoWorkflows = allowVideoWorkflows,
                                sharedRuncrateEnabled = sharedRuncrateEnabled,
                                sharedRuncrateUrl = sharedRuncrateUrl.trim(),
                                sharedRuncrateToken = sharedRuncrateToken.trim(),
                                providerEndpoints = providerEndpointsState.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
                                enabledProviders = enabledProvidersState.toMap(),
                                sharedKeyPools = sharedPoolsState.toMap(),
                                defaultModelOverrides = modelOverridesState.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
                                updatedByEmail = SharedAdminConfig.ADMIN_EMAIL,
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AdminAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_admin_config_button")
                ) {
                    Text(
                        text = "Save & Publish Global Admin Config",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun GovernanceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    ClaySurface(
        cornerRadius = 14.dp,
        accentColor = if (checked) EmeraldSuccess else MaterialTheme.colorScheme.error,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
