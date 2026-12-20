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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.R
import com.example.data.model.AiProvider
import com.example.data.model.ApiKeyEntry
import com.example.data.model.ByokSettings
import com.example.data.model.McpServerConfig
import com.example.data.repository.ApiKeyPoolScheduler
import kotlinx.coroutines.delay
import java.util.UUID

private val AccentPurple = Color(0xFF7C3AED)
private val SuccessGreen = Color(0xFF16A34A)
private val AmberWarn = Color(0xFFE59A2B)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ByokSettingsModal(
    currentSettings: ByokSettings,
    isAdminUser: Boolean = false,
    testStatusMessage: String?,
    testSucceeded: Boolean?,
    isTesting: Boolean,
    liveModels: List<String>,
    isFetchingModels: Boolean,
    liveModelsMessage: String?,
    mcpTestStatus: String?,
    isTestingMcp: Boolean,
    onTestProviderKey: (AiProvider, String) -> Unit,
    onFetchLiveModels: (AiProvider, String) -> Unit,
    onSaveHubConfiguration: (
        activeProvider: AiProvider,
        providerKeyPools: Map<AiProvider, List<ApiKeyEntry>>,
        providerSelectedModels: Map<AiProvider, String>
    ) -> Unit,
    onImportMcpJson: (String) -> Unit,
    onSaveMcpServers: (List<McpServerConfig>) -> Unit,
    onTestMcpServer: (McpServerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(isAdminUser) { mutableIntStateOf(if (isAdminUser) 0 else 1) }
    var activeProvider by remember(currentSettings.activeProvider) {
        mutableStateOf(currentSettings.activeProvider)
    }

    val poolsState = remember(currentSettings.providerKeyPools) {
        mutableStateMapOf<AiProvider, List<ApiKeyEntry>>().apply {
            AiProvider.entries.forEach { prov ->
                put(prov, currentSettings.keysFor(prov))
            }
        }
    }
    val modelsState = remember(currentSettings.providerSelectedModels) {
        mutableStateMapOf<AiProvider, String>().apply {
            AiProvider.entries.forEach { prov ->
                put(prov, currentSettings.activeModelFor(prov))
            }
        }
    }

    var newKeyInput by remember(activeProvider) { mutableStateOf("") }
    var newKeyLabel by remember(activeProvider) { mutableStateOf("") }
    var showBulkPaste by remember { mutableStateOf(false) }
    var bulkPasteText by remember { mutableStateOf("") }
    var bulkStatusMessage by remember { mutableStateOf<String?>(null) }
    var showKey by remember { mutableStateOf(false) }

    val selectedModel = modelsState[activeProvider] ?: activeProvider.defaultModel
    var customModelInput by remember(activeProvider, selectedModel) {
        val presets = activeProvider.presetModels
        mutableStateOf(if (selectedModel in presets) "" else selectedModel)
    }

    val currentPool = poolsState[activeProvider].orEmpty()
    val firstEnabledKey = currentPool.firstOrNull { it.enabled && it.apiKey.isNotBlank() }?.apiKey.orEmpty()
    val testTargetKey = newKeyInput.trim().ifBlank { firstEnabledKey }

    // Auto-sync live Gemini models when typing/pasting an AIza or AQ. key
    LaunchedEffect(activeProvider, newKeyInput) {
        val trimmed = newKeyInput.trim()
        if (activeProvider == AiProvider.GEMINI &&
            (trimmed.startsWith("AIza") || trimmed.startsWith("AQ.")) &&
            trimmed.length >= 24
        ) {
            delay(450)
            onFetchLiveModels(AiProvider.GEMINI, trimmed)
        }
    }

    val displayedModels = remember(activeProvider, liveModels, selectedModel) {
        val base = if (activeProvider == AiProvider.GEMINI) {
            (liveModels + ByokSettings.PRESET_MODELS + listOf(selectedModel))
                .map { it.trim() }
                .filter { it.isNotEmpty() && !ByokSettings.isDeprecatedModel(it) }
                .distinct()
        } else {
            (activeProvider.presetModels + liveModels + listOf(selectedModel))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
        base
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = 560.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                            color = AccentPurple.copy(alpha = 0.14f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = AccentPurple,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isAdminUser) "AI Hub, Keys & MCP" else "MCP & Connectors",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isAdminUser) {
                                    "Multi-provider BYOK & smart key rotation"
                                } else {
                                    "Remote AI connectors (Higgsfield & Runcrate)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StudioCoinBadge(
                            coinCount = currentSettings.coinBalance
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_byok_modal_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close AI Hub modal")
                        }
                    }
                }

                if (isAdminUser) {
                    // Tabs: Providers & Keys | MCP & Connectors (Admin only)
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Providers & Keys") },
                            icon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("MCP & Connectors (${currentSettings.mcpServers.count { it.enabled }})") },
                            icon = { Icon(Icons.Rounded.Extension, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                if (isAdminUser && selectedTab == 0) {
                    val hasBuiltInGemini = ByokSettings.builtinGeminiKeyOrNull() != null
                    val totalActiveCombined = currentSettings.allActivePoolKeysDistinct().size.coerceAtLeast(
                        (
                            AiProvider.entries
                                .filter { it != AiProvider.GATEWAY && currentSettings.isProviderEnabled(it) }
                                .flatMap { prov -> poolsState[prov].orEmpty() }
                                .filter { it.enabled && it.apiKey.trim().isNotEmpty() }
                                .map { it.apiKey.trim() } +
                                listOfNotNull(ByokSettings.builtinGeminiKeyOrNull())
                            ).distinct().size
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (totalActiveCombined > 0) SuccessGreen.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (totalActiveCombined > 0) SuccessGreen.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = buildString {
                                        append("Combined Pool: $totalActiveCombined Key")
                                        if (totalActiveCombined != 1) append("s")
                                        append(" Ready")
                                        if (hasBuiltInGemini) append(" (Built-in Active)")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (totalActiveCombined > 0) SuccessGreen else MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(onClick = { showBulkPaste = !showBulkPaste }) {
                                    Text(if (showBulkPaste) "Hide Bulk Paste" else "+ Bulk Paste")
                                }
                            }
                            Text(
                                text = "All enabled keys (Admin shared + personal BYOK across Gemini, Groq, Kilo, Cloudflare, Z.ai, Kimi, ChatGPT, Claude, Grok, Nano Banana, MiniMax & AtlasCloud) auto-rotate with failover.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showBulkPaste) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Paste Multiple Keys (Auto-Detects Provider)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedTextField(
                                    value = bulkPasteText,
                                    onValueChange = { bulkPasteText = it },
                                    placeholder = { Text("Paste one key per line or comma-separated (AIza..., sk-or-..., sk-ant-..., sk-...)") },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!bulkStatusMessage.isNullOrBlank()) {
                                    Text(
                                        text = bulkStatusMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            val tokens = bulkPasteText
                                                .split('\n', '\r', ',', ';', ' ', '\t')
                                                .map { it.trim() }
                                                .filter { it.length >= 12 }
                                                .distinct()
                                            var added = 0
                                            for (tok in tokens) {
                                                val targetProv = ByokSettings.detectProviderForKey(tok) ?: activeProvider
                                                val list = poolsState[targetProv].orEmpty()
                                                if (list.none { it.apiKey.trim() == tok }) {
                                                    poolsState[targetProv] = list + ApiKeyEntry(
                                                        id = UUID.randomUUID().toString().take(8),
                                                        label = "${targetProv.displayName} Key #${list.size + 1}",
                                                        apiKey = tok,
                                                        enabled = true
                                                    )
                                                    added++
                                                }
                                            }
                                            bulkStatusMessage = "Added $added key(s) into the Combined Pool!"
                                            bulkPasteText = ""
                                        },
                                        enabled = bulkPasteText.isNotBlank()
                                    ) {
                                        Text("Add All to Pool")
                                    }
                                }
                            }
                        }
                    }

                    // Provider Switcher Pills with uploaded Brand Logos
                    Text(
                        text = "Configure Provider Pool & Model",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProvider.entries.filter { it != AiProvider.GATEWAY }.forEach { prov ->
                            val isSelected = prov == activeProvider
                            val isEnabledByAdmin = currentSettings.isProviderEnabled(prov)
                            val hasPool = poolsState[prov].orEmpty().any { it.enabled && it.apiKey.isNotBlank() } ||
                                currentSettings.activeKeysFor(prov).isNotEmpty()
                            FilterChip(
                                selected = isSelected,
                                onClick = { activeProvider = prov },
                                leadingIcon = {
                                    BrandLogoImage(
                                        resId = prov.iconRes(),
                                        contentDescription = prov.displayName,
                                        size = 18.dp,
                                        isCircular = true
                                    )
                                },
                                label = {
                                    val labelText = when {
                                        !isEnabledByAdmin -> "${prov.displayName} (Off)"
                                        hasPool -> "${prov.displayName} ✓"
                                        else -> prov.displayName
                                    }
                                    Text(
                                        text = labelText,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentPurple.copy(alpha = 0.16f),
                                    selectedLabelColor = AccentPurple
                                ),
                                modifier = Modifier.testTag("provider_pill_${prov.name.lowercase()}")
                            )
                        }
                    }

                    // Multi-API Key Pool Section
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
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
                                    BrandLogoImage(
                                        resId = activeProvider.iconRes(),
                                        contentDescription = null,
                                        size = 20.dp,
                                        isCircular = true
                                    )
                                    Text(
                                        text = "${activeProvider.displayName} Key Pool (${currentPool.count { it.enabled }} active)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Auto-rotates on 429",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (currentPool.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    currentPool.forEach { entry ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val coolSec = ApiKeyPoolScheduler.remainingCooldownSeconds(entry.apiKey)
                                                    Text(
                                                        text = entry.label,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val masked = if (entry.apiKey.length > 10) {
                                                        "${entry.apiKey.take(6)}••••${entry.apiKey.takeLast(4)}"
                                                    } else "••••••••"
                                                    Text(
                                                        text = if (coolSec > 0) "$masked · Cooldown ${coolSec}s" else "$masked · Ready",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (coolSec > 0) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { onTestProviderKey(activeProvider, entry.apiKey) }
                                                ) {
                                                    Text("Test")
                                                }
                                                Switch(
                                                    checked = entry.enabled,
                                                    onCheckedChange = { checked ->
                                                        poolsState[activeProvider] = currentPool.map {
                                                            if (it.id == entry.id) it.copy(enabled = checked) else it
                                                        }
                                                    }
                                                )
                                                IconButton(
                                                    onClick = {
                                                        poolsState[activeProvider] = currentPool.filterNot { it.id == entry.id }
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete key",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Add / Paste API Key Row
                            OutlinedTextField(
                                value = newKeyLabel,
                                onValueChange = { newKeyLabel = it },
                                label = { Text("Key Label (optional)") },
                                placeholder = { Text("e.g. Personal Key #${currentPool.size + 1}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newKeyInput,
                                    onValueChange = { newKeyInput = it },
                                    label = { Text("${activeProvider.displayName} API Key") },
                                    placeholder = { Text("Paste key (${activeProvider.keyHint})") },
                                    trailingIcon = {
                                        TextButton(
                                            onClick = { showKey = !showKey },
                                            modifier = Modifier.testTag("toggle_key_visibility_button")
                                        ) {
                                            Text(if (showKey) "Hide" else "Show")
                                        }
                                    },
                                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gemini_api_key_input")
                                )

                                OutlinedButton(
                                    onClick = {
                                        val clean = newKeyInput.trim()
                                        if (clean.isNotEmpty()) {
                                            if (currentPool.none { it.apiKey.trim() == clean }) {
                                                val lbl = newKeyLabel.trim().ifBlank {
                                                    "${activeProvider.displayName} Key #${currentPool.size + 1}"
                                                }
                                                poolsState[activeProvider] = currentPool + ApiKeyEntry(
                                                    id = UUID.randomUUID().toString().take(8),
                                                    label = lbl,
                                                    apiKey = clean,
                                                    enabled = true
                                                )
                                            }
                                            newKeyInput = ""
                                            newKeyLabel = ""
                                        }
                                    },
                                    enabled = newKeyInput.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (activeProvider == AiProvider.GEMINI) {
                                        "Gemini key also powers Recap, Dubbing & Photo Edit."
                                    } else {
                                        "Encrypted AES-256-GCM on-device."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onTestProviderKey(activeProvider, testTargetKey) },
                                    enabled = !isTesting && testTargetKey.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("test_gemini_key_button")
                                ) {
                                    if (isTesting) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Testing…")
                                    } else {
                                        Text("Test Active Key")
                                    }
                                }
                            }
                        }
                    }

                    // Test Status Result
                    if (!testStatusMessage.isNullOrBlank()) {
                        val isOk = testSucceeded == true
                        val badgeColor = if (isOk) SuccessGreen else MaterialTheme.colorScheme.error
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = badgeColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = testStatusMessage,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = badgeColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Model Selection + Fetch Live Models
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${activeProvider.displayName} Models",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { onFetchLiveModels(activeProvider, testTargetKey) },
                                enabled = !isFetchingModels && testTargetKey.isNotBlank(),
                                modifier = Modifier.testTag("fetch_live_models_button")
                            ) {
                                if (isFetchingModels) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Syncing…")
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Fetch Live Models")
                                }
                            }
                        }

                        if (!liveModelsMessage.isNullOrBlank()) {
                            Text(
                                text = liveModelsMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (liveModels.isNotEmpty()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            displayedModels.forEach { modelId ->
                                val isSel = selectedModel == modelId
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        modelsState[activeProvider] = modelId
                                        customModelInput = ""
                                    },
                                    label = { Text(modelId, style = MaterialTheme.typography.labelLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AccentPurple.copy(alpha = 0.18f),
                                        selectedLabelColor = AccentPurple
                                    ),
                                    modifier = Modifier.testTag("model_pill_$modelId")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customModelInput,
                                onValueChange = { customModelInput = it },
                                placeholder = { Text("Custom model ID (e.g. ${activeProvider.defaultModel})") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_model_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    val custom = customModelInput.trim()
                                    if (custom.isNotEmpty()) {
                                        modelsState[activeProvider] = if (activeProvider == AiProvider.GEMINI) {
                                            ByokSettings.sanitizeModelId(custom)
                                        } else custom
                                    }
                                },
                                enabled = customModelInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("apply_custom_model_button")
                            ) {
                                Text("Apply")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = {
                            val typedKey = newKeyInput.trim()
                            if (typedKey.isNotEmpty() && currentPool.none { it.apiKey.trim() == typedKey }) {
                                val lbl = newKeyLabel.trim().ifBlank {
                                    "${activeProvider.displayName} Key #${currentPool.size + 1}"
                                }
                                poolsState[activeProvider] = currentPool + ApiKeyEntry(
                                    id = UUID.randomUUID().toString().take(8),
                                    label = lbl,
                                    apiKey = typedKey,
                                    enabled = true
                                )
                            }
                            if (customModelInput.isNotBlank()) {
                                val custom = customModelInput.trim()
                                modelsState[activeProvider] = if (activeProvider == AiProvider.GEMINI) {
                                    ByokSettings.sanitizeModelId(custom)
                                } else custom
                            }
                            onSaveHubConfiguration(
                                activeProvider,
                                poolsState.toMap(),
                                modelsState.toMap()
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_and_apply_byok_button")
                    ) {
                        Text(
                            text = "Save & Apply ${activeProvider.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    // Tab 2: MCP & Custom Connectors Manager
                    McpConnectorsTab(
                        servers = currentSettings.mcpServers,
                        mcpTestStatus = mcpTestStatus,
                        isTestingMcp = isTestingMcp,
                        onImportMcpJson = onImportMcpJson,
                        onSaveServers = onSaveMcpServers,
                        onTestServer = onTestMcpServer
                    )
                }
            }
        }
    }
}

@Composable
private fun McpConnectorsTab(
    servers: List<McpServerConfig>,
    mcpTestStatus: String?,
    isTestingMcp: Boolean,
    onImportMcpJson: (String) -> Unit,
    onSaveServers: (List<McpServerConfig>) -> Unit,
    onTestServer: (McpServerConfig) -> Unit
) {
    var jsonConfigInput by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualUrl by remember { mutableStateOf("") }
    var manualToken by remember { mutableStateOf("") }
    val existingHiggsfield = servers.firstOrNull {
        it.url.contains("higgsfield.ai", ignoreCase = true) || it.name.contains("higgsfield", ignoreCase = true)
    }
    var higgsTokenInput by remember(existingHiggsfield?.token) {
        mutableStateOf(existingHiggsfield?.token.orEmpty())
    }
    val existingRuncrate = servers.firstOrNull {
        it.url.contains("runcrate.ai", ignoreCase = true) || it.name.contains("runcrate", ignoreCase = true)
    }
    var runcrateTokenInput by remember(existingRuncrate?.token) {
        mutableStateOf(existingRuncrate?.token.orEmpty())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Pre-configured Higgsfield MCP Connector Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrandLogoImage(
                        resId = R.drawable.ic_brand_higgsfield,
                        contentDescription = "Higgsfield MCP",
                        size = 34.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Higgsfield MCP Connector",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = McpServerConfig.HIGGSFIELD_URL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (existingHiggsfield?.enabled == true) {
                        Text(
                            text = "Ready ✓",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    }
                }
                OutlinedTextField(
                    value = higgsTokenInput,
                    onValueChange = { higgsTokenInput = it },
                    label = { Text("Higgsfield Bearer / OAuth Token (if required)") },
                    placeholder = { Text("Paste Bearer token or leave blank to test") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (existingHiggsfield != null) {
                        OutlinedButton(
                            onClick = { onTestServer(existingHiggsfield.copy(token = higgsTokenInput.trim())) },
                            enabled = !isTestingMcp
                        ) { Text("Test Connection") }
                    }
                    Button(
                        onClick = {
                            val updated = McpServerConfig.higgsfieldPreset(higgsTokenInput)
                            val others = servers.filterNot {
                                it.url.contains("higgsfield.ai", ignoreCase = true) ||
                                    it.name.contains("higgsfield", ignoreCase = true)
                            }
                            onSaveServers(listOf(updated) + others)
                            onTestServer(updated)
                        }
                    ) {
                        Text(if (existingHiggsfield != null) "Update & Connect" else "Connect Higgsfield")
                    }
                }
            }
        }

        // Pre-configured Runcrate AI MCP Connector Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrandLogoImage(
                        resId = R.drawable.ic_brand_runcrate,
                        contentDescription = "Runcrate AI MCP",
                        size = 34.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Runcrate AI MCP Connector",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = McpServerConfig.RUNCRATE_URL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (existingRuncrate?.enabled == true) {
                        Text(
                            text = "Ready ✓",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    }
                }
                OutlinedTextField(
                    value = runcrateTokenInput,
                    onValueChange = { runcrateTokenInput = it },
                    label = { Text("Runcrate AI Bearer / API Token (if required)") },
                    placeholder = { Text("Paste Bearer token or leave blank to connect") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (existingRuncrate != null) {
                        OutlinedButton(
                            onClick = { onTestServer(existingRuncrate.copy(token = runcrateTokenInput.trim())) },
                            enabled = !isTestingMcp
                        ) { Text("Test Connection") }
                    }
                    Button(
                        onClick = {
                            val updated = McpServerConfig.runcratePreset(runcrateTokenInput)
                            val others = servers.filterNot {
                                it.url.contains("runcrate.ai", ignoreCase = true) ||
                                    it.name.contains("runcrate", ignoreCase = true)
                            }
                            onSaveServers(listOf(updated) + others)
                            onTestServer(updated)
                        }
                    ) {
                        Text(if (existingRuncrate != null) "Update & Connect" else "Connect Runcrate")
                    }
                }
            }
        }

        Text(
            text = "Connect remote HTTP / SSE MCP connectors (Higgsfield, Runcrate AI, APILayer) or paste an mcpServers JSON config. Mention @Higgsfield or @Runcrate in chat to run directly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = jsonConfigInput,
            onValueChange = { jsonConfigInput = it },
            label = { Text("Paste mcpServers JSON Config") },
            placeholder = { Text("""{"mcpServers":{"apilayer":{"url":"https://mcp.apilayer.com/mcp","env":{"APILAYER_MCP_TOKEN":"..."}}}}""") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = {
                    onImportMcpJson(jsonConfigInput)
                    jsonConfigInput = ""
                },
                enabled = jsonConfigInput.isNotBlank()
            ) {
                Text("Parse & Import JSON")
            }
        }

        HorizontalDivider()

        Text("Add HTTP/SSE MCP Connector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = manualName,
            onValueChange = { manualName = it },
            label = { Text("Connector Name") },
            placeholder = { Text("e.g. APILayer / Custom Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = manualUrl,
            onValueChange = { manualUrl = it },
            label = { Text("HTTP/SSE Endpoint URL") },
            placeholder = { Text("https://mcp.apilayer.com/mcp") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualToken,
                onValueChange = { manualToken = it },
                label = { Text("Bearer / API Token") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val srv = McpServerConfig(
                        id = UUID.randomUUID().toString().take(8),
                        name = manualName.trim().ifBlank { "MCP Server" },
                        url = manualUrl.trim(),
                        token = manualToken.trim(),
                        enabled = manualUrl.trim().isNotBlank(),
                        transport = "HTTP"
                    )
                    onSaveServers(servers + srv)
                    manualName = ""
                    manualUrl = ""
                    manualToken = ""
                },
                enabled = manualUrl.isNotBlank()
            ) {
                Text("Add")
            }
        }

        if (!mcpTestStatus.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = mcpTestStatus,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (servers.isEmpty()) {
            Text(
                text = "No MCP servers added yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            servers.forEach { srv ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${srv.name} (${srv.transport})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = srv.url.ifBlank { "No HTTP endpoint URL set" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onTestServer(srv) },
                                enabled = !isTestingMcp
                            ) {
                                Text("Test")
                            }
                            Switch(
                                checked = srv.enabled,
                                enabled = srv.url.isNotBlank(),
                                onCheckedChange = { checked ->
                                    onSaveServers(servers.map {
                                        if (it.id == srv.id) it.copy(enabled = checked) else it
                                    })
                                }
                            )
                            IconButton(
                                onClick = { onSaveServers(servers.filterNot { it.id == srv.id }) }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove MCP server")
                            }
                        }

                        if (!srv.warningNote.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = AmberWarn,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = srv.warningNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarn
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
