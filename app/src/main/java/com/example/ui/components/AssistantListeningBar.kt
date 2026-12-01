package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.services.VoiceListenStatus

@Composable
fun AssistantListeningBar(
    assistantName: String,
    voiceStatus: VoiceListenStatus,
    isPaused: Boolean,
    hasMicPermission: Boolean,
    isSpeechAvailable: Boolean,
    pendingDisambiguationOptions: List<String>,
    onRequestMicAndListen: () -> Unit,
    onTogglePause: () -> Unit,
    voiceTranscript: String = "",
    modifier: Modifier = Modifier
) {
    val isActivelyListening = !isPaused && isSpeechAvailable && hasMicPermission &&
        voiceStatus == VoiceListenStatus.LISTENING
    val isProcessing = isSpeechAvailable && hasMicPermission &&
        voiceStatus == VoiceListenStatus.PROCESSING

    val containerColor = when {
        !isSpeechAvailable || !hasMicPermission -> MaterialTheme.colorScheme.errorContainer
        isActivelyListening || isProcessing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        !isSpeechAvailable || !hasMicPermission -> MaterialTheme.colorScheme.onErrorContainer
        isActivelyListening || isProcessing -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        !isSpeechAvailable || !hasMicPermission -> MaterialTheme.colorScheme.error
        isActivelyListening || isProcessing -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    val statusHeadline = when {
        !isSpeechAvailable -> "Speech recognition unavailable — touch buttons work"
        !hasMicPermission -> "Microphone permission needed for $assistantName"
        isPaused -> "Paused ($assistantName)"
        isProcessing -> "Processing voice command..."
        isActivelyListening -> "Listening for $assistantName..."
        else -> "Tap Talk or the Mic button to speak"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("assistant_listening_bar"),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            !isSpeechAvailable || !hasMicPermission || isPaused -> Icons.Filled.MicOff
                            isActivelyListening || isProcessing -> Icons.Filled.GraphicEq
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = statusHeadline,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = statusHeadline,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSpeechAvailable) {
                        FilledTonalButton(
                            onClick = onRequestMicAndListen,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("assistant_manual_mic_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (!hasMicPermission) "Allow Mic" else "Talk",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (hasMicPermission) {
                            OutlinedButton(
                                onClick = onTogglePause,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("assistant_pause_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (isPaused) "Resume listening" else "Pause listening",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isPaused) "Resume" else "Pause",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            if (isActivelyListening && voiceTranscript.isNotBlank()) {
                Text(
                    text = "Heard: \"$voiceTranscript\"",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (pendingDisambiguationOptions.isNotEmpty()) {
                Text(
                    text = "Say which dose: ${pendingDisambiguationOptions.joinToString(" or ")}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
