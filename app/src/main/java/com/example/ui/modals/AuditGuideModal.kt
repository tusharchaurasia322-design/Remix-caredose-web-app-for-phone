package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun AuditGuideModal(
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "48h Rule", "Crypto/Sync", "Accessibility", "Zero-Cost")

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
                .padding(14.dp)
                .testTag("audit_guide_modal")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CareDose Architecture & Audit Guide", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            Text("Offline-First Clinical Medication & Guardian Shield", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "CareDose stores patient profiles, medication schedules, tablet inventory, and alert audit logs locally in an encrypted-ready Room SQLite database + Jetpack DataStore without requiring internet access.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        1 -> {
                            Text("48-Hour Conscious Check-In Watchdog", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Passive screen unlocks do not prove patient wellbeing. Only confirming a due dose as YES or tapping 'I am Safe' resets the 48-hour threshold. After 48h without a conscious check-in (when active medicines exist), SILENCE_48H_ESCALATION triggers and dedupes via SILENCE_{patientId}_{lastCheckIn}.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        2 -> {
                            Text("ECDH P-256 + AES-256-GCM Peer Pairing", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Patient and guardian devices exchange X.509 EC P-256 public keys via QR code and verify a 6-digit SAS fingerprint. Shared keys derive a SHA-256 AES-256-GCM session cipher for local Bluetooth LE and Wi-Fi LAN alerts.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        3 -> {
                            Text("12-Language & WCAG AAA Accessibility", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Supports English, Hindi, Marathi, Bengali, Gujarati, Tamil, Telugu, Kannada, Punjabi, Malayalam, Odia, and Assamese with TTS spoken captions, AudioTrack chimes, vibration, visual flash ring, 80dp buttons, and tremor double-tap protection.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        else -> {
                            Text("100% Zero-Cost Guarantee", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Zero SMS charges, zero cloud databases, zero third-party telemetry, and zero subscription fees. All audio, QR generation, speech recognition, and cryptography run directly on-device.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}
