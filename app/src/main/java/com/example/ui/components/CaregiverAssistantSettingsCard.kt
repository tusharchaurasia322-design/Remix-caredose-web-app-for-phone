package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccessibilitySettings
import com.example.services.CaregiverAssistantEngine
import com.example.services.TtsVoiceOption
import com.example.services.VoiceListenStatus
import kotlin.math.roundToInt

@Composable
fun CaregiverAssistantSettingsCard(
    settings: AccessibilitySettings,
    availableVoices: List<TtsVoiceOption>,
    voiceStatus: VoiceListenStatus,
    hasMicPermission: Boolean,
    isSpeechAvailable: Boolean,
    testHeardText: String,
    testReplyText: String,
    isPatientRole: Boolean,
    onUpdateSettings: ((AccessibilitySettings) -> AccessibilitySettings) -> Unit,
    onPreviewVoice: () -> Unit,
    onTestOnce: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
    var showVoiceMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isPatientRole) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Caregiver voice assistant controls apply to the Patient role.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Caregiver assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Name a custom voice helper (for example, Jack) to hear and confirm doses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.caregiverAssistantEnabled,
                onCheckedChange = { enabled ->
                    onUpdateSettings { it.copy(caregiverAssistantEnabled = enabled) }
                },
                modifier = Modifier.testTag("settings_assistant_enabled_switch")
            )
        }

        // Honest disclosure note required by spec
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "This is a voice helper named by you. It is not the real person. It works while CareDose is open and the microphone is allowed.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (settings.caregiverAssistantEnabled) {
            OutlinedTextField(
                value = settings.caregiverName,
                onValueChange = { newName ->
                    onUpdateSettings { it.copy(caregiverName = newName) }
                },
                label = { Text("Assistant name") },
                placeholder = { Text("e.g. Jack") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_assistant_name_input")
            )

            // TTS voice picker
            val selectedVoiceLabel = remember(settings.caregiverVoiceName, availableVoices) {
                availableVoices.firstOrNull { it.id == settings.caregiverVoiceName }?.displayLabel
                    ?: "System default (${settings.language.displayName})"
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Speaking voice",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showVoiceMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_assistant_voice_picker")
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedVoiceLabel,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose voice")
                    }

                    DropdownMenu(
                        expanded = showVoiceMenu,
                        onDismissRequest = { showVoiceMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("System default (${settings.language.displayName})") },
                            onClick = {
                                showVoiceMenu = false
                                onUpdateSettings { it.copy(caregiverVoiceName = "") }
                            }
                        )
                        availableVoices.take(25).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayLabel) },
                                onClick = {
                                    showVoiceMenu = false
                                    onUpdateSettings { it.copy(caregiverVoiceName = option.id) }
                                }
                            )
                        }
                    }
                }
            }

            // Speaking speed control
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val speedPercent = (settings.caregiverVoiceRate * 100f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Speaking speed",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${speedPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.caregiverVoiceRate.coerceIn(0.6f, 1.4f),
                    onValueChange = { rate ->
                        onUpdateSettings { it.copy(caregiverVoiceRate = rate) }
                    },
                    valueRange = 0.6f..1.4f,
                    steps = 7,
                    modifier = Modifier.testTag("settings_assistant_speed_slider")
                )
            }

            OutlinedButton(
                onClick = onPreviewVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_preview_assistant_voice_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview $effectiveName's voice")
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tap-to-talk voice assistant",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "CareDose never listens in the background. Tap the Mic button or Listen to talk to $effectiveName in English or Hindi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.caregiverAlwaysListening,
                    onCheckedChange = { always ->
                        onUpdateSettings { it.copy(caregiverAlwaysListening = always) }
                    },
                    modifier = Modifier.testTag("settings_assistant_always_listening_switch")
                )
            }

            if (!isSpeechAvailable) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Speech recognition is not available on this device. Your YES/NO touch buttons work normally.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else if (!hasMicPermission) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tap Test $effectiveName below to allow microphone access.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = onTestOnce,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_test_assistant_button")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (voiceStatus) {
                        VoiceListenStatus.LISTENING -> "Listening for $effectiveName..."
                        VoiceListenStatus.PROCESSING -> "Processing..."
                        else -> "Test $effectiveName"
                    }
                )
            }

            if (testHeardText.isNotBlank() || testReplyText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_assistant_test_result")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (testHeardText.isNotBlank()) {
                            Text(
                                text = "Heard: \"$testHeardText\"",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (testReplyText.isNotBlank()) {
                            Text(
                                text = "Reply: $testReplyText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
