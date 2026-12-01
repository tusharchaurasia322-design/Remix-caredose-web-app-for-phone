package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.SecurityAuditEntry
import com.example.services.DeviceSecurityInspector
import com.example.services.IndiaTime
import com.example.services.SecurityPostureReport
import com.example.services.SecurityPreferencesState

@Composable
fun SecurityCenterScreen(
    securityPrefs: SecurityPreferencesState,
    posture: SecurityPostureReport,
    auditLog: List<SecurityAuditEntry>,
    deviceFingerprint: String,
    onBack: () -> Unit,
    onSetCustomPin: (String) -> Unit,
    onRemoveCustomPin: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleBiometricUnlock: (Boolean) -> Unit,
    onSetAutoLockTimeout: (Int) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onToggleScreenshotDetection: (Boolean) -> Unit,
    onToggleStrictLocalNlpOnly: (Boolean) -> Unit,
    onToggleRedactCloudNlpPii: (Boolean) -> Unit,
    onToggleRequireSignedQr: (Boolean) -> Unit,
    onLockAppNow: () -> Unit,
    onRotateKeys: () -> Unit,
    onClearAuditLog: () -> Unit,
    onPanicWipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val canBiometric = remember(context) { DeviceSecurityInspector.canUseDeviceBiometrics(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirmInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showPanicWipeConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("security_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("security_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Security & Privacy Center",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Keystore vault, App Lock, Screen privacy & NLP safeguards",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Security Posture Card
        item {
            SecuritySectionCard(
                icon = Icons.Filled.VerifiedUser,
                title = "Security Posture (${posture.passedCount}/${posture.totalCount} active)"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${posture.scorePercent}% Hardened",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (posture.scorePercent >= 80) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "SAS: $deviceFingerprint",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (posture.scorePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )

                posture.checks.forEach { check ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = if (check.passed) "Passed" else "Attention needed",
                            tint = if (check.passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = check.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = check.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. App Lock, Biometrics & PBKDF2 PIN
        item {
            SecuritySectionCard(
                icon = Icons.Filled.Lock,
                title = "App Lock & Biometric Vault"
            ) {
                SecurityToggleRow(
                    title = "Enable App Lock",
                    subtitle = "Require Biometrics or CareDose PIN to view records. Urgent due-dose safety alarms remain accessible.",
                    checked = securityPrefs.appLockEnabled,
                    onCheckedChange = onToggleAppLock,
                    testTag = "security_toggle_app_lock"
                )

                SecurityToggleRow(
                    title = "Biometric & Device Lock Unlock",
                    subtitle = if (canBiometric) "Allow fingerprint, face, or OS credential unlock." else "Device lock screen not enrolled; use CareDose PIN.",
                    checked = securityPrefs.biometricUnlockEnabled,
                    enabled = canBiometric,
                    onCheckedChange = onToggleBiometricUnlock,
                    testTag = "security_toggle_biometric"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pinInput = ""
                            pinConfirmInput = ""
                            pinError = null
                            showPinDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("security_set_pin_button")
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (securityPrefs.hasCustomPin) "Change PIN" else "Set App PIN")
                    }
                    if (securityPrefs.hasCustomPin) {
                        OutlinedButton(
                            onClick = onRemoveCustomPin,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("security_remove_pin_button")
                        ) {
                            Text("Remove PIN")
                        }
                    }
                }

                Text(
                    text = "Auto-lock after backgrounding",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0 to "Immediate",
                        30 to "30s",
                        60 to "1 min",
                        300 to "5 min"
                    ).forEach { (sec, label) ->
                        FilterChip(
                            selected = securityPrefs.autoLockTimeoutSec == sec,
                            onClick = { onSetAutoLockTimeout(sec) },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onLockAppNow,
                    enabled = securityPrefs.hasCustomPin || canBiometric,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("security_lock_now_button")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lock CareDose Now")
                }
            }
        }

        // 3. Screen Capture, Tapjacking & Storage Protection
        item {
            SecuritySectionCard(
                icon = Icons.Filled.PrivacyTip,
                title = "Screen, Tapjacking & Storage Privacy"
            ) {
                SecurityToggleRow(
                    title = "Block Screenshots & Recents Preview (FLAG_SECURE)",
                    subtitle = "Prevents screen recording, screenshots, and sensitive content in Recent Apps.",
                    checked = securityPrefs.flagSecureEnabled,
                    onCheckedChange = onToggleFlagSecure,
                    testTag = "security_toggle_flag_secure"
                )
                SecurityToggleRow(
                    title = "Screenshot Attempt Detection",
                    subtitle = "Detects OS screen captures on Android 14+ and logs them to the audit trail.",
                    checked = securityPrefs.screenshotDetectionEnabled,
                    onCheckedChange = onToggleScreenshotDetection,
                    testTag = "security_toggle_screenshot_detect"
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Always active: Tapjacking overlay filter (filterTouchesWhenObscured), HTTPS-only Network Config, Hardware Keystore AES-256-GCM sealing, and Android cloud-backup exclusion for medical records & voice notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 4. NLP Privacy & Cryptographic Identity
        item {
            SecuritySectionCard(
                icon = Icons.Filled.Psychology,
                title = "Cloud NLP Privacy & Cryptography"
            ) {
                SecurityToggleRow(
                    title = "Strict Local-Only NLP",
                    subtitle = "Process all voice commands and schedule summaries strictly on-device without calling Gemini NLP.",
                    checked = securityPrefs.strictLocalNlpOnly,
                    onCheckedChange = onToggleStrictLocalNlpOnly,
                    testTag = "security_toggle_strict_local_nlp"
                )
                SecurityToggleRow(
                    title = "Auto-Redact PII Before Cloud NLP",
                    subtitle = "Masks phone numbers, emails, Aadhaar/ID patterns before sending voice commands to Gemini NLP.",
                    checked = securityPrefs.redactCloudNlpPii,
                    enabled = !securityPrefs.strictLocalNlpOnly,
                    onCheckedChange = onToggleRedactCloudNlpPii,
                    testTag = "security_toggle_redact_pii"
                )
                SecurityToggleRow(
                    title = "Require ECDSA-Signed Fresh QRs (<24h)",
                    subtitle = "Rejects unsigned or expired profile QR codes during pairing.",
                    checked = securityPrefs.requireSignedQr,
                    onCheckedChange = onToggleRequireSignedQr,
                    testTag = "security_toggle_signed_qr"
                )

                OutlinedButton(
                    onClick = onRotateKeys,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("security_rotate_keys_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rotate ECDH P-256 Identity Keys")
                }
            }
        }

        // 5. Security Audit Trail
        item {
            SecuritySectionCard(
                icon = Icons.Filled.Security,
                title = "Security Audit Log (${auditLog.size})"
            ) {
                if (auditLog.isEmpty()) {
                    Text(
                        text = "No security events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    auditLog.take(15).forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${entry.category} (${entry.severity})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.severity == "WARN") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = IndiaTime.format("dd MMM, h:mm a", entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    TextButton(
                        onClick = onClearAuditLog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("security_clear_audit_button")
                    ) {
                        Text("Clear Security Audit Log")
                    }
                }
            }
        }

        // 6. Panic Wipe
        item {
            SecuritySectionCard(
                icon = Icons.Filled.Shield,
                title = "Emergency Panic Wipe"
            ) {
                Text(
                    text = "Immediately destroys the Android Keystore master key, clears the Room database, deletes voice recordings & bottle photos, and signs out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { showPanicWipeConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("security_panic_wipe_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Panic Wipe Device Vault", fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (securityPrefs.hasCustomPin) "Change CareDose PIN" else "Set CareDose PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter a 4 to 8 digit PIN. Stored with salted PBKDF2-HMAC-SHA256 and Keystore sealing.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { value ->
                            pinInput = value.filter { it.isDigit() }.take(8)
                            pinError = null
                        },
                        label = { Text("New PIN (4-8 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_new_pin_input")
                    )
                    OutlinedTextField(
                        value = pinConfirmInput,
                        onValueChange = { value ->
                            pinConfirmInput = value.filter { it.isDigit() }.take(8)
                            pinError = null
                        },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_confirm_pin_input")
                    )
                    if (!pinError.isNullOrBlank()) {
                        Text(
                            text = pinError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pinInput.length !in 4..8 -> pinError = "PIN must be 4 to 8 digits."
                            pinInput != pinConfirmInput -> pinError = "PINs do not match."
                            else -> {
                                onSetCustomPin(pinInput)
                                showPinDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("security_save_pin_confirm_button")
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPanicWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showPanicWipeConfirm = false },
            title = { Text("Confirm Panic Wipe?") },
            text = {
                Text(
                    "This destroys your Keystore encryption key, wipes all medication schedules, guardian links, PINs, bottle photos, and voice notes permanently."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPanicWipeConfirm = false
                        onPanicWipe()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("security_confirm_panic_wipe_button")
                ) {
                    Text("Wipe Everything Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPanicWipeConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SecuritySectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SecurityToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}
