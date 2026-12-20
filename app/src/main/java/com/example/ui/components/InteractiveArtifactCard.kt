package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.InteractiveArtifactField
import com.example.data.model.InteractiveArtifactItem
import com.example.data.model.InteractiveArtifactKind
import com.example.data.model.InteractiveArtifactPayload
import com.example.data.model.LinkedReferenceItem
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import java.util.UUID

private enum class ArtifactItemFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    DONE("Done")
}

@Composable
fun InlineInteractiveWorkspaceCard(
    payload: InteractiveArtifactPayload,
    isRunningAiAction: Boolean,
    onUpdatePayload: (InteractiveArtifactPayload) -> Unit,
    onRunAiAction: (InteractiveArtifactPayload) -> Unit,
    onDuplicate: (InteractiveArtifactPayload) -> Unit,
    onReset: (InteractiveArtifactPayload) -> Unit,
    onCopySummary: (String) -> Unit,
    onOpenSplitWorkspace: (() -> Unit)? = null
) {
    var openFullscreen by remember { mutableStateOf(false) }

    ClaySurface(
        cornerRadius = 16.dp,
        accentColor = MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interactive_workspace_card_${payload.id}")
    ) {
        InteractiveWorkspaceBody(
            payload = payload,
            isRunningAiAction = isRunningAiAction,
            isFullscreen = false,
            onOpenFullscreen = onOpenSplitWorkspace ?: { openFullscreen = true },
            onUpdatePayload = onUpdatePayload,
            onRunAiAction = onRunAiAction,
            onDuplicate = onDuplicate,
            onReset = onReset,
            onCopySummary = onCopySummary
        )
    }

    if (openFullscreen) {
        InteractiveWorkspaceFullDialog(
            payload = payload,
            isRunningAiAction = isRunningAiAction,
            onDismiss = { openFullscreen = false },
            onUpdatePayload = onUpdatePayload,
            onRunAiAction = onRunAiAction,
            onDuplicate = onDuplicate,
            onReset = onReset,
            onCopySummary = onCopySummary
        )
    }
}

@Composable
fun LiveWorkspaceSplitPanel(
    payload: InteractiveArtifactPayload,
    isRunningAiAction: Boolean,
    onClosePanel: () -> Unit,
    onUpdatePayload: (InteractiveArtifactPayload) -> Unit,
    onRunAiAction: (InteractiveArtifactPayload) -> Unit,
    onDuplicate: (InteractiveArtifactPayload) -> Unit,
    onReset: (InteractiveArtifactPayload) -> Unit,
    onCopySummary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var openFullscreen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier.testTag("live_workspace_split_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EmeraldSuccess.copy(alpha = 0.16f),
                        border = BorderStroke(0.6.dp, EmeraldSuccess.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = payload.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = EditorialSerifFamily)
                            .withMyanmarSupport(payload.title),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { openFullscreen = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand workspace fullscreen",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClosePanel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_live_workspace_panel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Live Workspace side panel",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.7.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                InteractiveWorkspaceBody(
                    payload = payload,
                    isRunningAiAction = isRunningAiAction,
                    isFullscreen = false,
                    onOpenFullscreen = { openFullscreen = true },
                    onUpdatePayload = onUpdatePayload,
                    onRunAiAction = onRunAiAction,
                    onDuplicate = onDuplicate,
                    onReset = onReset,
                    onCopySummary = onCopySummary
                )
            }
        }
    }

    if (openFullscreen) {
        InteractiveWorkspaceFullDialog(
            payload = payload,
            isRunningAiAction = isRunningAiAction,
            onDismiss = { openFullscreen = false },
            onUpdatePayload = onUpdatePayload,
            onRunAiAction = onRunAiAction,
            onDuplicate = onDuplicate,
            onReset = onReset,
            onCopySummary = onCopySummary
        )
    }
}

@Composable
fun InteractiveWorkspaceFullDialog(
    payload: InteractiveArtifactPayload,
    isRunningAiAction: Boolean,
    onDismiss: () -> Unit,
    onUpdatePayload: (InteractiveArtifactPayload) -> Unit,
    onRunAiAction: (InteractiveArtifactPayload) -> Unit,
    onDuplicate: (InteractiveArtifactPayload) -> Unit,
    onReset: (InteractiveArtifactPayload) -> Unit,
    onCopySummary: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = payload.kind.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = payload.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = EditorialSerifFamily),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_fullscreen_artifact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close fullscreen workspace"
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .align(Alignment.CenterHorizontally)
                    ) {
                        InteractiveWorkspaceBody(
                            payload = payload,
                            isRunningAiAction = isRunningAiAction,
                            isFullscreen = true,
                            onOpenFullscreen = {},
                            onUpdatePayload = onUpdatePayload,
                            onRunAiAction = onRunAiAction,
                            onDuplicate = onDuplicate,
                            onReset = onReset,
                            onCopySummary = onCopySummary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveWorkspaceBody(
    payload: InteractiveArtifactPayload,
    isRunningAiAction: Boolean,
    isFullscreen: Boolean,
    onOpenFullscreen: () -> Unit,
    onUpdatePayload: (InteractiveArtifactPayload) -> Unit,
    onRunAiAction: (InteractiveArtifactPayload) -> Unit,
    onDuplicate: (InteractiveArtifactPayload) -> Unit,
    onReset: (InteractiveArtifactPayload) -> Unit,
    onCopySummary: (String) -> Unit
) {
    var activeFilter by remember(payload.id) { mutableStateOf(ArtifactItemFilter.ALL) }
    var newItemTitle by remember(payload.id) { mutableStateOf("") }
    var copiedFeedback by remember(payload.id) { mutableStateOf(false) }
    var makeCodeTab by remember(payload.id) { mutableStateOf(0) } // 0 = Preview, 1 = Code
    var previewReloadToken by remember(payload.id) { mutableStateOf(0) }

    val isCodeApp = payload.kind == InteractiveArtifactKind.CODE_APP
    val isQuiz = payload.kind == InteractiveArtifactKind.QUIZ
    val doneCount = remember(payload.items, isQuiz) {
        if (isQuiz) {
            payload.items.count { it.selectedOption.isNotBlank() }
        } else {
            payload.items.count { it.completed }
        }
    }
    val totalCount = payload.items.size
    val filteredItems = remember(payload.items, activeFilter, isQuiz) {
        when (activeFilter) {
            ArtifactItemFilter.ALL -> payload.items
            ArtifactItemFilter.OPEN -> payload.items.filter {
                if (isQuiz) it.selectedOption.isBlank() else !it.completed
            }
            ArtifactItemFilter.DONE -> payload.items.filter {
                if (isQuiz) it.selectedOption.isNotBlank() else it.completed
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = payload.kind.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    if (totalCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (doneCount == totalCount) {
                                EmeraldSuccess.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                0.5.dp,
                                if (doneCount == totalCount) EmeraldSuccess.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Text(
                                text = "$doneCount/$totalCount Done",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (doneCount == totalCount) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (!isFullscreen) {
                    Text(
                        text = payload.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = EditorialSerifFamily)
                            .withMyanmarSupport(payload.title),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (payload.subtitle.isNotBlank()) {
                    Text(
                        text = payload.subtitle,
                        style = MaterialTheme.typography.bodySmall.withMyanmarSupport(payload.subtitle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isFullscreen) {
                IconButton(
                    onClick = onOpenFullscreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("expand_artifact_${payload.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Open fullscreen interactive view",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // MakeCode Live WebView Preview + TSX Code Inspector
        if (isCodeApp) {
            MakeCodeAppPreviewAndCodeSection(
                payload = payload,
                selectedTab = makeCodeTab,
                onSelectTab = { makeCodeTab = it },
                reloadToken = previewReloadToken,
                onReloadPreview = { previewReloadToken++ },
                isFullscreen = isFullscreen,
                onCopyCode = {
                    if (payload.sourceCode.isNotBlank()) {
                        onCopySummary(payload.sourceCode)
                        copiedFeedback = true
                    }
                }
            )
        }

        // Compact Filter Pills
        if (!isCodeApp && payload.items.size >= 3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArtifactItemFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        ArtifactItemFilter.ALL -> totalCount
                        ArtifactItemFilter.OPEN -> totalCount - doneCount
                        ArtifactItemFilter.DONE -> doneCount
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text("${filter.label} ($count)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("artifact_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Interactive Items List
        if (!isCodeApp && payload.items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (filteredItems.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No ${activeFilter.label.lowercase()} items right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    filteredItems.forEach { item ->
                        if (isQuiz && item.options.isNotEmpty()) {
                            QuizInteractiveItemRow(
                                item = item,
                                onSelectOption = { chosen ->
                                    val updated = payload.copy(
                                        items = payload.items.map {
                                            if (it.id == item.id) {
                                                it.copy(
                                                    selectedOption = chosen,
                                                    completed = chosen == it.correctOption || it.correctOption.isBlank()
                                                )
                                            } else it
                                        }
                                    )
                                    onUpdatePayload(updated)
                                }
                            )
                        } else {
                            CheckableInteractiveItemRow(
                                item = item,
                                onToggle = {
                                    val updated = payload.copy(
                                        items = payload.items.map {
                                            if (it.id == item.id) it.copy(completed = !it.completed) else it
                                        }
                                    )
                                    onUpdatePayload(updated)
                                },
                                onDelete = if (payload.items.size > 1) {
                                    {
                                        val updated = payload.copy(
                                            items = payload.items.filterNot { it.id == item.id }
                                        )
                                        onUpdatePayload(updated)
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }

        // Inline Add-Item Row for Checklist / Tracker / Planner / Workspace
        if (!isCodeApp && !isQuiz && payload.kind != InteractiveArtifactKind.FORM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newItemTitle,
                    onValueChange = { newItemTitle = it },
                    placeholder = { Text("Add new item...", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("artifact_add_item_input_${payload.id}")
                )
                Surface(
                    onClick = {
                        val trimmed = newItemTitle.trim()
                        if (trimmed.isNotEmpty()) {
                            val newItem = InteractiveArtifactItem(
                                id = "item_${UUID.randomUUID().toString().take(6)}",
                                title = trimmed,
                                tag = "Added"
                            )
                            onUpdatePayload(payload.copy(items = payload.items + newItem))
                            newItemTitle = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("artifact_add_item_button_${payload.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add item",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        // Editable Form / Draft Fields
        if (payload.fields.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                payload.fields.forEach { field ->
                    EditableArtifactFieldBox(
                        field = field,
                        onValueChange = { nextVal ->
                            val updated = payload.copy(
                                fields = payload.fields.map {
                                    if (it.id == field.id) it.copy(value = nextVal) else it
                                }
                            )
                            onUpdatePayload(updated)
                        }
                    )
                }
            }
        }

        // Live In-Card AI Output Panel
        AnimatedVisibility(visible = payload.lastAiOutput.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "AI Workspace Insight",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = payload.lastAiOutput,
                        style = MaterialTheme.typography.bodySmall.withMyanmarSupport(payload.lastAiOutput),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )

        // Primary AI Action + Utility Strip
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onRunAiAction(payload) },
                enabled = !isRunningAiAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("artifact_ai_action_button_${payload.id}")
            ) {
                if (isRunningAiAction) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Running AI Check…")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = payload.aiActionLabel.ifBlank { "AI Summarize & Next Step" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onDuplicate(payload) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("artifact_duplicate_button_${payload.id}")
                ) {
                    Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Duplicate")
                }
                OutlinedButton(
                    onClick = { onReset(payload) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("artifact_reset_button_${payload.id}")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset")
                }
                OutlinedButton(
                    onClick = {
                        val summary = buildArtifactSummaryText(payload)
                        onCopySummary(summary)
                        copiedFeedback = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("artifact_copy_button_${payload.id}")
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (copiedFeedback) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (copiedFeedback) "Copied" else if (isCodeApp) "Copy Code" else "Copy Summary"
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MakeCodeAppPreviewAndCodeSection(
    payload: InteractiveArtifactPayload,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    reloadToken: Int,
    onReloadPreview: () -> Unit,
    isFullscreen: Boolean,
    onCopyCode: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Metadata chips (stack, scrape source, E2B / Vercel status)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (payload.stackLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = payload.stackLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (payload.scrapeSourceUrl.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EmeraldSuccess.copy(alpha = 0.13f),
                    border = BorderStroke(0.5.dp, EmeraldSuccess.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Firecrawl Grounded",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (payload.sandboxStatus.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
                ) {
                    Text(
                        text = payload.sandboxStatus,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Preview | Code switcher + reload button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    label = { Text("Live Preview", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("makecode_tab_preview_${payload.id}")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    label = { Text("Source Code", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("makecode_tab_code_${payload.id}")
                )
            }
            if (selectedTab == 0) {
                IconButton(
                    onClick = onReloadPreview,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reload MakeCode preview",
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onCopyCode,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy MakeCode source code",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val viewportHeight = if (isFullscreen) 500.dp else 360.dp
        if (selectedTab == 0 && payload.previewHtml.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0B0E14),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("makecode_webview_${payload.id}")
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = WebViewClient()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            setBackgroundColor(android.graphics.Color.parseColor("#0B0E14"))
                            loadDataWithBaseURL(
                                "https://firechat.local/",
                                payload.previewHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    update = { webView ->
                        val tagSignature = "${payload.updatedAtMs}:$reloadToken"
                        if (webView.tag != tagSignature) {
                            webView.tag = tagSignature
                            webView.loadDataWithBaseURL(
                                "https://firechat.local/",
                                payload.previewHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF141312),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = viewportHeight)
                    .testTag("makecode_source_${payload.id}")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = payload.sourceCode.ifBlank { payload.previewHtml },
                        fontFamily = StudioMonoFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFEDEAE4)
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckableInteractiveItemRow(
    item: InteractiveArtifactItem,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        color = if (item.completed) {
            EmeraldSuccess.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            0.7.dp,
            if (item.completed) EmeraldSuccess.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("artifact_item_row_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (item.completed) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = if (item.completed) "Completed" else "Pending",
                tint = if (item.completed) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                    ).withMyanmarSupport(item.title),
                    color = if (item.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (item.completed) FontWeight.Normal else FontWeight.Medium
                )
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall.withMyanmarSupport(item.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (item.tag.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = item.tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove item",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizInteractiveItemRow(
    item: InteractiveArtifactItem,
    onSelectOption: (String) -> Unit
) {
    val hasAnswered = item.selectedOption.isNotBlank()
    val hasAnswerKey = item.correctOption.isNotBlank()
    val isCorrect = hasAnswered && hasAnswerKey &&
        item.selectedOption.equals(item.correctOption, ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            when {
                !hasAnswered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                isCorrect || !hasAnswerKey -> EmeraldSuccess.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artifact_quiz_row_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(item.title),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item.options.forEach { option ->
                    val selected = item.selectedOption == option
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectOption(option) },
                        label = { Text(option, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }
            if (hasAnswered && hasAnswerKey) {
                Text(
                    text = if (isCorrect) "✓ Correct!" else "Selected: ${item.selectedOption} · Answer: ${item.correctOption}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCorrect) EmeraldSuccess else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun EditableArtifactFieldBox(
    field: InteractiveArtifactField,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = field.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = field.value,
            onValueChange = onValueChange,
            placeholder = {
                if (field.placeholder.isNotBlank()) {
                    Text(field.placeholder, style = MaterialTheme.typography.bodySmall)
                }
            },
            singleLine = !field.multiline,
            minLines = if (field.multiline) 2 else 1,
            maxLines = if (field.multiline) 6 else 1,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("artifact_field_${field.id}")
        )
    }
}

@Composable
fun InlineLinkedItemsStrip(
    items: List<LinkedReferenceItem>,
    onSelectAction: (String) -> Unit
) {
    if (items.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("linked_items_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Linked Next Steps",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { link ->
                Surface(
                    onClick = { onSelectAction(link.actionPrompt.ifBlank { link.title }) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .widthIn(min = 160.dp, max = 240.dp)
                        .heightIn(min = 48.dp)
                        .testTag("linked_item_card_${link.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (link.statusBadge.isNotBlank()) {
                                Text(
                                    text = link.statusBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = link.title,
                                style = MaterialTheme.typography.labelMedium.withMyanmarSupport(link.title),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (link.subtitle.isNotBlank()) {
                                Text(
                                    text = link.subtitle,
                                    style = MaterialTheme.typography.bodySmall.withMyanmarSupport(link.subtitle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Run ${link.title}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun buildArtifactSummaryText(payload: InteractiveArtifactPayload): String = buildString {
    if (payload.kind == InteractiveArtifactKind.CODE_APP && payload.sourceCode.isNotBlank()) {
        return payload.sourceCode
    }
    appendLine("${payload.title} (${payload.kind.badgeLabel})")
    if (payload.subtitle.isNotBlank()) appendLine(payload.subtitle)
    if (payload.items.isNotEmpty()) {
        appendLine()
        payload.items.forEach { item ->
            val mark = if (item.completed) "✓" else "○"
            val choice = if (item.selectedOption.isNotBlank()) " [${item.selectedOption}]" else ""
            appendLine("$mark ${item.title}$choice")
        }
    }
    if (payload.fields.any { it.value.isNotBlank() }) {
        appendLine()
        payload.fields.filter { it.value.isNotBlank() }.forEach { f ->
            appendLine("${f.label}: ${f.value}")
        }
    }
    if (payload.lastAiOutput.isNotBlank()) {
        appendLine()
        appendLine("AI Note: ${payload.lastAiOutput}")
    }
}.trim()
