package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ConnectionType
import com.example.data.model.SupportedLanguage
import com.example.data.model.VoiceAddKind
import com.example.data.model.VoiceGuardianDraft
import com.example.data.model.VoiceSessionUiState
import com.example.services.I18nService
import com.example.services.TKey

@Composable
fun GuardianModal(
    language: SupportedLanguage,
    onSaveGuardian: (name: String, phone: String, relationship: String, connectionType: ConnectionType) -> Unit,
    onDismiss: () -> Unit,
    voicePrefill: VoiceGuardianDraft? = null,
    voiceSession: VoiceSessionUiState? = null,
    onVoiceRetry: () -> Unit = {}
) {
    var name by remember { mutableStateOf(voicePrefill?.name.orEmpty()) }
    var phone by remember { mutableStateOf(voicePrefill?.phone.orEmpty()) }
    var relationship by remember { mutableStateOf(voicePrefill?.relationship?.ifBlank { "Caregiver" } ?: "Daughter") }
    var connectionType by remember { mutableStateOf(voicePrefill?.connectionType ?: ConnectionType.BLUETOOTH) }

    LaunchedEffect(voicePrefill) {
        if (voicePrefill != null) {
            if (voicePrefill.name.isNotBlank()) name = voicePrefill.name
            if (voicePrefill.phone.isNotBlank()) phone = voicePrefill.phone
            if (voicePrefill.relationship.isNotBlank()) relationship = voicePrefill.relationship
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("guardian_modal")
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
                    Text(I18nService.t(TKey.PAIR_GUARDIAN, language), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                if (voiceSession?.isOpen == true && voiceSession.addKind == VoiceAddKind.GUARDIAN) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = voiceSession.replyText.ifBlank { "Filled from voice. Say YES to save or tap Save." },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(
                                onClick = onVoiceRetry,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Speak / Correct")
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Manually or voice-added guardians stay local contacts until QR pairing. Scan a CareDose QR in Guardians tab for live E2EE alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Guardian Name *") },
                    placeholder = { Text("e.g. Elena Silva") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guardian_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(I18nService.t(TKey.PHONE_NUMBER, language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("Relationship") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Zero-Cost Local Channel", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = connectionType == ConnectionType.BLUETOOTH,
                        onClick = { connectionType = ConnectionType.BLUETOOTH },
                        label = { Text("Bluetooth LE") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = connectionType == ConnectionType.WIFI_LAN,
                        onClick = { connectionType = ConnectionType.WIFI_LAN },
                        label = { Text("Wi-Fi LAN") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveGuardian(name, phone, relationship, connectionType)
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("save_guardian_button")
                ) {
                    Text(I18nService.t(TKey.PAIR_GUARDIAN, language))
                }
            }
        }
    }
}
