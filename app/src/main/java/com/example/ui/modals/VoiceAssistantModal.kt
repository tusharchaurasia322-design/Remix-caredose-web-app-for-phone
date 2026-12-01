package com.example.ui.modals

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.TimedReminder
import com.example.data.model.VoiceAddKind
import com.example.data.model.VoiceModalPhase
import com.example.data.model.VoiceSessionUiState
import com.example.services.CaregiverAssistantEngine
import com.example.services.VoiceListenStatus
import com.example.services.VoiceNotePlaybackState
import java.io.File

@Composable
fun VoiceAssistantModal(
    session: VoiceSessionUiState,
    voiceStatus: VoiceListenStatus,
    liveTranscript: String,
    voiceErrorMessage: String?,
    hasMicPermission: Boolean,
    isSpeechAvailable: Boolean,
    recorderState: VoiceNotePlaybackState,
    recorderElapsedSec: Int,
    recorderError: String?,
    onMicPermissionResult: (Boolean) -> Unit,
    onRetryListen: () -> Unit,
    onConfirmSave: () -> Unit,
    onCancel: () -> Unit,
    onSubmitTypedCommand: (String) -> Unit = {},
    onStartRecordVoiceNote: () -> File?,
    onStopRecordVoiceNote: () -> String?,
    onPlayVoiceNote: (String?) -> Unit,
    onStopVoiceNoteAudio: () -> Unit,
    onDeleteVoiceNote: (String?) -> Unit
) {
    var typedCommandText by remember { mutableStateOf("") }
    val context = LocalContext.current
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMicPermissionResult(granted)
        if (granted) {
            onRetryListen()
        }
    }

    val isListening = session.phase == VoiceModalPhase.LISTENING || voiceStatus == VoiceListenStatus.LISTENING
    val isProcessing = session.phase == VoiceModalPhase.PROCESSING || voiceStatus == VoiceListenStatus.PROCESSING
    val effectiveError = session.errorText.ifBlank { voiceErrorMessage.orEmpty() }
    val hasError = session.phase == VoiceModalPhase.ERROR ||
        voiceStatus == VoiceListenStatus.ERROR ||
        voiceStatus == VoiceListenStatus.PERMISSION_DENIED ||
        voiceStatus == VoiceListenStatus.UNAVAILABLE ||
        effectiveError.isNotBlank()

    val displayedHeard = liveTranscript.ifBlank { session.heardText }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                2.dp,
                if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .testTag("voice_assistant_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                isListening -> Icons.Filled.GraphicEq
                                hasError -> Icons.Filled.ErrorOutline
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = "Voice Assistant",
                            tint = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isListening -> "Listening..."
                                isProcessing -> "Processing..."
                                hasError -> "Voice Notice"
                                session.phase == VoiceModalPhase.REVIEW_CONFIRM -> "Review & Confirm"
                                else -> "Voice Assistant"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_modal_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close voice assistant")
                    }
                }

                // Status badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        hasError -> MaterialTheme.colorScheme.errorContainer
                        isListening || isProcessing -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isListening || isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                        Text(
                            text = when {
                                !isSpeechAvailable -> "Speech recognition is unavailable on this device. You can type your command below (e.g. 'add BP medicine' or 'add Metformin 500 mg at 8 PM')."
                                !hasMicPermission -> "Microphone permission needed. Tap Allow Mic or type your command below."
                                isListening -> "Listening now — speak clearly in English or Hindi."
                                isProcessing -> "Processing what you said..."
                                hasError -> effectiveError.ifBlank { "Did not catch speech clearly. Tap Retry or type below." }
                                session.replyText.isNotBlank() -> session.replyText
                                else -> "Tap Retry to speak another command, or type below."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (session.nlpEngineLabel.isNotBlank() || session.nlpRedactedCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (session.nlpEngineLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("voice_nlp_engine_badge")
                            ) {
                                Text(
                                    text = session.nlpEngineLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (session.nlpRedactedCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.testTag("voice_nlp_redacted_badge")
                            ) {
                                Text(
                                    text = "PII Masked (${session.nlpRedactedCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (!session.nlpErrorDetail.isNullOrBlank()) {
                    Text(
                        text = session.nlpErrorDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (displayedHeard.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Heard: \"$displayedHeard\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (session.missingFieldPrompt.isNotBlank()) {
                    Text(
                        text = session.missingFieldPrompt,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Draft Preview for Timed Reminder or Add Flows
                when (session.addKind) {
                    VoiceAddKind.MEDICINE -> {
                        val d = session.medicineDraft
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Medication Draft", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Name: ${d.name.ifBlank { "(pending)" }}", style = MaterialTheme.typography.bodySmall)
                                Text("Dosage: ${d.dosage.ifBlank { "(pending)" }}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Time: ${if (d.timeHHmm.isNotBlank()) CaregiverAssistantEngine.formatTime12Hour(d.timeHHmm) else "(pending)"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!d.pillColor.isNullOrBlank()) {
                                    Text("Pill Color: ${d.pillColor}", style = MaterialTheme.typography.bodySmall)
                                }

                                HorizontalDivider()
                                Text("Optional Voice Note Reminder", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                VoiceNoteInlineControls(
                                    currentPath = d.voiceNotePath,
                                    recorderState = recorderState,
                                    recorderElapsedSec = recorderElapsedSec,
                                    recorderError = recorderError,
                                    onStartRecord = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            onStartRecordVoiceNote()
                                        } else {
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onStopRecord = { onStopRecordVoiceNote() },
                                    onPlay = { onPlayVoiceNote(d.voiceNotePath) },
                                    onStopPlay = onStopVoiceNoteAudio,
                                    onDelete = { onDeleteVoiceNote(d.voiceNotePath) }
                                )
                            }
                        }
                    }

                    VoiceAddKind.PATIENT -> {
                        val d = session.patientDraft
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Patient Draft", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Name: ${d.name.ifBlank { "(pending)" }}", style = MaterialTheme.typography.bodySmall)
                                if (d.ageText.isNotBlank()) Text("Age: ${d.ageText}", style = MaterialTheme.typography.bodySmall)
                                if (d.phone.isNotBlank()) Text("Phone: ${d.phone}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    VoiceAddKind.GUARDIAN -> {
                        val d = session.guardianDraft
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Guardian Draft", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Name: ${d.name.ifBlank { "(pending)" }}", style = MaterialTheme.typography.bodySmall)
                                Text("Relationship: ${d.relationship}", style = MaterialTheme.typography.bodySmall)
                                if (d.phone.isNotBlank()) Text("Phone: ${d.phone}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Local contact only until QR pairing.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    VoiceAddKind.TIMED_REMINDER -> {
                        val d = session.timedReminderDraft
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("One-Time Timed Reminder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Medicine: ${d.medicineName.ifBlank { "(pending)" }}", style = MaterialTheme.typography.bodySmall)
                                if (d.dosage.isNotBlank()) Text("Dosage: ${d.dosage}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Fires: ${if (d.triggerAtMs > 0L) CaregiverAssistantEngine.formatShortTime(d.triggerAtMs) + " (" + d.delayLabel + ")" else "(pending)"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Does not alter daily schedule or 30-min early reminders.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    VoiceAddKind.NONE -> {
                        Text(
                            text = "Examples: \"add Metformin 500 mg at 8 PM\", \"add BP medicine\", \"remind me to take Metformin in 5 minutes\", \"add new patient\", \"add guardian\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Keyboard / typed command fallback when mic is muted or SpeechRecognizer returns no speech
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val submitTyped = {
                        val cmd = typedCommandText.trim()
                        if (cmd.isNotBlank()) {
                            typedCommandText = ""
                            onSubmitTypedCommand(cmd)
                        }
                    }
                    OutlinedTextField(
                        value = typedCommandText,
                        onValueChange = { typedCommandText = it },
                        label = {
                            Text(
                                if (session.missingFieldPrompt.isNotBlank()) "Type answer" else "Or type command"
                            )
                        },
                        placeholder = {
                            Text(
                                if (session.missingFieldPrompt.isNotBlank()) "e.g. 500 mg / 8 PM" else "e.g. add BP medicine"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitTyped() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_typed_command_input")
                    )
                    Button(
                        onClick = submitTyped,
                        enabled = typedCommandText.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("voice_typed_command_submit")
                    ) {
                        Text("Send")
                    }
                }

                // Action Row: Retry / Save / Cancel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onMicPermissionResult(true)
                                onRetryListen()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        enabled = !isListening && !isProcessing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (!hasMicPermission) "Allow Mic" else "Retry")
                    }

                    if (session.phase == VoiceModalPhase.REVIEW_CONFIRM && session.addKind != VoiceAddKind.NONE) {
                        Button(
                            onClick = onConfirmSave,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("voice_confirm_save_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }

                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voice_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
fun VoiceNoteInlineControls(
    currentPath: String?,
    recorderState: VoiceNotePlaybackState,
    recorderElapsedSec: Int,
    recorderError: String?,
    onStartRecord: () -> Unit,
    onStopRecord: () -> Unit,
    onPlay: () -> Unit,
    onStopPlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasRecordedClip = !currentPath.isNullOrBlank() && File(currentPath).let { it.exists() && it.length() > 0L }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!recorderError.isNullOrBlank()) {
            Text(
                text = recorderError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (recorderState == VoiceNotePlaybackState.RECORDING) {
            Text(
                text = "Recording voice note (${recorderElapsedSec}s)... tap Stop when finished.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        } else if (recorderState == VoiceNotePlaybackState.PLAYING) {
            Text(
                text = "Playing recorded reminder clip...",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (hasRecordedClip) {
            Text(
                text = "Custom voice note saved — plays during reminders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        } else {
            Text(
                text = "No custom voice note recorded (uses device speech fallback).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (recorderState == VoiceNotePlaybackState.RECORDING) {
                Button(
                    onClick = onStopRecord,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voice_note_stop_record_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop")
                }
            } else {
                OutlinedButton(
                    onClick = onStartRecord,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voice_note_record_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (hasRecordedClip) "Re-record" else "Record")
                }
            }

            if (hasRecordedClip && recorderState != VoiceNotePlaybackState.RECORDING) {
                if (recorderState == VoiceNotePlaybackState.PLAYING) {
                    OutlinedButton(
                        onClick = onStopPlay,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_note_stop_play_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else {
                    OutlinedButton(
                        onClick = onPlay,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_note_play_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_note_delete_button")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete voice note",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun TimedReminderDialog(
    reminder: TimedReminder,
    onTaken: () -> Unit,
    onNotTaken: () -> Unit,
    onSnooze: () -> Unit,
    onReplayAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("timed_reminder_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "One-Time Medicine Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                    }
                }

                Text(text = reminder.medicineName, style = MaterialTheme.typography.headlineSmall)
                if (reminder.dosage.isNotBlank()) {
                    Text(
                        text = reminder.dosage,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "Scheduled for ${CaregiverAssistantEngine.formatShortTime(reminder.triggerAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTaken,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("timed_dialog_taken_button")
                    ) {
                        Text("Taken", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onNotTaken,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("timed_dialog_not_taken_button")
                    ) {
                        Text("Not Taken", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplayAudio,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play Audio")
                    }
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("timed_dialog_snooze_button")
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snooze 5m")
                    }
                }
            }
        }
    }
}
