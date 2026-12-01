package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.services.I18nService
import com.example.services.TKey
import com.example.viewmodel.CareDoseUiState

@Composable
fun SimulationScreen(
    uiState: CareDoseUiState,
    onRunScenario1DueDose: () -> Unit,
    onRunScenario2MissedDose: () -> Unit,
    onRunScenario3Silence49h: () -> Unit,
    onRunScenario4AudioChimes: () -> Unit,
    onRunScenario5CryptoRoundtrip: () -> String,
    onRunScenario6ArchiveObsolete: () -> Unit,
    onLoadDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = uiState.settings.language
    var cryptoOutput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(I18nService.t(TKey.TESTING, lang), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Verify clinical safety rules, offline chimes, and zero-knowledge cryptography without waiting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (uiState.activePatient == null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Load Maria Silva demo to run Scenarios 1–3 right away.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onLoadDemo,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Load Demo")
                        }
                    }
                }
            }
        }

        item {
            ScenarioCard(
                number = "1",
                title = "Trigger Immediate Due Dose Prompt",
                description = "Opens DueDoseModal with PCM chime, TTS spoken alert, vibration, and voice command listening.",
                buttonLabel = "Trigger Due Dose",
                icon = Icons.Filled.NotificationsActive,
                testTag = "sim_scenario_1",
                onClick = onRunScenario1DueDose
            )
        }

        item {
            ScenarioCard(
                number = "2",
                title = "Simulate +5m Missed Dose Escalation",
                description = "Marks a scheduled dose MISSED after 5 minutes and dispatches an encrypted alert to Guardian Hub.",
                buttonLabel = "Simulate +5m Missed",
                icon = Icons.Filled.Warning,
                testTag = "sim_scenario_2",
                onClick = onRunScenario2MissedDose
            )
        }

        item {
            ScenarioCard(
                number = "3",
                title = "Simulate 49-Hour Silence Violation",
                description = "Backdates last conscious check-in to 49 hours ago and triggers SILENCE_48H_ESCALATION.",
                buttonLabel = "Simulate 49h Silence",
                icon = Icons.Filled.Shield,
                testTag = "sim_scenario_3",
                onClick = onRunScenario3Silence49h
            )
        }

        item {
            ScenarioCard(
                number = "4",
                title = "Test Offline AudioTrack Chimes & TTS",
                description = "Plays synthesized PCM chimes, device vibration, and Text-to-Speech in ${lang.displayName}.",
                buttonLabel = "Test Audio & Speech",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                testTag = "sim_scenario_4",
                onClick = onRunScenario4AudioChimes
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("5. ECDH P-256 + AES-256-GCM Roundtrip", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Generates two ephemeral EC P-256 keypairs, derives shared secret, encrypts/decrypts payload, and verifies SAS code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { cryptoOutput = onRunScenario5CryptoRoundtrip() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sim_scenario_5")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Run Crypto Self-Test")
                    }
                    if (cryptoOutput.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = cryptoOutput,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("6. Archive Obsolete Demo / Orphan Alerts", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "${uiState.obsoleteAlertCount} obsolete or orphan alert(s) currently unarchived.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRunScenario6ArchiveObsolete,
                        colors = ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sim_scenario_6")
                    ) {
                        Text("Archive Obsolete Alerts")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun ScenarioCard(
    number: String,
    title: String,
    description: String,
    buttonLabel: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("$number. $title", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(buttonLabel)
            }
        }
    }
}
