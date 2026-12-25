package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTeamTopology
import com.example.data.model.ChatTierMode
import com.example.data.model.StudioSpecialtyMode
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.QueuedOfflineRequest

@Composable
fun OfflineConnectivityBanner(
    isOnline: Boolean,
    queuedRequest: QueuedOfflineRequest?,
    onRetryQueued: () -> Unit,
    onDismissQueued: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = !isOnline || queuedRequest != null
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val bgColor = if (isOnline) {
            EmeraldSuccess.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        }
        val borderColor = if (isOnline) {
            EmeraldSuccess.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        }
        val tintColor = if (isOnline) EmeraldSuccess else MaterialTheme.colorScheme.error

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = BorderStroke(0.75.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("offline_connectivity_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = if (isOnline) "Connection restored" else "Offline",
                    tint = tintColor,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOnline) "Connection restored" else "Offline — no internet connection",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (queuedRequest != null) {
                        Text(
                            text = "Queued: ${queuedRequest.prompt.ifBlank { "${queuedRequest.attachments.size} attachment(s)" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Messages will wait safely until Wi-Fi or mobile data returns.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isOnline && queuedRequest != null) {
                    TextButton(
                        onClick = onRetryQueued,
                        modifier = Modifier.testTag("offline_retry_queued_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Send queued request",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Send Queued", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (queuedRequest != null) {
                    IconButton(
                        onClick = onDismissQueued,
                        modifier = Modifier.testTag("offline_dismiss_queued_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss queued request",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ComposerControlStrip(
    selectedTierMode: ChatTierMode,
    onSelectTierMode: (ChatTierMode) -> Unit,
    selectedSpecialtyMode: StudioSpecialtyMode,
    onSelectSpecialtyMode: (StudioSpecialtyMode) -> Unit,
    teamsModeEnabled: Boolean,
    teamPanelOpen: Boolean,
    selectedTeamTopology: AgentTeamTopology,
    onOpenTeams: () -> Unit,
    browserOpen: Boolean,
    onOpenBrowser: () -> Unit,
    workspaceBridgeOpen: Boolean,
    onOpenWorkspaceBridge: () -> Unit,
    guideActive: Boolean,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    var studioMenuExpanded by remember { mutableStateOf(false) }

    val activeWorkspaceToolLabel = when {
        teamsModeEnabled || teamPanelOpen -> "Teams · ${selectedTeamTopology.shortLabel}"
        browserOpen -> "Browser"
        guideActive -> "Guide"
        workspaceBridgeOpen -> "Workspace"
        else -> "Studio"
    }
    val hasActiveWorkspaceTool = teamsModeEnabled || teamPanelOpen || browserOpen || guideActive || workspaceBridgeOpen

    Row(
        modifier = modifier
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
                onClick = { onSelectTierMode(tier) },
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
                onSelectSpecialtyMode(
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
                onSelectSpecialtyMode(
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
                onSelectSpecialtyMode(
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

        // Consolidated secondary workflow tools (Teams, Browser, Workspace, Guide)
        Box {
            CompactStripPill(
                label = activeWorkspaceToolLabel,
                selected = hasActiveWorkspaceTool,
                accentColor = Color(0xFF8B5CF6),
                showDropdownChevron = true,
                onClick = { studioMenuExpanded = true },
                testTag = "strip_studio_menu_button"
            )
            DropdownMenu(
                expanded = studioMenuExpanded,
                onDismissRequest = { studioMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (teamsModeEnabled) "Teams (${selectedTeamTopology.shortLabel})" else "Multi-Agent Teams",
                            fontWeight = if (teamsModeEnabled || teamPanelOpen) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = Color(0xFF8B5CF6)
                        )
                    },
                    trailingIcon = if (teamsModeEnabled) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF8B5CF6))
                            )
                        }
                    } else null,
                    onClick = {
                        studioMenuExpanded = false
                        onOpenTeams()
                    },
                    modifier = Modifier.testTag("studio_menu_teams")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Embedded Browser",
                            fontWeight = if (browserOpen) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color(0xFF10B981)
                        )
                    },
                    onClick = {
                        studioMenuExpanded = false
                        onOpenBrowser()
                    },
                    modifier = Modifier.testTag("studio_menu_browser")
                )
                DropdownMenuItem(
                    text = { Text("Workspace & MCP Bridge") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    },
                    onClick = {
                        studioMenuExpanded = false
                        onOpenWorkspaceBridge()
                    },
                    modifier = Modifier.testTag("studio_menu_workspace")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Interactive Guide",
                            fontWeight = if (guideActive) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8)
                        )
                    },
                    onClick = {
                        studioMenuExpanded = false
                        onOpenGuide()
                    },
                    modifier = Modifier.testTag("studio_menu_guide")
                )
            }
        }
    }
}

@Composable
fun CompactStripPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    showDropdownChevron: Boolean = false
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(
                    start = 10.dp,
                    end = if (showDropdownChevron) 6.dp else 10.dp
                )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false
                )
                if (showDropdownChevron) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
