package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.core.LiveCallCameraState
import com.example.data.model.ChatTierMode
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import kotlinx.coroutines.delay

@Composable
fun LiveVoiceOverlay(
    isListening: Boolean,
    isSpeaking: Boolean,
    isTaskRunning: Boolean = false,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = true,
    activeExecutionTier: ChatTierMode = ChatTierMode.PRO_CHAT,
    rmsLevel: Float,
    partialTranscript: String,
    streamingReply: String?,
    lastReplyText: String = "",
    voiceLanguageCode: String,
    voiceError: String?,
    cameraState: LiveCallCameraState = LiveCallCameraState(),
    onSelectLanguage: (String) -> Unit,
    onSelectExecutionTier: (ChatTierMode) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onToggleCamera: (Boolean) -> Unit = {},
    onFlipCamera: () -> Unit = {},
    onToggleDualPip: () -> Unit = {},
    onInspectCameraFrame: (Bitmap) -> Unit = {},
    onCameraError: (String) -> Unit = {},
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onInterruptAndSteer: () -> Unit = {},
    onRetryLastTurn: () -> Unit = onStartListening,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var elapsedSec by remember { mutableIntStateOf(0) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraPermissionMessage = null
            onToggleCamera(true)
        } else {
            cameraPermissionMessage = "Camera permission is needed only to show Live Camera inside /livecall."
            onToggleCamera(false)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSec += 1
        }
    }

    val formattedDuration = remember(elapsedSec) {
        val m = elapsedSec / 60
        val s = elapsedSec % 60
        "%02d:%02d".format(m, s)
    }

    val animatedRms by animateFloatAsState(
        targetValue = when {
            isMuted -> 0.08f
            isListening -> rmsLevel.coerceIn(0.18f, 1f)
            isSpeaking -> 0.72f
            isTaskRunning -> 0.45f
            else -> 0.14f
        },
        animationSpec = tween(110),
        label = "live_call_rms"
    )

    val pulseTransition = rememberInfiniteTransition(label = "call_orb_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    val orbPrimaryColor = when {
        !voiceError.isNullOrBlank() -> Color(0xFFEF4444)
        cameraState.isInspectingFrame -> Color(0xFF38BDF8)
        isMuted -> Color(0xFF64748B)
        isSpeaking -> Color(0xFF10B981)
        isTaskRunning -> Color(0xFF38BDF8)
        isListening -> Color(0xFFD97757)
        else -> Color(0xFF818CF8)
    }

    val bilingualStatus = when {
        !voiceError.isNullOrBlank() -> "ချိတ်ဆက်မှု အမှား / Voice Error"
        cameraState.isInspectingFrame -> "မြင်ကွင်းကို ကြည့်ရှုနေသည်... / Inspecting Camera..."
        isMuted -> "မိုက်ပိတ်ထားသည် / Microphone Muted"
        isListening -> "နားထောင်နေသည်... / Hands-Free Listening"
        isTaskRunning -> "စဉ်းစားနေသည်... / Preparing Burmese Voice..."
        isSpeaking -> "မြန်မာအသံဖြင့် ပြောနေသည်... / Speaking Burmese..."
        else -> "မြန်မာအသံ ခေါ်ဆိုမှု / Hands-Free Active"
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0A0C10),
                            Color(0xFF10131C),
                            Color(0xFF090B0F)
                        )
                    )
                )
                .safeDrawingPadding()
                .testTag("live_voice_full_screen")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Call Header: Firechat ai brand + Call Timer + Tier pills
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            StarburstFlameEmblem(size = 24.dp)
                            Column {
                                Text(
                                    text = "Firechat ai",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (cameraState.cameraEnabled) "Live Voice & Camera · မြန်မာ" else "Live Call · Hands-Free မြန်မာ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF1B202C),
                            border = BorderStroke(1.dp, orbPrimaryColor.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Canvas(modifier = Modifier.size(8.dp)) {
                                    drawCircle(color = orbPrimaryColor)
                                }
                                Text(
                                    text = formattedDuration,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = StudioMonoFamily,
                                    color = Color.White,
                                    modifier = Modifier.testTag("live_call_timer")
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = activeExecutionTier == ChatTierMode.LOW_CHAT,
                            onClick = { onSelectExecutionTier(ChatTierMode.LOW_CHAT) },
                            leadingIcon = {
                                Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Fast Call") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF10B981).copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                                labelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.testTag("voice_tier_flash")
                        )
                        FilterChip(
                            selected = activeExecutionTier == ChatTierMode.PRO_CHAT,
                            onClick = { onSelectExecutionTier(ChatTierMode.PRO_CHAT) },
                            leadingIcon = {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Pro Voice") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFD97757).copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                                labelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.testTag("voice_tier_pro")
                        )
                    }
                }

                // Center: Live Camera Preview (when enabled) + Reactive Orb & Hands-Free Loop Status
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (cameraState.cameraEnabled && hasCameraPermission) {
                        LiveCameraPreviewPane(
                            lensFacingFront = cameraState.lensFacingFront,
                            supportsConcurrentDual = cameraState.supportsConcurrentDual,
                            dualPipEnabled = cameraState.dualPipEnabled,
                            isInspecting = cameraState.isInspectingFrame,
                            lastInspectedSummary = cameraState.lastInspectedSummary,
                            onFlipCamera = onFlipCamera,
                            onToggleDualPip = onToggleDualPip,
                            onInspectBitmap = onInspectCameraFrame,
                            onCameraError = onCameraError,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(164.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val outerRadius = (size.minDimension / 2f) * (0.76f + animatedRms * 0.24f) * pulseScale
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            orbPrimaryColor.copy(alpha = 0.38f),
                                            orbPrimaryColor.copy(alpha = 0.12f),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = outerRadius.coerceAtMost(size.minDimension / 2f)
                                )
                                drawCircle(
                                    color = orbPrimaryColor.copy(alpha = 0.20f),
                                    radius = (size.minDimension * 0.34f) * (0.94f + animatedRms * 0.12f)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF161A23),
                                border = BorderStroke(2.dp, orbPrimaryColor.copy(alpha = 0.78f)),
                                modifier = Modifier.size(88.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    StarburstFlameEmblem(size = 42.dp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Live Reactive Audio Waveform
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(36.dp)
                    ) {
                        val barCount = 21
                        val gap = 6.dp.toPx()
                        val totalGap = gap * (barCount - 1)
                        val barW = ((size.width - totalGap) / barCount).coerceAtLeast(3.5f)
                        val midY = size.height / 2f
                        for (i in 0 until barCount) {
                            val centerWeight = 1f - kotlin.math.abs(i - barCount / 2) / (barCount / 2f + 1f)
                            val h = (size.height * (0.14f + animatedRms * 0.84f * centerWeight))
                                .coerceIn(6f, size.height)
                            val x = i * (barW + gap)
                            drawRoundRect(
                                color = orbPrimaryColor.copy(alpha = 0.88f),
                                topLeft = Offset(x, midY - h / 2f),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = bilingualStatus,
                        style = MaterialTheme.typography.titleMedium.withMyanmarSupport(bilingualStatus),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("live_call_status_label")
                    )

                    if (!cameraPermissionMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = cameraPermissionMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A),
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!voiceError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF2B1215),
                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = voiceError,
                                    style = MaterialTheme.typography.bodyMedium.withMyanmarSupport(voiceError),
                                    color = Color(0xFFFCA5A5),
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRetryLastTurn,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFEF4444),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("live_call_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    if (isTaskRunning || isSpeaking) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onInterruptAndSteer,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color(0xFFD97757).copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("voice_interrupt_steer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PanTool,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ကြားဖြတ်ပြောမည် / Interrupt")
                        }
                    }
                }

                // Bottom Phone Controls: Mute · Speaker · Camera · Talk · End Call (all >= 48dp)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlPillButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMuted) "Unmute" else "Mute",
                            active = isMuted,
                            activeColor = Color(0xFFEF4444),
                            onClick = onToggleMute,
                            testTag = "live_call_mute_button"
                        )

                        CallControlPillButton(
                            icon = if (isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.Hearing,
                            label = if (isSpeakerOn) "Speaker" else "Earpiece",
                            active = isSpeakerOn,
                            activeColor = Color(0xFF10B981),
                            onClick = onToggleSpeaker,
                            testTag = "live_call_speaker_button"
                        )

                        CallControlPillButton(
                            icon = if (cameraState.cameraEnabled && hasCameraPermission) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            label = if (cameraState.cameraEnabled && hasCameraPermission) "Cam On" else "Camera",
                            active = cameraState.cameraEnabled && hasCameraPermission,
                            activeColor = Color(0xFF38BDF8),
                            onClick = {
                                if (cameraState.cameraEnabled) {
                                    onToggleCamera(false)
                                } else if (hasCameraPermission) {
                                    cameraPermissionMessage = null
                                    onToggleCamera(true)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            testTag = "live_call_camera_toggle_button"
                        )

                        CallControlPillButton(
                            icon = Icons.Rounded.GraphicEq,
                            label = if (isListening) "Listening" else "Talk",
                            active = isListening,
                            activeColor = Color(0xFFD97757),
                            onClick = {
                                when {
                                    isSpeaking || isTaskRunning -> onInterruptAndSteer()
                                    isListening -> onStopListening()
                                    else -> onStartListening()
                                }
                            },
                            testTag = "voice_mic_primary_button"
                        )
                    }

                    Surface(
                        onClick = onClose,
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFDC2626),
                        modifier = Modifier
                            .height(54.dp)
                            .widthIn(min = 176.dp)
                            .testTag("live_call_end_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "End Live Call",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "End Call",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) activeColor.copy(alpha = 0.24f) else Color(0xFF1A1F2B),
            border = BorderStroke(
                1.dp,
                if (active) activeColor.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f)
            ),
            modifier = Modifier
                .size(52.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color.White else Color(0xFFCBD5E1),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else Color(0xFF94A3B8)
        )
    }
}
