package com.example.ui.modals

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.AccessibilitySettings
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianProfile
import com.example.data.model.Medicine
import com.example.services.CaptionState
import com.example.services.CaregiverAssistantEngine
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.TKey
import com.example.services.VoiceCommandManager
import com.example.services.VoiceListenStatus
import com.example.ui.components.PillColorCatalog
import kotlinx.coroutines.delay
import java.io.File

private enum class PromptPhase {
    PROMPT, RECEIPT_YES, RECEIPT_NO
}

@Composable
fun DueDoseModal(
    dose: DoseEvent,
    med: Medicine,
    settings: AccessibilitySettings,
    guardians: List<GuardianProfile>,
    voiceManager: VoiceCommandManager,
    voiceStatus: VoiceListenStatus,
    voiceTranscript: String,
    isAssistantPaused: Boolean = false,
    hasMicPermission: Boolean = false,
    isSpeechAvailable: Boolean = true,
    captionState: CaptionState = CaptionState(),
    pendingDisambiguationOptions: List<String> = emptyList(),
    onAssistantTranscript: (String) -> Unit = {},
    onStartAssistantListen: () -> Unit = {},
    onToggleAssistantPause: () -> Unit = {},
    onMicPermissionResult: (Boolean) -> Unit = {},
    onConfirm: (Boolean) -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
    onSpeakAloud: (String) -> Unit,
    onReplayAudio: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lang = settings.language
    val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
    var phase by remember(dose.id) { mutableStateOf(PromptPhase.PROMPT) }
    var pendingTremorChoice by remember(dose.id) { mutableStateOf<Boolean?>(null) }
    var autoCloseSeconds by remember(dose.id) { mutableIntStateOf(6) }
    var recordedTimestamp by remember(dose.id) { mutableStateOf("") }

    LaunchedEffect(dose.status) {
        if (dose.status == DoseStatus.CONFIRMED_YES && phase != PromptPhase.RECEIPT_YES) {
            recordedTimestamp = "${IndiaTime.format12HourWithSeconds()} IST"
            phase = PromptPhase.RECEIPT_YES
        } else if (dose.status == DoseStatus.CONFIRMED_NO && phase != PromptPhase.RECEIPT_NO) {
            recordedTimestamp = "${IndiaTime.format12HourWithSeconds()} IST"
            phase = PromptPhase.RECEIPT_NO
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMicPermissionResult(granted)
        if (granted) {
            onStartAssistantListen()
        }
    }

    DisposableEffect(dose.id) {
        onDispose {
            voiceManager.stopListening()
        }
    }

    // 6-second auto-close countdown on YES receipt
    LaunchedEffect(phase) {
        if (phase == PromptPhase.RECEIPT_YES) {
            autoCloseSeconds = 6
            while (autoCloseSeconds > 0) {
                delay(1000L)
                autoCloseSeconds--
            }
            onDismiss()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "visual_flash")
    val pulseColor by pulseTransition.animateColor(
        initialValue = MaterialTheme.colorScheme.primary,
        targetValue = MaterialTheme.colorScheme.error,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_border"
    )

    val borderColor = if (settings.visualFlashingAlert && phase == PromptPhase.PROMPT) {
        pulseColor
    } else {
        MaterialTheme.colorScheme.primary
    }

    val buttonHeight = if (settings.largeButtonMode) 80.dp else 64.dp

    fun executeDecision(taken: Boolean) {
        if (settings.confirmationSafeguard && pendingTremorChoice != taken) {
            pendingTremorChoice = taken
            return
        }
        pendingTremorChoice = null
        voiceManager.stopListening()
        recordedTimestamp = "${IndiaTime.format12HourWithSeconds()} IST"
        phase = if (taken) PromptPhase.RECEIPT_YES else PromptPhase.RECEIPT_NO
        onConfirm(taken)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(if (settings.visualFlashingAlert) 3.dp else 2.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("due_dose_modal")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = I18nService.t(TKey.TIME_FOR_MEDICINE, lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_due_dose_modal")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close")
                        }
                    }

                    when (phase) {
                        PromptPhase.PROMPT -> {
                            // Medication visual & details
                            val photoFile = med.photoPath?.let { File(it) }
                            if (photoFile != null && photoFile.exists()) {
                                AsyncImage(
                                    model = photoFile,
                                    contentDescription = med.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Medication,
                                        contentDescription = med.name,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }

                            Text(
                                text = med.name,
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = med.dosage,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val pillColorLabel = med.pillColor?.trim().orEmpty()
                            if (pillColorLabel.isNotBlank()) {
                                val swatchColor = PillColorCatalog.resolveColorOrNull(pillColorLabel)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        if (swatchColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            )
                                        }
                                        Text(
                                            text = "Color: $pillColorLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (med.instructions.isNotBlank()) {
                                Text(
                                    text = med.instructions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // Hands-free Voice Command Box
                            if (settings.voiceCommandsEnabled || settings.caregiverAssistantEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val badgeLabel = if (settings.caregiverAssistantEnabled) {
                                            when {
                                                !isSpeechAvailable -> "Speech recognition unavailable — YES/NO buttons work"
                                                !hasMicPermission -> "Mic permission needed for $assistantName"
                                                isAssistantPaused -> "Paused ($assistantName)"
                                                voiceStatus == VoiceListenStatus.PROCESSING -> "Processing voice command..."
                                                voiceStatus == VoiceListenStatus.LISTENING -> "Listening for $assistantName"
                                                voiceStatus == VoiceListenStatus.ERROR -> "Didn't catch speech — tap Listen"
                                                else -> "Tap Listen to talk to $assistantName"
                                            }
                                        } else {
                                            when {
                                                !isSpeechAvailable -> "Speech recognition unavailable — YES/NO buttons work"
                                                !hasMicPermission -> "Mic permission needed for Voice Commands"
                                                voiceStatus == VoiceListenStatus.PROCESSING -> "Processing voice command..."
                                                voiceStatus == VoiceListenStatus.LISTENING -> I18nService.t(TKey.VOICE_LISTENING, lang)
                                                voiceStatus == VoiceListenStatus.ERROR -> "Didn't catch speech — tap Listen"
                                                else -> I18nService.t(TKey.VOICE_COMMAND_ACTIVE, lang)
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Mic, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (settings.caregiverAssistantEnabled && hasMicPermission && isSpeechAvailable) {
                                                    TextButton(
                                                        onClick = onToggleAssistantPause,
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text(if (isAssistantPaused) "Resume" else "Pause")
                                                    }
                                                }
                                                if (isSpeechAvailable) {
                                                    TextButton(
                                                        onClick = {
                                                            val hasMic = ContextCompat.checkSelfPermission(
                                                                context,
                                                                Manifest.permission.RECORD_AUDIO
                                                            ) == PackageManager.PERMISSION_GRANTED
                                                            if (hasMic) {
                                                                onMicPermissionResult(true)
                                                                onStartAssistantListen()
                                                            } else {
                                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text(if (!hasMicPermission) "Allow Mic" else "Listen")
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (settings.caregiverAssistantEnabled) {
                                                "Say \"$assistantName, I have taken my medicine\" or \"$assistantName, I did not take it\"."
                                            } else {
                                                I18nService.t(TKey.VOICE_COMMAND_INSTRUCTION, lang)
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        val displayedHeard = captionState.heardText.ifBlank { voiceTranscript }
                                        if (displayedHeard.isNotBlank()) {
                                            Text(
                                                text = "${I18nService.t(TKey.VOICE_HEARD, lang)}: \"$displayedHeard\"",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        if (settings.caregiverAssistantEnabled && captionState.text.isNotBlank()) {
                                            Text(
                                                text = "${captionState.speakerLabel.ifBlank { assistantName }}: ${captionState.text}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (pendingDisambiguationOptions.isNotEmpty()) {
                                            Text(
                                                text = "Say which dose: ${pendingDisambiguationOptions.joinToString(" or ")}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (settings.caregiverAssistantEnabled) {
                                                    onAssistantTranscript("CareDose, I took my medicine")
                                                } else {
                                                    voiceManager.simulatePhrase("CareDose, I took my medicine", settings.caregiverName) {
                                                        recordedTimestamp = "${IndiaTime.format12HourWithSeconds()} IST"
                                                        phase = PromptPhase.RECEIPT_YES
                                                        onConfirm(true)
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("test_voice_confirm_button")
                                        ) {
                                            Text(I18nService.t(TKey.VOICE_TEST_CHIP, lang), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            if (pendingTremorChoice != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = I18nService.t(TKey.TAP_AGAIN_TO_CONFIRM, lang),
                                        style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            // Prominent YES / NO Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { executeDecision(true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = buttonHeight)
                                        .testTag("modal_yes_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = I18nService.t(TKey.CONFIRM_TAKEN_YES, lang),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = I18nService.t(TKey.CONFIRM_TAKEN_YES_SUB, lang),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }

                                Button(
                                    onClick = { executeDecision(false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = buttonHeight)
                                        .testTag("modal_no_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = I18nService.t(TKey.CONFIRM_NOT_TAKEN_NO, lang),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = I18nService.t(TKey.CONFIRM_NOT_TAKEN_NO_SUB, lang),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (onReplayAudio != null) {
                                            onReplayAudio.invoke()
                                        } else {
                                            onSpeakAloud(
                                                "${I18nService.t(TKey.TIME_FOR_MEDICINE, lang)}. ${med.name}, ${med.dosage}. ${med.instructions}"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("modal_read_aloud_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(I18nService.t(TKey.READ_ALOUD, lang), style = MaterialTheme.typography.labelSmall)
                                }

                                OutlinedButton(
                                    onClick = onSnooze,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("modal_snooze_button")
                                ) {
                                    Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(I18nService.t(TKey.SNOOZE_5_MIN, lang), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        PromptPhase.RECEIPT_YES -> {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = I18nService.t(TKey.DOSE_CONFIRMED_TITLE, lang),
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = I18nService.t(TKey.DOSE_CONFIRMED_SUB, lang),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("${I18nService.t(TKey.DOSE_RECORDED_AT, lang)}: $recordedTimestamp", style = MaterialTheme.typography.bodySmall)
                                    Text("${I18nService.t(TKey.TABLETS_REMAINING, lang)}: ${med.totalStock} ${med.unitType}", style = MaterialTheme.typography.titleSmall)
                                    if (med.totalStock <= med.lowStockThreshold) {
                                        Text(
                                            text = I18nService.t(TKey.LOW_STOCK_NOTICE, lang),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("receipt_yes_ok_button")
                            ) {
                                Text("${I18nService.t(TKey.TAKER_RECEIPT_OK, lang)} (${autoCloseSeconds}s)")
                            }
                        }

                        PromptPhase.RECEIPT_NO -> {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = I18nService.t(TKey.DOSE_DECLINED_TITLE, lang),
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = I18nService.t(TKey.DOSE_DECLINED_SUB, lang),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${I18nService.t(TKey.TABLETS_CURRENTLY_PRESENT, lang)}: ${med.totalStock} ${med.unitType} (unchanged)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val guardianPhone = guardians.firstOrNull { !it.phone.isNullOrBlank() }?.phone
                            if (!guardianPhone.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$guardianPhone")))
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(I18nService.t(TKey.CALL_GUARDIAN_NOW, lang))
                                }
                            }

                            Button(
                                onClick = {
                                    pendingTremorChoice = null
                                    recordedTimestamp = "${IndiaTime.format12HourWithSeconds()} IST"
                                    phase = PromptPhase.RECEIPT_YES
                                    onConfirm(true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("change_to_yes_button")
                            ) {
                                Text(I18nService.t(TKey.CHANGE_TO_YES, lang))
                            }

                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }
            }
        }
    }
}
