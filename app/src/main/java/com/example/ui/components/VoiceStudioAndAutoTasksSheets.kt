package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AutoTaskCadence
import com.example.data.model.ScheduledAutoTask
import com.example.data.model.VoiceStudioPreset
import com.example.data.model.VoiceStudioSettings
import com.example.media.WavMicRecorder
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.withMyanmarSupport
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceStudioModalSheet(
    settings: VoiceStudioSettings,
    onUpdateSettings: ((VoiceStudioSettings) -> VoiceStudioSettings) -> Unit,
    onPickReferenceSample: () -> Unit,
    onSaveRecordedSample: (File) -> Unit = {},
    onRecordingError: (String) -> Unit = {},
    onGenerateAudioInChat: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var draftNarration by remember {
        mutableStateOf("မင်္ဂလာပါ — Firechat ai Voice Studio မှ ကြိုဆိုပါတယ်။")
    }
    val micRecorder = remember(context) { WavMicRecorder(context) }
    var isRecordingMic by remember { mutableStateOf(false) }
    var recordElapsedSec by remember { mutableIntStateOf(0) }

    fun beginMicSampleRecording() {
        micRecorder.startRecording()
            .onSuccess {
                recordElapsedSec = 0
                isRecordingMic = true
            }
            .onFailure { err ->
                onRecordingError(err.localizedMessage ?: "Unable to start microphone recording.")
            }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginMicSampleRecording()
        } else {
            onRecordingError("Microphone permission is needed to record a voice cloning sample.")
        }
    }

    LaunchedEffect(isRecordingMic) {
        if (isRecordingMic) {
            while (isRecordingMic) {
                delay(1000L)
                recordElapsedSec += 1
                if (recordElapsedSec >= 45) {
                    isRecordingMic = false
                    micRecorder.stopAndFinalize()
                        .onSuccess { onSaveRecordedSample(it) }
                        .onFailure { onRecordingError(it.localizedMessage ?: "Recording failed") }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecordingMic) {
                micRecorder.cancel()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Voice Studio",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EditorialSerifFamily)
                    )
                    Text(
                        text = "Select voice, pace, reference sample & generate playable speech audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            Text(
                text = "Voice Preset",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceStudioPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = settings.preset == preset,
                        onClick = { onUpdateSettings { it.copy(preset = preset) } },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("voice_preset_${preset.id}")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speaking Pace", style = MaterialTheme.typography.labelMedium)
                    Text(String.format(Locale.US, "%.2fx", settings.pace), style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = settings.pace.coerceIn(0.75f, 1.25f),
                    onValueChange = { next -> onUpdateSettings { it.copy(pace = next) } },
                    valueRange = 0.75f..1.25f
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Expressiveness & Warmth", style = MaterialTheme.typography.labelMedium)
                    Text("${(settings.expressiveness * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = settings.expressiveness.coerceIn(0.15f, 0.95f),
                    onValueChange = { next -> onUpdateSettings { it.copy(expressiveness = next) } },
                    valueRange = 0.15f..0.95f
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speak Replies Automatically",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Attach playable audio & speak chat replies when active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.speakRepliesAutomatically,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(speakRepliesAutomatically = checked) }
                        }
                    )
                }
            }

            OutlinedButton(
                onClick = onPickReferenceSample,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("voice_studio_upload_sample")
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (!settings.referenceSamplePath.isNullOrBlank()) {
                        val base = "Reference Sample: ${File(settings.referenceSamplePath).name}"
                        if (!settings.clonedElevenLabsVoiceId.isNullOrBlank()) "$base · Cloned" else "$base · WAV Ready"
                    } else {
                        "Upload Audio / Video Sample (WAV Auto-Convert)"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    if (isRecordingMic) {
                        isRecordingMic = false
                        micRecorder.stopAndFinalize()
                            .onSuccess { wavFile -> onSaveRecordedSample(wavFile) }
                            .onFailure { err ->
                                onRecordingError(err.localizedMessage ?: "Recording too short.")
                            }
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            beginMicSampleRecording()
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                colors = if (isRecordingMic) {
                    ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                } else {
                    ButtonDefaults.outlinedButtonColors()
                },
                border = if (isRecordingMic) BorderStroke(1.dp, CrimsonError.copy(alpha = 0.7f)) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("voice_studio_record_sample")
            ) {
                Icon(
                    imageVector = if (isRecordingMic) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isRecordingMic) "Stop recording voice sample" else "Record voice sample",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRecordingMic) {
                        String.format(Locale.US, "Stop & Save WAV Sample (00:%02d)", recordElapsedSec)
                    } else {
                        "Record Voice Sample In-App (WAV)"
                    }
                )
            }

            OutlinedTextField(
                value = draftNarration,
                onValueChange = { draftNarration = it },
                label = { Text("Script or text to synthesize") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.withMyanmarSupport(draftNarration),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_studio_script_input")
            )

            Button(
                onClick = {
                    onGenerateAudioInChat(draftNarration)
                    onDismiss()
                },
                enabled = draftNarration.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("voice_studio_generate_button")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate Playable Voice Audio")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledAutoTasksSheet(
    tasks: List<ScheduledAutoTask>,
    onCreateTask: (title: String, prompt: String, cadence: AutoTaskCadence) -> Unit,
    onToggleTask: (taskId: String, enabled: Boolean) -> Unit,
    onRunTaskNow: (ScheduledAutoTask) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    onDismiss: () -> Unit,
    onCreateRoutine: (title: String, prompt: String, cadence: AutoTaskCadence, requiresApproval: Boolean, autoCountdownSec: Int) -> Unit = { t, p, c, _, _ ->
        onCreateTask(t, p, c)
    },
    onRunRoutineWithVars: (ScheduledAutoTask, Map<String, String>) -> Unit = { task, _ ->
        onRunTaskNow(task)
    }
) {
    var titleDraft by remember { mutableStateOf("") }
    var promptDraft by remember { mutableStateOf("") }
    var cadenceDraft by remember { mutableStateOf(AutoTaskCadence.ON_DEMAND) }
    var requiresApprovalDraft by remember { mutableStateOf(true) }
    var autoCountdownDraft by remember { mutableStateOf(0) }
    val detectedVars = remember(promptDraft) {
        com.example.data.model.extractRoutineVariables(promptDraft)
    }
    val dateFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.US) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Routines & Auto-Tasks",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EditorialSerifFamily)
                    )
                    Text(
                        text = "Save multi-step routines with {{variables}} and Approve / Deny / Change safety gates",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            OutlinedTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                label = { Text("Routine Name") },
                placeholder = { Text("e.g. Daily Market Brief for {{city}}") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_title_input")
            )
            OutlinedTextField(
                value = promptDraft,
                onValueChange = { promptDraft = it },
                label = { Text("Steps / Prompt (use {{variable}} blanks)") },
                placeholder = { Text("e.g. Research {{topic}} and draft a concise summary for {{audience}}") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_prompt_input")
            )

            if (detectedVars.isNotEmpty()) {
                Text(
                    text = "Detected blanks: ${detectedVars.joinToString(", ") { "{{$it}}" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Asks First (Approve / Deny / Change)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pause on an approval card before running",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = requiresApprovalDraft,
                    onCheckedChange = { requiresApprovalDraft = it }
                )
            }

            if (requiresApprovalDraft) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Countdown:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(0, 5, 10, 15).forEach { secs ->
                        FilterChip(
                            selected = autoCountdownDraft == secs,
                            onClick = { autoCountdownDraft = secs },
                            label = { Text(if (secs == 0) "Manual" else "${secs}s") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoTaskCadence.entries.forEach { cad ->
                    FilterChip(
                        selected = cadenceDraft == cad,
                        onClick = { cadenceDraft = cad },
                        label = { Text(cad.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        onCreateRoutine(
                            titleDraft,
                            promptDraft,
                            cadenceDraft,
                            requiresApprovalDraft,
                            if (requiresApprovalDraft) autoCountdownDraft else 0
                        )
                        titleDraft = ""
                        promptDraft = ""
                    },
                    enabled = promptDraft.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("routine_save_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save")
                }
            }

            if (tasks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No saved routines yet. Add one above or tap \"Save as Routine\" under any chat message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                tasks.forEach { task ->
                    val vars = remember(task.prompt, task.variableNames) {
                        (task.variableNames + com.example.data.model.extractRoutineVariables(task.prompt)).distinct()
                    }
                    var varInputs by remember(task.id, vars) {
                        mutableStateOf(vars.associateWith { "" })
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_task_card_${task.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall.withMyanmarSupport(task.title),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(task.cadence.label)
                                            if (task.requiresApproval) {
                                                append(if (task.autoCountdownSec > 0) " · Approve (${task.autoCountdownSec}s)" else " · Approve first")
                                            }
                                            task.lastRunAtMs?.let { ts ->
                                                append(" · Last ${dateFormat.format(Date(ts))}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (task.enabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = task.enabled,
                                    onCheckedChange = { onToggleTask(task.id, it) }
                                )
                            }
                            Text(
                                text = task.prompt,
                                style = MaterialTheme.typography.bodySmall.withMyanmarSupport(task.prompt),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (vars.isNotEmpty()) {
                                vars.forEach { varName ->
                                    OutlinedTextField(
                                        value = varInputs[varName].orEmpty(),
                                        onValueChange = { next ->
                                            varInputs = varInputs.toMutableMap().apply { put(varName, next) }
                                        },
                                        label = { Text("{{$varName}}") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onRunRoutineWithVars(task, varInputs)
                                        onDismiss()
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("routine_run_${task.id}")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (task.requiresApproval) "Prepare & Review" else "Run Now")
                                }
                                IconButton(
                                    onClick = { onDeleteTask(task.id) },
                                    modifier = Modifier.testTag("routine_delete_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete routine",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
