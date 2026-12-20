package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTeamTopology
import com.example.data.model.InteractiveGuidePayload
import com.example.data.model.TeamMemberState
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRunState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import kotlinx.serialization.json.Json

private val teamArtifactJson = Json { ignoreUnknownKeys = true }

@Composable
fun InteractiveGuideOverlay(
    guide: InteractiveGuidePayload?,
    onAdvance: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = guide != null && guide.isActive && guide.currentStep != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val activeGuide = guide ?: return@AnimatedVisibility
        val step = activeGuide.currentStep ?: return@AnimatedVisibility
        val progress = if (activeGuide.steps.isNotEmpty()) {
            (activeGuide.currentIndex + 1).toFloat() / activeGuide.steps.size.toFloat()
        } else 0f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF14161D),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.72f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("interactive_guide_overlay")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF38BDF8).copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = "Interactive walkthrough",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Show Me How · ${activeGuide.topic}",
                                    style = MaterialTheme.typography.labelLarge.withMyanmarSupport(activeGuide.topic),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Step ${activeGuide.currentIndex + 1} of ${activeGuide.steps.size} · ${step.targetLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("guide_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close walkthrough",
                                tint = Color(0xFFA1A1AA),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0xFF27272A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall.withMyanmarSupport(step.title),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF4F4F5)
                    )
                    Text(
                        text = step.description,
                        style = MaterialTheme.typography.bodySmall.withMyanmarSupport(step.description),
                        color = Color(0xFFD4D4D8)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C1A24),
                        border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tap cue: ${step.actionHint}",
                            style = MaterialTheme.typography.labelSmall.withMyanmarSupport(step.actionHint),
                            color = Color(0xFFBAE6FD),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Skip Tour", color = Color(0xFFA1A1AA))
                        }
                        Button(
                            onClick = onAdvance,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF38BDF8),
                                contentColor = Color(0xFF082F49)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("guide_next_step_button")
                        ) {
                            Text(
                                text = if (activeGuide.isLastStep) "Done" else "Tap to Continue",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiAgentTeamCard(
    teamRunJson: String?,
    onOpenTeamPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val teamRun = remember(teamRunJson) {
        teamRunJson?.let { raw ->
            runCatching { teamArtifactJson.decodeFromString<TeamRunState>(raw) }.getOrNull()
        }
    } ?: return

    TeamRunSummarySurface(
        teamRun = teamRun,
        onOpenTeamPanel = onOpenTeamPanel,
        modifier = modifier
    )
}

@Composable
fun TeamRunSummarySurface(
    teamRun: TeamRunState,
    onOpenTeamPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTeamPanel)
            .testTag("multi_agent_team_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Multi-agent team",
                        tint = Color(0xFF8B5CF6),
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Team · ${teamRun.topology.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (teamRun.isRunning) "Executing real provider calls…" else "${teamRun.members.count { it.status == TeamMemberStatus.DONE }}/${teamRun.members.size} members completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenTeamPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Inspect")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                teamRun.members.forEach { member ->
                    val memberColor = Color(member.colorHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = memberColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, memberColor.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (member.status) {
                                TeamMemberStatus.THINKING -> CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = memberColor
                                )
                                TeamMemberStatus.DONE -> Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Done",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(14.dp)
                                )
                                TeamMemberStatus.ERROR -> Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                                TeamMemberStatus.IDLE -> Icon(
                                    Icons.Rounded.HourglassEmpty,
                                    contentDescription = "Idle",
                                    tint = memberColor,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeamPanelContent(
    selectedTopology: AgentTeamTopology,
    teamsModeEnabled: Boolean,
    teamRun: TeamRunState?,
    onToggleTeamsMode: (Boolean) -> Unit,
    onSelectTopology: (AgentTeamTopology) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 16.dp),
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
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = Color(0xFF8B5CF6),
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Multi-Agent Teams",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real parallel & sequential calls via active providers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("team_panel_close")) {
                Icon(Icons.Rounded.Close, contentDescription = "Close team panel")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (teamsModeEnabled) "Teams Mode is ON for next prompt" else "Teams Mode is OFF",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (teamsModeEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilterChip(
                selected = teamsModeEnabled,
                onClick = { onToggleTeamsMode(!teamsModeEnabled) },
                label = { Text(if (teamsModeEnabled) "Active" else "Enable") },
                modifier = Modifier.testTag("team_mode_toggle_chip")
            )
        }

        Text(
            text = "Topology",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AgentTeamTopology.entries.forEach { topology ->
                FilterChip(
                    selected = topology == selectedTopology,
                    onClick = { onSelectTopology(topology) },
                    label = { Text(topology.label) },
                    modifier = Modifier.testTag("team_topology_${topology.name.lowercase()}")
                )
            }
        }
        Text(
            text = selectedTopology.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (teamRun == null || teamRun.members.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF8B5CF6),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Turn Teams Mode ON (or send /teams <task>) to run real specialist agents with live status and outputs here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Text(
                text = "Latest Run · ${teamRun.topic}",
                style = MaterialTheme.typography.labelLarge.withMyanmarSupport(teamRun.topic),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            teamRun.members.forEach { member ->
                TeamMemberCard(member = member)
            }
            if (teamRun.finalSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldSuccess.copy(alpha = 0.08f),
                    border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Synthesized Output",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                        Text(
                            text = teamRun.finalSummary,
                            style = MaterialTheme.typography.bodySmall.withMyanmarSupport(teamRun.finalSummary)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun TeamMemberCard(member: TeamMemberState) {
    val accent = Color(member.colorHex)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = member.role,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = when (member.status) {
                        TeamMemberStatus.THINKING -> "Running…"
                        TeamMemberStatus.DONE -> if (member.latencyMs > 0) "${member.latencyMs}ms" else "Done"
                        TeamMemberStatus.ERROR -> "Error"
                        TeamMemberStatus.IDLE -> "Queued"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = StudioMonoFamily,
                    color = when (member.status) {
                        TeamMemberStatus.DONE -> EmeraldSuccess
                        TeamMemberStatus.ERROR -> MaterialTheme.colorScheme.error
                        TeamMemberStatus.THINKING -> AmberWarning
                        TeamMemberStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (member.modelLabel.isNotBlank()) {
                Text(
                    text = member.modelLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = StudioMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (member.errorMessage.isNotBlank()) {
                Text(
                    text = member.errorMessage,
                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(member.errorMessage),
                    color = MaterialTheme.colorScheme.error
                )
            } else if (member.output.isNotBlank()) {
                Text(
                    text = member.output,
                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(member.output),
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
