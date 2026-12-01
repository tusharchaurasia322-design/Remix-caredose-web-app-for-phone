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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccessibilitySettings
import com.example.data.model.AppMode
import com.example.data.model.QrSharePreferences
import com.example.data.model.RelayConnectionStatus
import com.example.data.model.UserRole
import com.example.services.I18nService
import com.example.services.TKey
import com.example.ui.components.CaregiverAssistantSettingsCard
import com.example.ui.theme.CareDualButtonBg
import com.example.ui.theme.CareDualButtonText
import com.example.viewmodel.CareDoseUiState

@Composable
fun SettingsScreen(
    uiState: CareDoseUiState,
    onRunSetupAgain: () -> Unit,
    onEraseEverything: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleVoiceCommands: (Boolean) -> Unit,
    onUpdateQrSharePrefs: ((QrSharePreferences) -> QrSharePreferences) -> Unit,
    onToggleDualMode: (Boolean) -> Unit,
    onOpenTestingTab: () -> Unit,
    onTestJoinUrl: (String) -> Unit,
    onOpenHelpTab: () -> Unit,
    onOpenAuditGuide: () -> Unit,
    onSignInGoogleRelay: () -> Unit = {},
    onSignOutGoogleRelay: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onUpdateAccessibilitySettings: ((AccessibilitySettings) -> AccessibilitySettings) -> Unit = {},
    onTestAssistantOnce: () -> Unit = {},
    onPreviewAssistantVoice: () -> Unit = {},
    onRunSelfTest: () -> Unit = {},
    onEnableNotifications: () -> Unit = {},
    onOpenPermissionsScreen: () -> Unit = {},
    onOpenSecurityCenter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val lang = settings.language
    val sharePrefs = uiState.appRolePrefs.qrSharePrefs
    val currentRole = uiState.appRolePrefs.role ?: uiState.myProfile?.role ?: UserRole.PATIENT
    val isDualActive = uiState.appMode == AppMode.DUAL

    var showEraseConfirm by remember { mutableStateOf(false) }
    var showTestJoinDialog by remember { mutableStateOf(false) }
    var testUrlInput by remember { mutableStateOf(uiState.profileQrUrl) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(I18nService.t(TKey.SETTINGS, lang), style = MaterialTheme.typography.headlineSmall)
            }
        }

        // 1. Profile & Role
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Person,
                title = "Profile & Role"
            ) {
                Text(
                    text = "Current Role: ${if (currentRole == UserRole.GUARDIAN) "Guardian / Caregiver" else "Patient"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Active profile: ${uiState.myProfile?.name ?: uiState.activePatient?.name ?: "Not configured"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onRunSetupAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_change_role_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Change role / run setup again")
                }

                OutlinedButton(
                    onClick = { showEraseConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_erase_everything_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Erase everything")
                }
            }
        }

        // 1b. Live Guardian Relay (Optional Firebase + Google Sign-In)
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Shield,
                title = "Live Guardian Link (Optional)"
            ) {
                val statusText = when (uiState.relayStatus) {
                    RelayConnectionStatus.UNCONFIGURED -> "Live guardian link is not set up. Local reminders and the saved alert queue still work."
                    RelayConnectionStatus.SIGNED_OUT -> "Sign in with Google to pair devices and send encrypted alerts while CareDose is open."
                    RelayConnectionStatus.OFFLINE -> "Offline — alerts remain safely queued and will send when connected."
                    RelayConnectionStatus.NO_PAIRINGS -> "Signed in (${uiState.firebaseUserEmail ?: "Google"}), no guardian paired yet."
                    RelayConnectionStatus.QUEUED -> "Alert queued — waiting to confirm delivery from guardian phone."
                    RelayConnectionStatus.CONNECTED -> "Connected (${uiState.firebaseUserEmail ?: "Google"}) — guardian receives alerts while CareDose is open."
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.isRelayConfigured) {
                    if (uiState.firebaseUserUid == null) {
                        Button(
                            onClick = onSignInGoogleRelay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_google_signin_button")
                        ) {
                            Text("Sign in with Google")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSignOutGoogleRelay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_google_signout_button")
                        ) {
                            Text("Sign out (${uiState.firebaseUserEmail ?: "Google Account"})")
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenQrScanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_scan_qr_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan CareDose QR")
                }
            }
        }

        // 1c. Notifications & Background Reminders
        item {
            SettingsSectionCard(
                icon = Icons.Filled.NotificationsActive,
                title = "Medication Notifications"
            ) {
                if (!uiState.hasNotificationPermission || uiState.notificationPermissionDenied) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_notification_warning_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Notifications are currently turned off. Enable notifications so CareDose can remind you even when the app is closed.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = onEnableNotifications,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_enable_notifications_button")
                            ) {
                                Text("Enable Notifications")
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Notifications are allowed for scheduled dose reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "For reminders when the app is closed, allow notifications and keep battery optimization unrestricted for CareDose.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                val health = uiState.permissionHealth
                Text(
                    text = "Delivery Permissions Ready: ${health.grantedCount} / 6 (Mic, Notifications, Exact Alarms, Lock-Screen, Overlay, Battery)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (health.hasCriticalReminderGap) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onOpenPermissionsScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_permissions_button")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Check All Permissions & Delivery")
                }
            }
        }

        // 1d. Security & Privacy Center
        item {
            val posture = uiState.securityPosture
            val sec = uiState.securityPrefs
            SettingsSectionCard(
                icon = Icons.Filled.Shield,
                title = "Security & Privacy Center"
            ) {
                Text(
                    text = "Posture: ${posture.scorePercent}% Hardened (${posture.passedCount}/${posture.totalCount} protections active)",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (posture.scorePercent >= 80) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "App Lock: ${if (sec.appLockEnabled) "ON" else "OFF"} • Screen Privacy: ${if (sec.flagSecureEnabled) "ON" else "OFF"} • NLP Mode: ${if (sec.strictLocalNlpOnly) "Local-Only" else "Gemini NLP (PII Redacted=${sec.redactCloudNlpPii})"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenSecurityCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_security_button")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Security & Privacy Center")
                }
            }
        }

        // 2. Accessibility
        item {
            SettingsSectionCard(
                icon = Icons.Filled.AccessibilityNew,
                title = "Accessibility"
            ) {
                Text(
                    text = "High Contrast: ${if (settings.highContrast) "ON" else "OFF"} • Font: ${settings.fontSize.name} • TTS: ${if (settings.ttsEnabled) "ON" else "OFF"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_a11y_button")
                ) {
                    Text(I18nService.t(TKey.ACCESSIBILITY_SETTINGS, lang))
                }
            }
        }

        // 3. Language
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Language,
                title = I18nService.t(TKey.LANGUAGE, lang)
            ) {
                Text(
                    text = "Current Language: ${lang.nativeName} (${lang.displayName})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_change_language_button")
                ) {
                    Text("Choose Language (12 supported)")
                }
            }
        }

        // 4. Voice
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Mic,
                title = "Voice"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(I18nService.t(TKey.VOICE_COMMANDS, lang), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Say 'CareDose, I took my medicine' to confirm doses hands-free.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.voiceCommandsEnabled,
                        onCheckedChange = onToggleVoiceCommands
                    )
                }

                HorizontalDivider()

                CaregiverAssistantSettingsCard(
                    settings = settings,
                    availableVoices = uiState.availableVoices,
                    voiceStatus = uiState.voiceStatus,
                    hasMicPermission = uiState.hasMicPermission,
                    isSpeechAvailable = uiState.isSpeechRecognitionAvailable,
                    testHeardText = uiState.assistantTestHeard,
                    testReplyText = uiState.assistantTestReply,
                    isPatientRole = currentRole == UserRole.PATIENT || isDualActive,
                    onUpdateSettings = onUpdateAccessibilitySettings,
                    onPreviewVoice = onPreviewAssistantVoice,
                    onTestOnce = onTestAssistantOnce
                )
            }
        }

        // 5. Privacy (what the QR shares)
        item {
            SettingsSectionCard(
                icon = Icons.Filled.PrivacyTip,
                title = "Privacy — What the QR Shares"
            ) {
                Text(
                    text = "Control which fields appear when someone scans your Profile QR code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PrivacySwitchRow("Name", sharePrefs.includeName) { v ->
                    onUpdateQrSharePrefs { it.copy(includeName = v) }
                }
                PrivacySwitchRow("Age", sharePrefs.includeAge) { v ->
                    onUpdateQrSharePrefs { it.copy(includeAge = v) }
                }
                PrivacySwitchRow("Phone", sharePrefs.includePhone) { v ->
                    onUpdateQrSharePrefs { it.copy(includePhone = v) }
                }
                PrivacySwitchRow("Condition", sharePrefs.includeCondition) { v ->
                    onUpdateQrSharePrefs { it.copy(includeCondition = v) }
                }
                PrivacySwitchRow("Disability", sharePrefs.includeDisability) { v ->
                    onUpdateQrSharePrefs { it.copy(includeDisability = v) }
                }
                PrivacySwitchRow("Medicines and schedule", sharePrefs.includeMedicines) { v ->
                    onUpdateQrSharePrefs { it.copy(includeMedicines = v) }
                }
            }
        }

        // 6. Developer / Testing (Dual Mode + Test / Audit)
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Science,
                title = "Developer / Testing"
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDualActive) CareDualButtonBg else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = I18nService.t(TKey.DUAL_MODE, lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isDualActive) CareDualButtonText else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Preview Patient & Guardian roles together for testing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDualActive) CareDualButtonText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDualActive,
                            onCheckedChange = onToggleDualMode,
                            modifier = Modifier.testTag("settings_dual_mode_switch")
                        )
                    }
                }

                Button(
                    onClick = onOpenTestingTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_test_audit_button")
                ) {
                    Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Test / Audit Suite")
                }

                OutlinedButton(
                    onClick = {
                        testUrlInput = uiState.profileQrUrl
                        showTestJoinDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_test_qr_join_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Decode #/join?d=... QR Link")
                }

                HorizontalDivider()

                Button(
                    onClick = onRunSelfTest,
                    enabled = !uiState.isRunningSelfTest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_run_self_test_button")
                ) {
                    Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (uiState.isRunningSelfTest) "Running self-test..." else "Run self-test")
                }

                uiState.selfTestReport?.let { report ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (report.allPassed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("self_test_report_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total: ${report.passedCount} / ${report.totalCount} PASS",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.allPassed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "${report.durationMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Isolated DB: ${report.dbNameUsed} (deleted after run: ${report.dbDeletedAfterRun})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            report.checks.forEach { check ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (check.passed) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    ) {
                                        Text(
                                            text = if (check.passed) "PASS" else "FAIL",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (check.passed) {
                                                MaterialTheme.colorScheme.onTertiary
                                            } else {
                                                MaterialTheme.colorScheme.onError
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${check.number}. ${check.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = check.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Help
        item {
            SettingsSectionCard(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = I18nService.t(TKey.HELP_TAB, lang)
            ) {
                OutlinedButton(
                    onClick = onOpenHelpTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_help_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(I18nService.t(TKey.HELP_AND_SUPPORT, lang))
                }
                OutlinedButton(
                    onClick = onOpenAuditGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Architecture & Audit Guide")
                }
            }
        }

        // 8. About
        item {
            SettingsSectionCard(
                icon = Icons.Filled.Info,
                title = "About CareDose"
            ) {
                Text(
                    text = "CareDose v1.0 • Zero-Cost Offline Medication & Guardian Shield",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "All reminders, 48-hour Silence Watchdog checks, Room SQLite data, ECDH P-256 + AES-256-GCM cryptography, and QR profile links operate 100% locally on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showEraseConfirm) {
        AlertDialog(
            onDismissRequest = { showEraseConfirm = false },
            title = { Text("Erase Everything?") },
            text = {
                Text(
                    "This permanently deletes all patients, medicines, dose history, guardians, alerts, and your profile on this device. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEraseConfirm = false
                        onEraseEverything()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_erase_everything_button")
                ) {
                    Text("Erase Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTestJoinDialog) {
        AlertDialog(
            onDismissRequest = { showTestJoinDialog = false },
            title = { Text("Open #/join?d=... Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a CareDose profile QR link to preview the scanned person card:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = testUrlInput,
                        onValueChange = { testUrlInput = it },
                        label = { Text("Profile Join URL") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTestJoinDialog = false
                        onTestJoinUrl(testUrlInput)
                    }
                ) {
                    Text("Decode & Preview")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTestJoinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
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
private fun PrivacySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
