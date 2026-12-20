package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.WorkspaceConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily

@Composable
fun WorkspaceBridgeDialog(
    workspaceConfig: WorkspaceConfig,
    availableFolders: List<String>,
    onSwitchFolder: (String) -> Unit,
    onSaveBridgeConfig: (adbHostPort: String, pairingCode: String, bridgeUrl: String, tailscaleUrl: String, sshTarget: String) -> Unit,
    onProbeBridgeHealth: (url: String, onResult: (Result<String>) -> Unit) -> Unit,
    onOpenFullWorkspaceInChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var adbHostPort by remember(workspaceConfig.adbHostPort) { mutableStateOf(workspaceConfig.adbHostPort) }
    var pairingCode by remember { mutableStateOf("") }
    var bridgeUrl by remember(workspaceConfig.bridgeUrl) { mutableStateOf(workspaceConfig.bridgeUrl) }
    var tailscaleUrl by remember(workspaceConfig.tailscaleUrl) { mutableStateOf(workspaceConfig.tailscaleUrl) }
    var sshTarget by remember(workspaceConfig.sshTarget) { mutableStateOf(workspaceConfig.sshTarget) }
    var newFolderDraft by remember { mutableStateOf("") }
    var probeBusy by remember { mutableStateOf(false) }
    var probeStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val activeBridgeUrl = bridgeUrl.trim().ifBlank { tailscaleUrl.trim() }
    val claudeSnippet = remember(workspaceConfig.projectFolder, activeBridgeUrl) {
        val url = activeBridgeUrl.ifBlank { "http://127.0.0.1:8787" }
        """claude mcp add firechat-bridge --transport http $url/mcp --header "X-Project: ${workspaceConfig.projectFolder}""""
    }
    val codexSnippet = remember(workspaceConfig.projectFolder, activeBridgeUrl) {
        val url = activeBridgeUrl.ifBlank { "http://127.0.0.1:8787" }
        """[mcp_servers.firechat]\nurl = "$url/mcp"\nproject = "${workspaceConfig.projectFolder}""""
    }
    val opencodeSnippet = remember(workspaceConfig.projectFolder, activeBridgeUrl) {
        val url = activeBridgeUrl.ifBlank { "http://127.0.0.1:8787" }
        """{"mcp":{"firechat":{"type":"remote","url":"$url/mcp","project":"${workspaceConfig.projectFolder}"}}}"""
    }

    fun copySnippet(label: String, content: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, content))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .testTag("workspace_bridge_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = "Workspace & MCP Bridge",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "100% No Fake · Scoped Folders + Real HTTP Probe",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Workspace Bridge")
                    }
                }

                // Scoped Project Folders
                Text(
                    text = "Project Folders",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableFolders.forEach { folder ->
                        FilterChip(
                            selected = folder == workspaceConfig.projectFolder,
                            onClick = { onSwitchFolder(folder) },
                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(folder) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderDraft,
                        onValueChange = { newFolderDraft = it },
                        label = { Text("New project folder") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newFolderDraft.trim()
                            if (clean.isNotBlank()) {
                                onSwitchFolder(clean)
                                newFolderDraft = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Connection Config
                Text(
                    text = "Wireless ADB · Tailscale · Companion Bridge",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = adbHostPort,
                        onValueChange = { adbHostPort = it },
                        label = { Text("ADB IP:Port") },
                        placeholder = { Text("192.168.1.25:5555") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = pairingCode,
                        onValueChange = { pairingCode = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Pair Code") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = bridgeUrl,
                    onValueChange = { bridgeUrl = it },
                    label = { Text("Companion Bridge URL (http/https)") },
                    placeholder = { Text("https://my-machine.ts.net:8787") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tailscaleUrl,
                    onValueChange = { tailscaleUrl = it },
                    label = { Text("Tailscale Endpoint URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sshTarget,
                    onValueChange = { sshTarget = it },
                    label = { Text("SSH Target (user@host)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveBridgeConfig(
                                adbHostPort.trim(),
                                pairingCode.trim(),
                                bridgeUrl.trim(),
                                tailscaleUrl.trim(),
                                sshTarget.trim()
                            )
                            Toast.makeText(context, "Workspace bridge settings saved", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bridge_save_config_button")
                    ) {
                        Text("Save", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            probeBusy = true
                            probeStatus = null
                            onProbeBridgeHealth(activeBridgeUrl) { res ->
                                probeBusy = false
                                probeStatus = res.fold(
                                    onSuccess = { true to it },
                                    onFailure = { false to (it.message ?: "Probe failed") }
                                )
                            }
                        },
                        enabled = !probeBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bridge_probe_health_button")
                    ) {
                        if (probeBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Probe", maxLines = 1, softWrap = false)
                    }
                }

                probeStatus?.let { (ok, msg) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (ok) EmeraldSuccess.copy(alpha = 0.12f) else AmberWarning.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, if (ok) EmeraldSuccess else AmberWarning),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (ok) "Verified: $msg" else "Offline / Unreachable (No Fake): $msg",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = StudioMonoFamily,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Copyable MCP snippets
                Text(
                    text = "Local Coding CLI / MCP Config Snippets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                SnippetCopyRow("Claude Code", claudeSnippet) { copySnippet("Claude Code MCP", claudeSnippet) }
                SnippetCopyRow("Codex", codexSnippet) { copySnippet("Codex MCP", codexSnippet) }
                SnippetCopyRow("OpenCode", opencodeSnippet) { copySnippet("OpenCode MCP", opencodeSnippet) }

                OutlinedButton(
                    onClick = {
                        onOpenFullWorkspaceInChat()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Project Files Card in Chat")
                }

                Text(
                    text = "Note: For Google Play Protect compliance, Firechat ai does not bundle AccessibilityService, SMS, Call Log, or Notification Listener permissions. Sensitive commands always pause on an Approve / Deny / Change card.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SnippetCopyRow(
    label: String,
    snippet: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF14161D),
        border = BorderStroke(0.6.dp, Color(0xFF27272A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8)
                )
                Text(
                    text = snippet.replace("\\n", " "),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = StudioMonoFamily,
                    color = Color(0xFFD4D4D8),
                    maxLines = 2
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label config",
                    tint = Color(0xFFE4E4E7),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
