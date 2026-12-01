package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AccessibilitySettings
import com.example.data.model.AppMode
import com.example.data.model.DoseAlertStatus
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianProfile
import com.example.data.model.Medicine
import com.example.data.model.PairingStatus
import com.example.data.model.PatientProfile
import com.example.data.model.TimedReminder
import com.example.data.model.TimedReminderStatus
import com.example.services.CaregiverAssistantEngine
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.TKey
import com.example.ui.components.PillColorCatalog
import com.example.ui.components.SilenceWatchdogBanner
import com.example.ui.theme.CareRose
import com.example.ui.theme.CareTealContainer
import com.example.ui.theme.CareTealDark
import com.example.ui.theme.CareTealPrimary
import com.example.viewmodel.CareDoseUiState
import java.io.File

@Composable
fun ScheduleScreen(
    uiState: CareDoseUiState,
    onAddPatient: () -> Unit,
    onEditPatient: (PatientProfile) -> Unit,
    onDeletePatient: (String) -> Unit,
    onAddGuardian: () -> Unit,
    onAddMedicine: () -> Unit,
    onLoadDemo: () -> Unit,
    onCheckInSafe: () -> Unit,
    onConfirmDose: (DoseEvent, Medicine, Boolean) -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenGuardians: () -> Unit = {},
    onConfirmTimedReminder: (TimedReminder, Boolean) -> Unit = { _, _ -> },
    onSnoozeTimedReminder: (TimedReminder) -> Unit = {},
    onDeleteTimedReminder: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val lang = settings.language
    val isGuardianMode = uiState.appMode == AppMode.GUARDIAN
    val pairedPatientIds = remember(uiState.pairings) {
        uiState.pairings
            .filter { it.status == PairingStatus.PAIRED && !it.linkedPatientId.isNullOrBlank() }
            .mapNotNull { it.linkedPatientId }
            .toSet()
    }
    val visiblePatient = if (isGuardianMode) {
        uiState.patients.firstOrNull {
            it.id == uiState.activePatient?.id && (it.id in pairedPatientIds || it.isDemo)
        } ?: uiState.patients.firstOrNull { it.id in pairedPatientIds || it.isDemo }
    } else {
        uiState.activePatient
    }
    val activePatient = visiblePatient
    var pendingTremorDoseKey by remember { mutableStateOf<String?>(null) }
    var patientToDelete by remember { mutableStateOf<PatientProfile?>(null) }

    val todayDoses = uiState.todayDoses
    val takenCount = todayDoses.count { it.status == DoseStatus.CONFIRMED_YES }
    val pendingCount = todayDoses.count { it.status == DoseStatus.PENDING }
    val missedCount = todayDoses.count { it.status == DoseStatus.MISSED || it.status == DoseStatus.CONFIRMED_NO }
    val totalCount = todayDoses.size
    val progressPct = if (totalCount > 0) (takenCount * 100) / totalCount else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Alerts Attention Banner (matches reference screenshot)
        if (uiState.activeAlerts.isNotEmpty()) {
            item {
                val gradient = if (settings.highContrast) {
                    Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error))
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFFF43F5E), Color(0xFFE11D48)))
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(gradient)
                        .clickable { onOpenGuardians() }
                        .testTag("schedule_active_alerts_banner"),
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .background(gradient)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Active Alerts",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${uiState.activeAlerts.size} ${I18nService.t(TKey.UNRESOLVED_ALERTS, lang).uppercase()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Tap to open Guardian Action Center and confirm doses.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.95f)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Guardian Action Center",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Empty-First Onboarding Card OR Active Patient Card
        if (activePatient == null) {
            item {
                if (isGuardianMode) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No Paired Patients Yet",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "As a Guardian, you only see patients who have mutually paired with your phone. Scan a Patient QR code in the Guardians tab to connect.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenGuardians,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Open Guardians & Scan QR")
                            }
                        }
                    }
                } else {
                    EmptyOnboardingCard(
                        settings = settings,
                        onAddPatient = onAddPatient,
                        onAddGuardian = onAddGuardian,
                        onLoadDemo = onLoadDemo
                    )
                }
            }
        } else {
            item {
                PatientSummaryCard(
                    patient = activePatient,
                    guardians = uiState.guardians,
                    settings = settings,
                    onEdit = { onEditPatient(activePatient) },
                    onDelete = { patientToDelete = activePatient },
                    onAddGuardian = onAddGuardian
                )
            }

            item {
                SilenceWatchdogBanner(
                    patient = activePatient,
                    hasActiveMedicines = uiState.medicines.any { it.isActive },
                    nowMs = uiState.nowTickMs,
                    settings = settings,
                    onCheckInSafe = onCheckInSafe
                )
            }
        }

        // Today's Regimen & Progress Card (always visible like reference screenshot)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = I18nService.t(TKey.TODAYS_REGIMEN, lang),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "$takenCount ${I18nService.t(TKey.DOSES_TAKEN, lang)} • $pendingCount ${I18nService.t(TKey.DOSES_PENDING, lang)}" +
                                    if (missedCount > 0) " • $missedCount ${I18nService.t(TKey.DOSES_MISSED, lang)}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onAddMedicine,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("schedule_add_med_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(I18nService.t(TKey.ADD_MEDICINE, lang), style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = I18nService.t(TKey.DAILY_PROGRESS, lang),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "$takenCount / $totalCount doses ($progressPct%)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    LinearProgressIndicator(
                        progress = { if (totalCount > 0) takenCount.toFloat() / totalCount.toFloat() else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )

                    if (todayDoses.isEmpty()) {
                        Text(
                            text = I18nService.t(TKey.NO_DOSES_TODAY, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.upcomingTomorrowSummaries.isNotEmpty() && !isGuardianMode) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Scheduled for tomorrow (IST): ${uiState.upcomingTomorrowSummaries.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        if (todayDoses.isNotEmpty()) {
            val visibleDoses = if (settings.simplifiedMode && pendingCount > 0) {
                todayDoses.filter { it.status != DoseStatus.CONFIRMED_YES }
            } else {
                todayDoses
            }

            items(visibleDoses, key = { it.id }) { dose ->
                val med = uiState.medicines.firstOrNull { it.id == dose.medicineId }
                DoseCard(
                    dose = dose,
                    med = med,
                    settings = settings,
                    pendingTremorDoseKey = pendingTremorDoseKey,
                    onSetTremorKey = { pendingTremorDoseKey = it },
                    onConfirmDose = onConfirmDose,
                    onSpeakText = onSpeakText
                )
            }
        }

        val activeTimedReminders = uiState.timedReminders.filter {
            it.status == TimedReminderStatus.PENDING || it.status == TimedReminderStatus.SNOOZED
        }
        if (activeTimedReminders.isNotEmpty() && !isGuardianMode) {
            item {
                Text(
                    text = "One-Time Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(activeTimedReminders, key = { "timed_${it.id}" }) { reminder ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("timed_reminder_card_${reminder.id}")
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = reminder.medicineName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val timeDesc = CaregiverAssistantEngine.formatShortTime(reminder.triggerAtMs)
                                    val doseLabel = if (reminder.dosage.isNotBlank()) "${reminder.dosage} • " else ""
                                    Text(
                                        text = "${doseLabel}Fires at $timeDesc",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteTimedReminder(reminder.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete reminder",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onConfirmTimedReminder(reminder, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Taken")
                            }
                            OutlinedButton(
                                onClick = { onSnoozeTimedReminder(reminder) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Snooze 5m")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }

    patientToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { patientToDelete = null },
            title = { Text(I18nService.t(TKey.DELETE_PATIENT, lang)) },
            text = { Text(I18nService.t(TKey.CONFIRM_DELETE_PATIENT, lang)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePatient(target.id)
                        patientToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_patient_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { patientToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmptyOnboardingCard(
    settings: AccessibilitySettings,
    onAddPatient: () -> Unit,
    onAddGuardian: () -> Unit,
    onLoadDemo: () -> Unit
) {
    val lang = settings.language
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            2.dp,
            if (settings.highContrast) MaterialTheme.colorScheme.primary else Color(0xFF5EEAD4)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (settings.highContrast) MaterialTheme.colorScheme.primary else CareTealPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = if (settings.highContrast) Color.Black else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = I18nService.t(TKey.PATIENT_AND_GUARDIAN_PROFILE, lang),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (settings.highContrast) MaterialTheme.colorScheme.surfaceVariant else CareTealContainer,
                        border = BorderStroke(1.dp, if (settings.highContrast) MaterialTheme.colorScheme.primary else CareTealPrimary)
                    ) {
                        Text(
                            text = "EMPTY • SETUP REQUIRED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.highContrast) MaterialTheme.colorScheme.primary else CareTealDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = I18nService.t(TKey.PATIENT_INFO_EMPTY_DESC, lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onAddPatient,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("empty_add_patient_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("+ ${I18nService.t(TKey.ADD_PATIENT_INFO, lang)}", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = onAddGuardian,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("empty_add_guardian_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("+ ${I18nService.t(TKey.ADD_GUARDIAN_INFO, lang)}", style = MaterialTheme.typography.labelLarge)
            }

            HorizontalDivider()

            TextButton(
                onClick = onLoadDemo,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("load_sample_demo_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(I18nService.t(TKey.LOAD_DEMO_PROFILE, lang), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PatientSummaryCard(
    patient: PatientProfile,
    guardians: List<GuardianProfile>,
    settings: AccessibilitySettings,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddGuardian: () -> Unit
) {
    val lang = settings.language
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = I18nService.t(TKey.PATIENT_AND_GUARDIAN_PROFILE, lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = patient.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    val meta = listOfNotNull(patient.dob, patient.phone).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("edit_patient_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = I18nService.t(TKey.EDIT_PATIENT, lang))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_patient_button")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = I18nService.t(TKey.DELETE_PATIENT, lang),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (guardians.isEmpty()) {
                Surface(
                    onClick = onAddGuardian,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("link_guardian_prompt")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = I18nService.t(TKey.NO_GUARDIAN_LINKED, lang),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                Text(
                    text = "Guardians: ${guardians.joinToString { "${it.name} (${it.relationship})" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DoseCard(
    dose: DoseEvent,
    med: Medicine?,
    settings: AccessibilitySettings,
    pendingTremorDoseKey: String?,
    onSetTremorKey: (String?) -> Unit,
    onConfirmDose: (DoseEvent, Medicine, Boolean) -> Unit,
    onSpeakText: (String) -> Unit
) {
    val lang = settings.language
    val timeStr = remember(dose.scheduledTime) {
        "${IndiaTime.format12HourPadded(dose.scheduledTime)} IST"
    }
    val isPending = dose.status == DoseStatus.PENDING
    val isTaken = dose.status == DoseStatus.CONFIRMED_YES
    val isMissedOrDeclined = dose.status == DoseStatus.MISSED || dose.status == DoseStatus.CONFIRMED_NO

    val borderColor = when {
        settings.highContrast -> MaterialTheme.colorScheme.primary
        isTaken -> MaterialTheme.colorScheme.tertiary
        isMissedOrDeclined -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }

    val buttonMinHeight = if (settings.largeButtonMode) 68.dp else 54.dp

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (settings.highContrast) 2.dp else 1.dp, borderColor),
        modifier = Modifier.testTag("dose_card_${dose.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val photoFile = med?.photoPath?.let { File(it) }
                    if (photoFile != null && photoFile.exists()) {
                        AsyncImage(
                            model = photoFile,
                            contentDescription = med.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Medication,
                                contentDescription = med?.name ?: "Medication",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = med?.name ?: "Medication",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (!med?.dosage.isNullOrBlank()) {
                                Text(
                                    text = med?.dosage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val medColorLabel = med?.pillColor?.trim().orEmpty()
                            if (medColorLabel.isNotBlank()) {
                                val swatchColor = PillColorCatalog.resolveColorOrNull(medColorLabel)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (swatchColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                    }
                                    Text(
                                        text = medColorLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (med != null) {
                            val isLow = med.totalStock <= med.lowStockThreshold
                            Text(
                                text = if (isLow) {
                                    "Low Stock: ${med.totalStock} ${med.unitType} left"
                                } else {
                                    "Stock: ${med.totalStock} ${med.unitType} left"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (!med?.instructions.isNullOrBlank()) {
                            Text(
                                text = med?.instructions.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = when {
                            isTaken -> MaterialTheme.colorScheme.tertiaryContainer
                            isMissedOrDeclined -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (isTaken) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                            } else if (isMissedOrDeclined) {
                                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = when (dose.status) {
                                    DoseStatus.CONFIRMED_YES -> I18nService.t(TKey.DOSES_TAKEN, lang)
                                    DoseStatus.CONFIRMED_NO -> "DECLINED"
                                    DoseStatus.MISSED -> "MISSED"
                                    DoseStatus.PENDING -> I18nService.t(TKey.DOSES_PENDING, lang)
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onSpeakText("${med?.name ?: "Medicine"}, ${med?.dosage.orEmpty()}, $timeStr. ${med?.instructions.orEmpty()}")
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("read_aloud_${dose.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = I18nService.t(TKey.READ_ALOUD, lang)
                        )
                    }
                }
            }

            if (isPending && med != null) {
                val yesKey = "${dose.id}_YES"
                val noKey = "${dose.id}_NO"
                if (pendingTremorDoseKey == yesKey || pendingTremorDoseKey == noKey) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = I18nService.t(TKey.TAP_AGAIN_TO_CONFIRM, lang),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (settings.confirmationSafeguard && pendingTremorDoseKey != yesKey) {
                                onSetTremorKey(yesKey)
                            } else {
                                onSetTremorKey(null)
                                onConfirmDose(dose, med, true)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = buttonMinHeight)
                            .testTag("dose_yes_${dose.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(I18nService.t(TKey.CONFIRM_TAKEN_YES, lang), fontWeight = FontWeight.Bold)
                            Text(
                                I18nService.t(TKey.CONFIRM_TAKEN_YES_SUB, lang),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (settings.confirmationSafeguard && pendingTremorDoseKey != noKey) {
                                onSetTremorKey(noKey)
                            } else {
                                onSetTremorKey(null)
                                onConfirmDose(dose, med, false)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CareRose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = buttonMinHeight)
                            .testTag("dose_no_${dose.id}")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(I18nService.t(TKey.CONFIRM_NOT_TAKEN_NO, lang), fontWeight = FontWeight.Bold)
                            Text(
                                I18nService.t(TKey.CONFIRM_NOT_TAKEN_NO_SUB, lang),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            } else if (isTaken) {
                val confirmedTime = dose.confirmedAt?.let {
                    "${IndiaTime.format12HourPadded(it)} IST"
                } ?: timeStr
                val leftText = med?.let { " • ${it.totalStock} ${it.unitType} left" }.orEmpty()
                Text(
                    text = "${I18nService.t(TKey.DOSE_RECORDED_AT, lang)}: $confirmedTime$leftText • ${I18nService.t(TKey.CONSCIOUS_CHECK_IN, lang)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (isMissedOrDeclined && med != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val alertStatusText = when (dose.alertStatus) {
                        DoseAlertStatus.QUEUED -> "Alert queued (awaiting guardian receipt)"
                        DoseAlertStatus.DELIVERED -> "Guardian received alert"
                        DoseAlertStatus.ACKNOWLEDGED -> "Guardian acknowledged"
                        DoseAlertStatus.LOCAL_ONLY -> "Saved locally"
                        DoseAlertStatus.NOT_APPLICABLE -> "Pending alert"
                    }
                    Text(
                        text = alertStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dose.alertStatus == DoseAlertStatus.ACKNOWLEDGED || dose.alertStatus == DoseAlertStatus.DELIVERED) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    TextButton(
                        onClick = { onConfirmDose(dose, med, true) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(I18nService.t(TKey.CHANGE_TO_YES, lang))
                    }
                }
            }
        }
    }
}
