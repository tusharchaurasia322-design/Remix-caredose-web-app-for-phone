package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertChannel
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianActionType
import com.example.data.model.GuardianProfile
import com.example.data.model.IncomingPairRequestUi
import com.example.data.model.PairingLink
import com.example.data.model.PairingStatus
import com.example.data.model.RelayConnectionStatus
import com.example.data.model.UserRole
import com.example.services.CryptoEngine
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.LocalSyncState
import com.example.services.QrCodeGenerator
import com.example.services.TKey
import com.example.ui.modals.EnlargedQrDialog
import com.example.ui.theme.CareEmerald
import com.example.ui.theme.CareEmeraldContainer
import com.example.ui.theme.CareRose
import com.example.ui.theme.CareRoseBorder
import com.example.ui.theme.CareRoseContainer
import com.example.ui.theme.CareRoseSoftBg
import com.example.viewmodel.CareDoseUiState

@Composable
fun GuardianHubScreen(
    uiState: CareDoseUiState,
    onSelectTransport: (AlertChannel) -> Unit,
    onTestSync: () -> Unit,
    onGuardianAction: (String?, GuardianActionType, String?) -> Unit,
    onAcknowledgeOnly: (String) -> Unit,
    onOpenPairGuardian: () -> Unit,
    onPingGuardian: (GuardianProfile) -> Unit,
    onRevokeGuardian: (String) -> Unit,
    onRotateKeys: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onSignInGoogleRelay: () -> Unit = {},
    onSignOutGoogleRelay: () -> Unit = {},
    onFlushRelayQueue: () -> Unit = {},
    onRevokeOrLeavePairing: (String) -> Unit = {},
    onAcceptIncomingPairRequest: (IncomingPairRequestUi) -> Unit = {},
    onDeclineIncomingPairRequest: (IncomingPairRequestUi) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val settings = uiState.settings
    val lang = settings.language
    var showEnlargedQr by remember { mutableStateOf(false) }

    val activePairings = remember(uiState.pairings) {
        uiState.pairings.filter { it.status == PairingStatus.PAIRED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Guardian Relay Card + Scan QR Quick Action
        item {
            LiveGuardianRelayCard(
                uiState = uiState,
                pairedCount = activePairings.size,
                onOpenQrScanner = onOpenQrScanner,
                onSignInGoogleRelay = onSignInGoogleRelay,
                onSignOutGoogleRelay = onSignOutGoogleRelay,
                onFlushRelayQueue = onFlushRelayQueue
            )
        }

        // Pending Incoming Pairing Requests (Patient Approval)
        if (uiState.incomingPairRequests.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Incoming Pairing Request(s)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        uiState.incomingPairRequests.forEach { req ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${req.guardianName} wants to be your guardian (${req.guardianRelationship})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "6-digit code: ${req.sasCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onDeclineIncomingPairRequest(req) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Decline")
                                        }
                                        Button(
                                            onClick = { onAcceptIncomingPairRequest(req) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Accept & Verify")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local Synchronization Card (matches reference screenshot 1)
        item {
            val isDisconnected = uiState.localSyncState == LocalSyncState.DISCONNECTED || uiState.guardians.isEmpty()
            val syncTitle = when {
                isDisconnected -> "Local Synchronization Disconnected"
                uiState.localSyncState == LocalSyncState.SEARCHING -> "Local Synchronization Searching..."
                else -> "Local Synchronization Paired"
            }
            val syncBadge = when {
                isDisconnected -> "DISCONNECTED"
                uiState.localSyncState == LocalSyncState.SEARCHING -> "SEARCHING"
                else -> "PAIRED"
            }
            val nextTransport = if (uiState.activeTransport == AlertChannel.WIFI_LAN) {
                AlertChannel.BLUETOOTH
            } else {
                AlertChannel.WIFI_LAN
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (settings.highContrast) MaterialTheme.colorScheme.surface else Color(0xFFF1F5F9)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        settings.highContrast && isDisconnected -> MaterialTheme.colorScheme.surfaceVariant
                                        settings.highContrast -> MaterialTheme.colorScheme.tertiary
                                        isDisconnected -> Color(0xFF94A3B8)
                                        else -> CareEmerald
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDisconnected) Icons.Filled.Close else Icons.Filled.CheckCircle,
                                contentDescription = "Sync status",
                                tint = if (settings.highContrast && !isDisconnected) Color.Black else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = syncTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = when {
                                    settings.highContrast && isDisconnected -> MaterialTheme.colorScheme.surfaceVariant
                                    settings.highContrast -> MaterialTheme.colorScheme.tertiaryContainer
                                    isDisconnected -> Color(0xFFE2E8F0)
                                    else -> CareEmeraldContainer
                                }
                            ) {
                                Text(
                                    text = "• $syncBadge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        settings.highContrast && isDisconnected -> MaterialTheme.colorScheme.primary
                                        settings.highContrast -> MaterialTheme.colorScheme.tertiary
                                        isDisconnected -> Color(0xFF334155)
                                        else -> Color(0xFF065F46)
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = if (isDisconnected) {
                                    "No paired guardian is currently active in range. Safety alerts will queue on this device."
                                } else {
                                    uiState.localSyncMessage.ifBlank { "Paired guardian device ready via ${uiState.activeTransport.name}." }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (uiState.activeTransport == AlertChannel.WIFI_LAN) {
                                        Icons.Filled.Wifi
                                    } else {
                                        Icons.Filled.Bluetooth
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Channel: ${if (uiState.activeTransport == AlertChannel.WIFI_LAN) "LAN Wi-Fi" else "Bluetooth LE"} • Last Sync: Just now",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestSync,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("test_local_sync_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Sync", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = { onSelectTransport(nextTransport) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (nextTransport == AlertChannel.BLUETOOTH) "Switch to BLE" else "Switch to LAN Wi-Fi",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Guardian Action Center (rose-tinted container with crisp white inner cards matching reference screenshot 1)
        item {
            val outerBg = when {
                settings.highContrast -> MaterialTheme.colorScheme.surface
                uiState.activeAlerts.isNotEmpty() -> CareRoseSoftBg
                else -> MaterialTheme.colorScheme.surface
            }
            val outerBorder = when {
                settings.highContrast -> MaterialTheme.colorScheme.error
                uiState.activeAlerts.isNotEmpty() -> CareRoseBorder
                else -> MaterialTheme.colorScheme.outline
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = outerBg),
                border = BorderStroke(1.5.dp, outerBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            settings.highContrast && uiState.activeAlerts.isNotEmpty() -> MaterialTheme.colorScheme.errorContainer
                                            uiState.activeAlerts.isNotEmpty() -> Color(0xFFFDA4AF)
                                            else -> MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (uiState.activeAlerts.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = I18nService.t(TKey.GUARDIAN_ACTION_CENTER, lang),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "${uiState.activeAlerts.size} ${I18nService.t(TKey.UNRESOLVED_ALERTS, lang)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        uiState.activePatient?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("call_patient_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(I18nService.t(TKey.CALL_PATIENT, lang))
                            }
                        }
                    }

                    if (uiState.activeAlerts.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "All active alerts are clear. Patient safety status is nominal.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    } else {
                        uiState.activeAlerts.forEach { alert ->
                            val timeStr = remember(alert.timestamp) {
                                "${IndiaTime.format("HH:mm:ss", alert.timestamp)} IST"
                            }
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, if (settings.highContrast) MaterialTheme.colorScheme.error else CareRoseBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (settings.highContrast) MaterialTheme.colorScheme.errorContainer else CareRoseContainer
                                        ) {
                                            Text(
                                                text = alert.type.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (settings.highContrast) MaterialTheme.colorScheme.error else Color(0xFF9F1239),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        val deliveryLabel = when (alert.status) {
                                            AlertDeliveryStatus.QUEUED -> "Alert queued"
                                            AlertDeliveryStatus.SENDING -> "Sending..."
                                            AlertDeliveryStatus.DELIVERED -> "Delivered (Receipt)"
                                            AlertDeliveryStatus.ACKNOWLEDGED -> "Acknowledged"
                                            AlertDeliveryStatus.FAILED -> "Retry queued"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (alert.status == AlertDeliveryStatus.DELIVERED || alert.status == AlertDeliveryStatus.ACKNOWLEDGED) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ) {
                                            Text(
                                                text = deliveryLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (alert.status == AlertDeliveryStatus.DELIVERED || alert.status == AlertDeliveryStatus.ACKNOWLEDGED) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = alert.details,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text(
                                        text = "Triggered at $timeStr via ${alert.channelUsed.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    val patientPhone = uiState.patients
                                        .firstOrNull { it.id == alert.patientId }?.phone
                                        ?: activePairings.firstOrNull { it.linkedPatientId == alert.patientId }?.peerPhone
                                    if (!patientPhone.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$patientPhone")))
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("alert_call_patient_${alert.id}")
                                        ) {
                                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("${I18nService.t(TKey.CALL_PATIENT, lang)} ($patientPhone)")
                                        }
                                    }

                                    // Full-width stacked buttons matching reference screenshot 1
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onGuardianAction(
                                                    alert.doseEventId,
                                                    GuardianActionType.CONFIRMED_TAKEN,
                                                    alert.id
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (settings.highContrast) MaterialTheme.colorScheme.tertiary else CareEmerald,
                                                contentColor = if (settings.highContrast) Color.Black else Color.White
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("guardian_yes_${alert.id}")
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(I18nService.t(TKey.CONFIRM_TAKEN_BY_GUARDIAN, lang), style = MaterialTheme.typography.labelLarge)
                                        }

                                        Button(
                                            onClick = {
                                                onGuardianAction(
                                                    alert.doseEventId,
                                                    GuardianActionType.CONFIRMED_DECLINED,
                                                    alert.id
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (settings.highContrast) MaterialTheme.colorScheme.error else CareRose,
                                                contentColor = if (settings.highContrast) Color.Black else Color.White
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("guardian_no_${alert.id}")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(I18nService.t(TKey.CONFIRM_NOT_TAKEN_BY_GUARDIAN, lang), style = MaterialTheme.typography.labelLarge)
                                        }

                                        Button(
                                            onClick = { onAcknowledgeOnly(alert.id) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("guardian_ack_${alert.id}")
                                        ) {
                                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Acknowledge Only", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Adherence Overview for Guardians (1-Tap Verify)
        if (uiState.todayDoses.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Daily Adherence Monitor", style = MaterialTheme.typography.titleMedium)
                        uiState.todayDoses.forEach { dose ->
                            val med = uiState.medicines.firstOrNull { it.id == dose.medicineId }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(med?.name ?: "Medication", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Status: ${dose.status.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (dose.status != DoseStatus.CONFIRMED_YES) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onGuardianAction(dose.id, GuardianActionType.CONFIRMED_TAKEN, null) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Confirm taken", tint = CareEmerald)
                                        }
                                        IconButton(
                                            onClick = { onGuardianAction(dose.id, GuardianActionType.CONFIRMED_DECLINED, null) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Mark not taken", tint = CareRose)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        // Active Encrypted Pairings (E2EE CareDose Links)
        if (activePairings.isNotEmpty()) {
            item {
                Text(
                    text = "Trusted CareDose Pairings (${activePairings.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(activePairings, key = { "pairing_${it.pairingId}" }) { pairing ->
                EncryptedPairingCard(
                    pairing = pairing,
                    onCallPeer = { phone ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        }
                    },
                    onRevokeOrLeave = { onRevokeOrLeavePairing(pairing.pairingId) }
                )
            }
        }

        // Paired Guardians List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Paired Guardians (${uiState.guardians.size})", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenQrScanner,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guardians_scan_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan QR")
                    }
                    Button(
                        onClick = onOpenPairGuardian,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pair_guardian_button")
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(I18nService.t(TKey.PAIR_GUARDIAN, lang))
                    }
                }
            }
        }

        items(uiState.guardians, key = { it.id }) { guardian ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${guardian.name} (${guardian.relationship})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${guardian.connectionType.name} • SAS: ${CryptoEngine.get6DigitVerificationCode(guardian.pairingPublicKey)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onRevokeGuardian(guardian.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Revoke ${guardian.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onPingGuardian(guardian) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ping_guardian_${guardian.id}")
                        ) {
                            Text("Ping Test")
                        }
                        OutlinedButton(
                            onClick = onTestSync,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("BLE Scan")
                        }
                    }
                }
            }
        }

        // ECDH P-256 + AES-256-GCM Cryptographic QR Pairing Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = I18nService.t(TKey.QR_PAIRING_TITLE, lang),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        IconButton(
                            onClick = onRotateKeys,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("rotate_qr_keys_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Rotate ECDH keys")
                        }
                    }

                    Text(
                        text = I18nService.t(TKey.QR_PAIRING_DESC, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    uiState.qrCodeBitmap?.let { bmp ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .clickable { showEnlargedQr = true }
                                .padding(12.dp)
                                .testTag("pairing_qr_image")
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "CareDose ECDH Guardian Pairing QR Code",
                                modifier = Modifier.size(190.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = I18nService.t(TKey.VERIFICATION_CODE, lang),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = uiState.deviceFingerprint,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(uiState.devicePublicKey))
                                onShowMessage(I18nService.t(TKey.PUBLIC_KEY_COPIED, lang))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_public_key_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(I18nService.t(TKey.COPY_PUBLIC_KEY, lang), style = MaterialTheme.typography.labelSmall)
                        }

                        OutlinedButton(
                            onClick = { showEnlargedQr = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("enlarge_qr_button")
                        ) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "Enlarge QR")
                        }

                        Button(
                            onClick = {
                                val bmp = uiState.qrCodeBitmap
                                if (bmp != null) {
                                    val uri = QrCodeGenerator.saveQrPngToCache(context, bmp)
                                    if (uri != null) {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_TEXT, "CareDose ECDH Pairing Code: ${uiState.deviceFingerprint}")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share CareDose Pairing QR"))
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("share_qr_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share QR", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Text(
                        text = "Zero-Cost Guarantee: 100% peer-to-peer BLE/LAN ECDH P-256 + AES-256-GCM without paid servers or SMS gateways.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }

    if (showEnlargedQr && uiState.qrCodeBitmap != null) {
        EnlargedQrDialog(
            qrBitmap = uiState.qrCodeBitmap,
            sasCode = uiState.deviceFingerprint,
            onDismiss = { showEnlargedQr = false }
        )
    }
}

@Composable
private fun LiveGuardianRelayCard(
    uiState: CareDoseUiState,
    pairedCount: Int,
    onOpenQrScanner: () -> Unit,
    onSignInGoogleRelay: () -> Unit,
    onSignOutGoogleRelay: () -> Unit,
    onFlushRelayQueue: () -> Unit
) {
    val queuedAlertsCount = uiState.alerts.count {
        it.archivedAt == null && !it.isDemo && it.status == AlertDeliveryStatus.QUEUED
    }
    val statusBadgeText = when (uiState.relayStatus) {
        RelayConnectionStatus.UNCONFIGURED -> "NOT SET UP"
        RelayConnectionStatus.SIGNED_OUT -> "SIGN IN NEEDED"
        RelayConnectionStatus.OFFLINE -> "OFFLINE"
        RelayConnectionStatus.NO_PAIRINGS -> "GUARDIAN NOT PAIRED"
        RelayConnectionStatus.QUEUED -> "ALERT QUEUED ($queuedAlertsCount)"
        RelayConnectionStatus.CONNECTED -> "CONNECTED ($pairedCount PAIRED)"
    }
    val statusDescription = when (uiState.relayStatus) {
        RelayConnectionStatus.UNCONFIGURED ->
            "Live guardian link is not set up. Local reminders and the saved alert queue still work."
        RelayConnectionStatus.SIGNED_OUT ->
            "Sign in with Google once to connect with your paired phone over the live encrypted relay."
        RelayConnectionStatus.OFFLINE ->
            "Phone is offline. Missed-dose alerts stay safely in your local queue and send automatically when reconnected."
        RelayConnectionStatus.NO_PAIRINGS ->
            "Signed in as ${uiState.firebaseUserEmail ?: "Google user"}. Scan a CareDose QR code or accept a request to pair."
        RelayConnectionStatus.QUEUED ->
            "$queuedAlertsCount alert(s) queued — Delivery changes to Delivered only after the guardian phone sends an encrypted receipt."
        RelayConnectionStatus.CONNECTED ->
            "Encrypted Firebase relay active for $pairedCount trusted pairing(s). Guardian receives alerts while CareDose is open."
    }
    val isConnected = uiState.relayStatus == RelayConnectionStatus.CONNECTED
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.5.dp,
            if (isConnected) CareEmerald else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Guardian Link",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isConnected) CareEmeraldContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnected) Color(0xFF065F46) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = statusDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.relayStatus != RelayConnectionStatus.UNCONFIGURED) {
                Text(
                    text = "Note: Guardian receives alerts while CareDose is open.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenQrScanner,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("relay_scan_qr_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan QR")
                }

                if (uiState.isRelayConfigured) {
                    if (uiState.firebaseUserUid == null) {
                        OutlinedButton(
                            onClick = onSignInGoogleRelay,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("relay_google_signin_button")
                        ) {
                            Text("Google Sign-In")
                        }
                    } else {
                        OutlinedButton(
                            onClick = if (queuedAlertsCount > 0) onFlushRelayQueue else onSignOutGoogleRelay,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("relay_secondary_action_button")
                        ) {
                            Text(if (queuedAlertsCount > 0) "Retry Queue" else "Sign Out")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncryptedPairingCard(
    pairing: PairingLink,
    onCallPeer: (String) -> Unit,
    onRevokeOrLeave: () -> Unit
) {
    val isGuardianDevice = pairing.peerRole == UserRole.PATIENT
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, CareEmerald)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pairing.peerName + (pairing.peerRelationship?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${if (isGuardianDevice) "Patient" else "Guardian"} • Connected • SAS ${pairing.sasCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CareEmeraldContainer
                ) {
                    Text(
                        text = "E2EE PAIRED",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF065F46),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pairing.peerPhone?.takeIf { it.isNotBlank() }?.let { phone ->
                    OutlinedButton(
                        onClick = { onCallPeer(phone) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("call_paired_peer_${pairing.pairingId}")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isGuardianDevice) "Call patient" else "Call")
                    }
                }
                OutlinedButton(
                    onClick = onRevokeOrLeave,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("revoke_or_leave_${pairing.pairingId}")
                ) {
                    Text(if (isGuardianDevice) "Leave Patient" else "Revoke Access")
                }
            }
        }
    }
}
