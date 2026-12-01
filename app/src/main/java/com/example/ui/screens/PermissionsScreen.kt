package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.services.PermissionHealthHelper
import com.example.services.PermissionHealthState

@Composable
fun PermissionsScreen(
    health: PermissionHealthState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> onRefresh() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> onRefresh() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("permissions_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("permissions_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Permissions & Delivery", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("permissions_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh status")
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (health.hasCriticalReminderGap) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (health.hasCriticalReminderGap) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${health.grantedCount} / 6 permissions ready",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (health.hasCriticalReminderGap) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                    Text(
                        text = if (health.hasCriticalReminderGap) {
                            "Some background delivery permissions are missing. CareDose falls back to standard notifications where possible, but enabling the items below ensures reliable lock-screen and closed-app alarms."
                        } else {
                            "All critical reminder and voice permissions are enabled for reliable alarms — no sign-in or cloud required."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (health.hasCriticalReminderGap) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
            }
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.Mic,
                title = "Microphone",
                granted = health.microphoneGranted,
                requiredLabel = "For Voice Commands & Custom Voice Notes",
                explanation = "Allows tap-to-talk commands and recording custom reminder voice clips. Touch buttons continue working if denied.",
                fallbackNote = "Fallback if denied: Manual forms, YES/NO buttons, and TTS spoken reminders still work.",
                actionLabel = if (health.microphoneGranted) "Allowed" else "Allow Microphone",
                onAction = {
                    if (!health.microphoneGranted) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        PermissionHealthHelper.openAppDetailsSettings(context)
                    }
                },
                testTag = "perm_card_mic"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.NotificationsActive,
                title = "Notifications",
                granted = health.notificationsGranted,
                requiredLabel = "Required for Background Alarms",
                explanation = "Posts high-priority dose reminders with Taken, Not Taken, and Snooze buttons even when the app is closed.",
                fallbackNote = "Fallback if denied: Only in-app popups work while CareDose is open on screen.",
                actionLabel = if (health.notificationsGranted) "Manage" else "Allow Notifications",
                onAction = {
                    if (!health.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PermissionHealthHelper.openNotificationSettings(context)
                    }
                },
                testTag = "perm_card_notifications"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.Alarm,
                title = "Alarms & Reminders (Exact Alarms)",
                granted = health.exactAlarmsGranted,
                requiredLabel = "For Exact-Minute Dose Timing",
                explanation = "Allows AlarmManager to wake the device at the exact scheduled minute or 'in 5 minutes' timer.",
                fallbackNote = "Fallback if denied: CareDose falls back to inexact alarms, which Android may delay under battery saving.",
                actionLabel = if (health.exactAlarmsGranted) "Allowed" else "Open Alarm Settings",
                onAction = { PermissionHealthHelper.openExactAlarmSettings(context) },
                testTag = "perm_card_exact_alarms"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.OpenInFull,
                title = "Full-Screen Intent (Lock Screen Alarm)",
                granted = health.fullScreenIntentGranted,
                requiredLabel = "Shows Reminder Card When Screen Is Locked",
                explanation = "Displays the Taken / Not Taken / Snooze alarm card immediately over the lock screen when a dose is due.",
                fallbackNote = "Fallback if denied: High-priority heads-up notification with action buttons is shown instead.",
                actionLabel = if (health.fullScreenIntentGranted) "Allowed" else "Open Full-Screen Settings",
                onAction = { PermissionHealthHelper.openFullScreenIntentSettings(context) },
                testTag = "perm_card_full_screen"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.Layers,
                title = "Display Over Other Apps (Optional)",
                granted = health.overlayGranted,
                requiredLabel = "Optional Floating Pop-Up Over Other Apps",
                explanation = "If allowed, CareDose can display a floating reminder card while you are reading or using another app.",
                fallbackNote = "Fallback if denied: High-priority alarm notification with Taken, Not Taken, and Snooze is posted.",
                actionLabel = if (health.overlayGranted) "Manage Overlay" else "Allow Overlay (Optional)",
                onAction = { PermissionHealthHelper.openOverlaySettings(context) },
                testTag = "perm_card_overlay"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Filled.BatteryChargingFull,
                title = "Unrestricted Battery Usage",
                granted = health.batteryUnrestricted,
                requiredLabel = "Prevents OEM Background Killing",
                explanation = "Stops Android from delaying exact alarms or foreground alarm audio during Doze mode.",
                fallbackNote = "Fallback if restricted: Alarms may be batched during deep sleep on some phones.",
                actionLabel = if (health.batteryUnrestricted) "Unrestricted" else "Open Battery Settings",
                onAction = { PermissionHealthHelper.openBatteryOptimizationSettings(context) },
                testTag = "perm_card_battery"
            )
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    requiredLabel: String,
    explanation: String,
    fallbackNote: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(requiredLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (granted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (granted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (granted) "GRANTED" else "MISSING",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (granted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Text(explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            if (!granted) {
                Text(fallbackNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (granted) {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(actionLabel)
                }
            } else {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
