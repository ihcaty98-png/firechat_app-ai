package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import com.example.R
import com.example.data.model.AiProvider
import com.example.data.model.AspectRatioOption
import com.example.data.model.BurmeseVoiceProfile
import com.example.data.model.ChatTierMode
import com.example.data.model.PdfVisualStyle
import com.example.data.model.StudioMode
import com.example.data.model.StudioSpecialtyMode
import com.example.media.CameraMotionStyle
import com.example.ui.theme.withMyanmarSupport
import com.example.ui.viewmodel.PendingAttachment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedChatboxBar(
    inputText: String,
    onInputTextChange: (String) -> Unit,
    selectedTierMode: ChatTierMode,
    onSelectTierMode: (ChatTierMode) -> Unit,
    selectedSpecialtyMode: StudioSpecialtyMode = StudioSpecialtyMode.NONE,
    onSelectSpecialtyMode: (StudioSpecialtyMode) -> Unit = {},
    allowProChat: Boolean = true,
    allowMakeCode: Boolean = true,
    selectedMode: StudioMode,
    onSelectMode: (StudioMode) -> Unit,
    selectedProvider: AiProvider,
    selectedModelId: String,
    onSelectProviderAndModel: (AiProvider, String) -> Unit,
    onOpenApiKeyModal: () -> Unit,
    selectedVoice: BurmeseVoiceProfile,
    onSelectVoice: (BurmeseVoiceProfile) -> Unit,
    selectedAspectRatio: AspectRatioOption,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    selectedMotionStyle: CameraMotionStyle,
    onSelectMotionStyle: (CameraMotionStyle) -> Unit,
    selectedPdfStyle: PdfVisualStyle,
    onSelectPdfStyle: (PdfVisualStyle) -> Unit,
    pendingAttachments: List<PendingAttachment>,
    onRemoveAttachmentAt: (Int) -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit = {},
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onPickDocument: () -> Unit,
    onAttachUrl: (String) -> Unit,
    onVoiceDictationClick: () -> Unit,
    onLiveVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    isBusy: Boolean,
    isMicListening: Boolean,
    modifier: Modifier = Modifier
) {
    var showAttachMenu by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var sendPulseCounter by remember { mutableIntStateOf(0) }

    val triggerSend = {
        sendPulseCounter++
        onSendClick()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PixelCompanionStrip(
                inputLength = inputText.length,
                sendPulse = sendPulseCounter,
                isBusy = isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 2.dp)
                    .testTag("pixel_companion_strip")
            )
            val composerTransition = rememberInfiniteTransition(label = "composer_ambient_glow")
            val glowSweep by composerTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = if (isBusy || isMicListening) 2400 else 5200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "glow_sweep"
            )
            val hasTextOrFocus = inputText.isNotBlank() || pendingAttachments.isNotEmpty() || isBusy
            val composerBorderBrush = Brush.horizontalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.outline.copy(alpha = if (hasTextOrFocus) 0.55f else 0.38f),
                    Color(0xFFE07A5F).copy(alpha = (if (hasTextOrFocus) 0.58f else 0.34f) + 0.25f * glowSweep),
                    Color(0xFFF59E0B).copy(alpha = (if (hasTextOrFocus) 0.50f else 0.28f) + 0.22f * (1f - glowSweep)),
                    Color(0xFF38BDF8).copy(alpha = (if (hasTextOrFocus) 0.52f else 0.30f) + 0.24f * glowSweep),
                    MaterialTheme.colorScheme.outline.copy(alpha = if (hasTextOrFocus) 0.55f else 0.38f)
                )
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 10.dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, composerBorderBrush),
                tonalElevation = 2.dp,
                shadowElevation = if (hasTextOrFocus) 8.dp else 4.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Subtle animated ambient edge light strip along top edge of capsule
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp)
                            .height(1.8.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFD97757).copy(alpha = 0.52f + 0.34f * glowSweep),
                                        Color(0xFFFBBF24).copy(alpha = 0.65f),
                                        Color(0xFF38BDF8).copy(alpha = 0.52f + 0.34f * (1f - glowSweep)),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        // Attached media & document preview chips
                        AnimatedVisibility(visible = pendingAttachments.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pendingAttachments.forEachIndexed { idx, att ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 8.dp, top = 5.dp, bottom = 5.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (att.previewBitmap != null) {
                                                Image(
                                                    bitmap = att.previewBitmap.asImageBitmap(),
                                                    contentDescription = "Attached photo ${idx + 1}",
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(RoundedCornerShape(8.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                val linkPlatform = att.linkUrl?.lowercase().orEmpty()
                                                when {
                                                    att.type == "LINK" && "tiktok" in linkPlatform -> {
                                                        BrandLogoImage(
                                                            resId = R.drawable.ic_brand_tiktok,
                                                            contentDescription = "TikTok",
                                                            size = 22.dp
                                                        )
                                                    }
                                                    att.type == "LINK" && ("youtube" in linkPlatform || "youtu.be" in linkPlatform) -> {
                                                        BrandLogoImage(
                                                            resId = R.drawable.ic_brand_youtube,
                                                            contentDescription = "YouTube",
                                                            size = 22.dp
                                                        )
                                                    }
                                                    else -> {
                                                        Icon(
                                                            imageVector = when (att.type) {
                                                                "LINK" -> Icons.Rounded.Link
                                                                "VIDEO" -> Icons.Rounded.VideoLibrary
                                                                "DOCUMENT" -> Icons.Rounded.Description
                                                                else -> Icons.Rounded.AudioFile
                                                            },
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = if (att.type == "IMAGE") "Photo ${idx + 1}" else att.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val sub = att.linkUrl ?: when {
                                                    att.type == "IMAGE" && idx == 0 -> "Subject"
                                                    att.type == "IMAGE" -> "Ref"
                                                    att.type == "DOCUMENT" -> {
                                                        val extUpper = att.label.substringAfterLast('.', "FILE").uppercase()
                                                        val kb = ((att.localFile?.length() ?: 0L) / 1024L).coerceAtLeast(1L)
                                                        "$extUpper · ${kb}KB"
                                                    }
                                                    else -> ""
                                                }
                                                if (sub.isNotBlank()) {
                                                    Text(
                                                        text = sub,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onRemoveAttachmentAt(idx) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove attachment",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Ultra-Clean 100% Tool-Free Capsule Row: [Attach +]  [1-6 Line Input]  [Live Voice] [Send/Stop]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Left: Single minimal Attach circular button
                            Box(modifier = Modifier.padding(bottom = 2.dp)) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { showAttachMenu = true }
                                        .testTag("attach_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            0.8.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Attach photos, videos, files, or video URL",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { showAttachMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Attach Files (PDF, DOCX, XLSX, MD, ZIP)") },
                                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickDocument()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Upload Photo (up to 2)") },
                                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickPhoto()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Take Photo (Camera)") },
                                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            onTakePhoto()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Upload Video") },
                                        leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickVideo()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Upload Audio") },
                                        leadingIcon = { Icon(Icons.Rounded.AudioFile, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickAudio()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Paste Video Link (TikTok, YT, FB, X)") },
                                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            showUrlDialog = true
                                        }
                                    )
                                }
                            }

                            // Center: Auto-resizing text input (1 to 6 lines)
                            TextField(
                                value = inputText,
                                onValueChange = onInputTextChange,
                                placeholder = {
                                    Text(
                                        text = when {
                                            pendingAttachments.any { it.type == "DOCUMENT" } ->
                                                "Ask about your attached file(s)..."
                                            pendingAttachments.any { it.type == "IMAGE" } ->
                                                "Ask about photo or type /Acetate..."
                                            else ->
                                                "Message Firechat ai..."
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent
                                ),
                                textStyle = MaterialTheme.typography.bodyLarge.withMyanmarSupport(inputText),
                                minLines = 1,
                                maxLines = 6,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (!isBusy && (inputText.isNotBlank() || pendingAttachments.isNotEmpty())) {
                                            triggerSend()
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp, max = 160.dp)
                                    .testTag("chat_input_field")
                            )

                            // Right: Minimal Live Voice + Send/Stop morph button
                            Row(
                                modifier = Modifier.padding(bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { onLiveVoiceClick() }
                                        .testTag("live_voice_waveform_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF10B981).copy(alpha = 0.14f),
                                        border = BorderStroke(0.9.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = "Live two-way Burmese voice call",
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }

                                val canSend = inputText.isNotBlank() || pendingAttachments.isNotEmpty()
                                if (isBusy && !canSend) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { onStopClick() }
                                            .testTag("stop_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Stop,
                                                    contentDescription = "Stop active response",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    if (isBusy) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .clickable { onStopClick() }
                                                .testTag("stop_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Stop,
                                                        contentDescription = "Stop active response",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable(enabled = canSend) { triggerSend() }
                                            .testTag("send_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (canSend) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = if (isBusy) "Steer active task" else "Send message",
                                                    tint = if (canSend) MaterialTheme.colorScheme.surface
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrandLogoImage(resId = R.drawable.ic_brand_tiktok, contentDescription = "TikTok", size = 22.dp)
                    BrandLogoImage(resId = R.drawable.ic_brand_youtube, contentDescription = "YouTube", size = 22.dp)
                    Text("Import Video Link")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a TikTok, YouTube, Facebook, Instagram Reels, X, or direct MP4 URL to download & recap.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://www.tiktok.com/@...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAttachUrl(urlInput)
                        urlInput = ""
                        showUrlDialog = false
                    }
                ) { Text("Attach Link") }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PixelCompanionStrip(
    inputLength: Int,
    sendPulse: Int,
    isBusy: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "pixel_companions")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isBusy) 1200 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "companion_phase"
    )
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current

    var userDragOffsetPx by remember { mutableFloatStateOf(0f) }
    var idlePatrolFraction by remember { mutableFloatStateOf(0.06f) }
    var facingRight by remember { mutableStateOf(true) }
    var sendSprintBoost by remember { mutableStateOf(false) }

    LaunchedEffect(isBusy) {
        var dir = 1f
        while (true) {
            val step = if (isBusy) 0.022f else 0.0085f
            val next = idlePatrolFraction + dir * step
            when {
                next >= 0.72f -> {
                    idlePatrolFraction = 0.72f
                    dir = -1f
                    facingRight = false
                    delay(420L)
                }
                next <= 0.04f -> {
                    idlePatrolFraction = 0.04f
                    dir = 1f
                    facingRight = true
                    delay(420L)
                }
                else -> {
                    idlePatrolFraction = next
                    facingRight = dir > 0f
                }
            }
            delay(if (isBusy) 42L else 70L)
        }
    }

    LaunchedEffect(sendPulse) {
        if (sendPulse > 0) {
            facingRight = true
            sendSprintBoost = true
            delay(750)
            sendSprintBoost = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(160f)
        val groupWidthPx = with(density) { 118.dp.toPx() }
        val maxOffsetPx = (trackWidthPx - groupWidthPx).coerceAtLeast(0f)

        val typingRatio = (inputLength.coerceIn(0, 64) / 64f)
        val typingOffsetPx = typingRatio * (maxOffsetPx * 0.45f)
        val patrolOffsetPx = idlePatrolFraction * (maxOffsetPx * 0.45f)
        val sprintOffsetPx = if (sendSprintBoost) maxOffsetPx * 0.25f else 0f

        val targetOffsetPx = (userDragOffsetPx + patrolOffsetPx + typingOffsetPx + sprintOffsetPx)
            .coerceIn(0f, maxOffsetPx)

        val animatedOffsetPx by animateFloatAsState(
            targetValue = targetOffsetPx,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "companion_walk_x"
        )

        val isMoving = true
        val stridePhase = sin(phase * if (isBusy || sendSprintBoost || inputLength > 0) 7f else 4.5f) > 0f

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(maxOffsetPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (abs(dragAmount.x) > 0.5f) {
                            facingRight = dragAmount.x >= 0f
                        }
                        userDragOffsetPx = (userDragOffsetPx + dragAmount.x)
                            .coerceIn(-(patrolOffsetPx + typingOffsetPx), maxOffsetPx - (patrolOffsetPx + typingOffsetPx))
                    }
                }
        ) {
            val px = (size.height / 10f).coerceAtLeast(1.8f)
            val blink = sin(phase * 1.5f) > 0.94f

            fun drawPixelSprite(
                grid: List<String>,
                originX: Float,
                bobY: Float,
                palette: Map<Char, Color>,
                flipX: Boolean = !facingRight
            ) {
                for (r in grid.indices) {
                    val row = grid[r]
                    val cols = row.length
                    for (c in 0 until cols) {
                        val color = palette[row[c]] ?: continue
                        val drawCol = if (flipX) (cols - 1 - c) else c
                        drawRect(
                            color = color,
                            topLeft = Offset(originX + drawCol * px, bobY + r * px),
                            size = Size(px + 0.35f, px + 0.35f)
                        )
                    }
                }
            }

            val baseX = animatedOffsetPx

            // 1. Mini Pixel Robot (walks with animated stride)
            val bobRobot = ((sin(phase * if (isMoving) 3f else 1f) + 1f) * 0.5f) * (if (isMoving) 2.5f else 1.1f)
            val robotEye = if (blink) Color(0xFF262320) else if (isBusy) Color(0xFFFDE047) else Color(0xFF38BDF8)
            val robotLegs = if (isMoving && stridePhase) ".B....B." else "..B..B.."
            drawPixelSprite(
                grid = listOf(
                    "...AA...",
                    "..BBBB..",
                    ".BEEEEB.",
                    ".BEVVEB.",
                    ".BBBBBB.",
                    robotLegs
                ),
                originX = baseX,
                bobY = 4f - bobRobot,
                palette = mapOf(
                    'A' to if (isBusy) Color(0xFFFBBF24) else accent,
                    'B' to accent,
                    'E' to Color(0xFF1F1C19),
                    'V' to robotEye
                )
            )

            // 2. Cute Pixel Cat
            val bobCat = ((sin(phase * if (isMoving) 3f else 1f + 1.4f) + 1f) * 0.5f) * (if (isMoving) 2.4f else 1.0f)
            val catEye = if (blink) Color(0xFFF4C983) else Color(0xFF1E1B18)
            val catLegs = if (isMoving && !stridePhase) ".C....C." else "..C..C.."
            drawPixelSprite(
                grid = listOf(
                    ".C....C.",
                    ".CC..CC.",
                    ".CCCCCC.",
                    ".CECCEC.",
                    ".CCPPCC.",
                    catLegs
                ),
                originX = baseX + 26f * (px / 2f),
                bobY = 4f - bobCat,
                palette = mapOf(
                    'C' to Color(0xFFF4C983),
                    'E' to catEye,
                    'P' to Color(0xFFF472B6)
                )
            )

            // 3. Mini Pixel Whale
            val bobWhale = ((sin(phase + 2.8f) + 1f) * 0.5f) * (if (isMoving) 2.2f else 1.0f)
            val spoutColor = if (isBusy && sin(phase * 2f) > 0f) Color(0xFFBAE6FD) else Color(0xFF7DD3FC).copy(alpha = 0.65f)
            drawPixelSprite(
                grid = listOf(
                    "...S.S..",
                    "....S...",
                    ".WWWWW..",
                    "WWEWWWW.",
                    "WWBBBBW.",
                    "..WWWW.."
                ),
                originX = baseX + 52f * (px / 2f),
                bobY = 4f - bobWhale,
                palette = mapOf(
                    'S' to spoutColor,
                    'W' to Color(0xFF38BDF8),
                    'E' to if (blink) Color(0xFF38BDF8) else Color(0xFF0F172A),
                    'B' to Color(0xFFE0F2FE)
                )
            )

            // 4. Glowing Spark Lantern (lead scout)
            val bobSpark = abs(sin(phase + 4.1f)) * (if (isMoving) 2.6f else 1.1f)
            val sparkGlow = if (isBusy || sendSprintBoost) Color(0xFFFEF08A) else Color(0xFFFDE047)
            drawPixelSprite(
                grid = listOf(
                    "...G....",
                    "..GYG...",
                    ".GYFYG..",
                    "..GYG...",
                    "..DDD...",
                    "..DDD..."
                ),
                originX = baseX + 78f * (px / 2f),
                bobY = 4f - bobSpark,
                palette = mapOf(
                    'G' to sparkGlow.copy(alpha = if (isBusy || sendSprintBoost) 0.95f else 0.72f),
                    'Y' to Color(0xFFF59E0B),
                    'F' to Color(0xFFFFFFFF),
                    'D' to Color(0xFF78716C)
                ),
                flipX = false
            )
        }
    }
}

