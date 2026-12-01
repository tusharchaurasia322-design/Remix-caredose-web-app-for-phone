package com.example.ui.modals

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.AccessibilitySettings
import com.example.data.model.AddMedicineVoiceDraft
import com.example.data.model.Medicine
import com.example.data.model.VoiceAddKind
import com.example.data.model.VoiceSessionUiState
import com.example.services.EarlyReminderScheduler
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.TKey
import com.example.services.VoiceNotePlaybackState
import com.example.ui.components.PillColorCatalog
import java.io.File
import java.util.Calendar
import java.util.Locale

private fun formatTime12HourAmPm(hhmm: String): String {
    val parts = hhmm.split(":")
    val hour24 = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return hhmm
    val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineFormContent(
    patientId: String,
    initialMedicine: Medicine?,
    settings: AccessibilitySettings,
    onSavePhotoUri: (Uri) -> String?,
    onSaveMedicine: (Medicine, Boolean) -> Unit,
    showImmediateTriggerToggle: Boolean = true,
    resetAfterSave: Boolean = false,
    submitLabel: String? = null,
    voicePrefill: AddMedicineVoiceDraft? = null,
    recorderState: VoiceNotePlaybackState = VoiceNotePlaybackState.IDLE,
    recorderElapsedSec: Int = 0,
    recorderError: String? = null,
    onStartRecordVoiceNote: () -> File? = { null },
    onStopRecordVoiceNote: () -> String? = { null },
    onPlayVoiceNote: (String?) -> Unit = {},
    onStopVoiceNoteAudio: () -> Unit = {},
    onDeleteVoiceNote: (String?) -> Unit = {},
    onRegisterCommitPending: (((() -> Medicine?)?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = settings.language

    var name by remember(initialMedicine) {
        mutableStateOf(initialMedicine?.name ?: voicePrefill?.name.orEmpty())
    }
    var dosage by remember(initialMedicine) {
        mutableStateOf(initialMedicine?.dosage ?: voicePrefill?.dosage.orEmpty())
    }
    var instructions by remember(initialMedicine) { mutableStateOf(initialMedicine?.instructions.orEmpty()) }
    var scheduledTimes by remember(initialMedicine) {
        val defaultTimes = if (!voicePrefill?.timeHHmm.isNullOrBlank()) {
            listOf(voicePrefill!!.timeHHmm)
        } else {
            listOf("08:00")
        }
        mutableStateOf(initialMedicine?.scheduledTimes ?: defaultTimes)
    }
    var userTouchedTimeChips by remember(initialMedicine) { mutableStateOf(false) }
    var showAmPmTimePicker by remember { mutableStateOf(false) }
    var pillColor by remember(initialMedicine) {
        mutableStateOf(
            initialMedicine?.pillColor?.ifBlank { null }
                ?: voicePrefill?.pillColor?.ifBlank { null }
                ?: "Red"
        )
    }
    var customColorSelected by remember(initialMedicine) {
        mutableStateOf(
            !PillColorCatalog.isPresetColor(
                initialMedicine?.pillColor?.ifBlank { null }
                    ?: voicePrefill?.pillColor?.ifBlank { null }
                    ?: "Red"
            )
        )
    }
    var customColorText by remember(initialMedicine) {
        val seed = initialMedicine?.pillColor ?: voicePrefill?.pillColor.orEmpty()
        mutableStateOf(if (!PillColorCatalog.isPresetColor(seed)) seed else "")
    }
    var totalStockText by remember(initialMedicine) {
        mutableStateOf((initialMedicine?.totalStock ?: 20).toString())
    }
    var photoPath by remember(initialMedicine) { mutableStateOf(initialMedicine?.photoPath) }
    var voiceNotePath by remember(initialMedicine) {
        mutableStateOf(initialMedicine?.voiceNotePath ?: voicePrefill?.voiceNotePath)
    }
    var earlyReminderEnabled by remember(initialMedicine) {
        mutableStateOf((initialMedicine?.reminderMinutesBefore ?: 30) > 0)
    }
    var reminderMinutes by remember(initialMedicine) {
        mutableIntStateOf(initialMedicine?.reminderMinutesBefore ?: 30)
    }
    var alertAfter5Min by remember(initialMedicine) {
        mutableStateOf(initialMedicine?.alertAfter5MinMissed ?: true)
    }
    var triggerImmediatePrompt by remember { mutableStateOf(false) }

    LaunchedEffect(voicePrefill) {
        if (initialMedicine == null && voicePrefill != null) {
            if (voicePrefill.name.isNotBlank()) name = voicePrefill.name
            if (voicePrefill.dosage.isNotBlank()) dosage = voicePrefill.dosage
            if (voicePrefill.timeHHmm.isNotBlank()) scheduledTimes = listOf(voicePrefill.timeHHmm)
            val prefillColor = voicePrefill.pillColor?.trim().orEmpty()
            if (prefillColor.isNotBlank()) {
                pillColor = prefillColor
                if (!PillColorCatalog.isPresetColor(prefillColor)) {
                    customColorSelected = true
                    customColorText = prefillColor
                } else {
                    customColorSelected = false
                }
            }
            if (voicePrefill.voiceNotePath != null) voiceNotePath = voicePrefill.voiceNotePath
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoPath = onSavePhotoUri(uri)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartRecordVoiceNote()
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("${I18nService.t(TKey.MED_NAME, lang)} *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("med_name_input")
        )

        OutlinedTextField(
            value = dosage,
            onValueChange = { dosage = it },
            label = { Text(I18nService.t(TKey.DOSAGE, lang)) },
            placeholder = { Text("e.g. 10mg • 1 tablet") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("med_dosage_input")
        )

        OutlinedTextField(
            value = instructions,
            onValueChange = { instructions = it },
            label = { Text(I18nService.t(TKey.INSTRUCTIONS, lang)) },
            placeholder = { Text("e.g. After breakfast with water") },
            modifier = Modifier.fillMaxWidth()
        )

        // Scheduled Times with explicit 12-hour AM / PM support
        Text(I18nService.t(TKey.SCHEDULED_TIMES, lang), style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("08:00", "13:00", "20:00").forEach { preset ->
                val selected = preset in scheduledTimes
                FilterChip(
                    selected = selected,
                    onClick = {
                        userTouchedTimeChips = true
                        scheduledTimes = if (selected && scheduledTimes.size > 1) {
                            scheduledTimes - preset
                        } else if (!selected) {
                            (scheduledTimes + preset).sorted()
                        } else {
                            scheduledTimes
                        }
                    },
                    label = { Text(formatTime12HourAmPm(preset)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            OutlinedButton(
                onClick = { showAmPmTimePicker = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("med_add_time_button")
            ) {
                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Time (AM/PM)")
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            scheduledTimes.forEach { timeStr ->
                InputChip(
                    selected = true,
                    onClick = {
                        if (scheduledTimes.size > 1) {
                            scheduledTimes = scheduledTimes - timeStr
                        }
                    },
                    label = { Text(formatTime12HourAmPm(timeStr)) },
                    trailingIcon = if (scheduledTimes.size > 1) {
                        {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove ${formatTime12HourAmPm(timeStr)}",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Text(
            text = "Active times (IST): ${scheduledTimes.joinToString(", ") { formatTime12HourAmPm(it) }}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        val pastTodayTimes = scheduledTimes.filter { EarlyReminderScheduler.isTimePastToday(it) }
        if (!triggerImmediatePrompt && pastTodayTimes.isNotEmpty()) {
            Text(
                text = "Already passed today in India time (IST): ${pastTodayTimes.joinToString(", ") { formatTime12HourAmPm(it) }}. These will be scheduled for tomorrow.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (showAmPmTimePicker) {
            val nowIst = remember(showAmPmTimePicker) { IndiaTime.calendar() }
            val timePickerState = rememberTimePickerState(
                initialHour = nowIst.get(Calendar.HOUR_OF_DAY),
                initialMinute = nowIst.get(Calendar.MINUTE),
                is24Hour = false
            )
            AlertDialog(
                onDismissRequest = { showAmPmTimePicker = false },
                title = { Text("Select Medication Time (AM / PM)") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TimePicker(state = timePickerState)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val formatted = String.format(
                                Locale.US,
                                "%02d:%02d",
                                timePickerState.hour,
                                timePickerState.minute
                            )
                            val shouldReplaceUntouchedDefault = initialMedicine == null &&
                                !userTouchedTimeChips &&
                                scheduledTimes == listOf("08:00") &&
                                EarlyReminderScheduler.isTimePastToday("08:00")
                            scheduledTimes = when {
                                shouldReplaceUntouchedDefault -> listOf(formatted)
                                formatted !in scheduledTimes -> (scheduledTimes + formatted).sorted()
                                else -> scheduledTimes
                            }
                            userTouchedTimeChips = true
                            showAmPmTimePicker = false
                        },
                        modifier = Modifier.testTag("confirm_add_time_button")
                    ) {
                        Text("Add Time")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAmPmTimePicker = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Pill Color (Presets + Custom)
        Text("Pill Color", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillColorCatalog.presetColors.forEach { swatch ->
                FilterChip(
                    selected = !customColorSelected && pillColor.equals(swatch.name, ignoreCase = true),
                    onClick = {
                        customColorSelected = false
                        pillColor = swatch.name
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(swatch.color)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    },
                    label = { Text(swatch.name) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            FilterChip(
                selected = customColorSelected,
                onClick = {
                    customColorSelected = true
                    if (PillColorCatalog.isPresetColor(pillColor) || pillColor.isBlank()) {
                        val fallbackCustom = customColorText.trim().ifBlank { "Pink" }
                        customColorText = fallbackCustom
                        pillColor = fallbackCustom
                    }
                },
                leadingIcon = {
                    val previewColor = PillColorCatalog.resolveColorOrNull(
                        if (customColorSelected) pillColor else customColorText
                    ) ?: PillColorCatalog.customQuickSwatches.first().color
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                },
                label = { Text("Custom") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pill_color_custom_chip")
            )
        }
        if (customColorSelected) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillColorCatalog.customQuickSwatches.forEach { swatch ->
                    FilterChip(
                        selected = pillColor.equals(swatch.name, ignoreCase = true),
                        onClick = {
                            customColorText = swatch.name
                            pillColor = swatch.name
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        },
                        label = { Text(swatch.name) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            val resolvedPreview = PillColorCatalog.resolveColorOrNull(pillColor)
            OutlinedTextField(
                value = customColorText,
                onValueChange = { value ->
                    customColorText = value.take(24)
                    pillColor = value.trim().ifBlank { "Custom" }
                },
                label = { Text("Custom Color Name or #Hex") },
                placeholder = { Text("e.g. Peach, Pink, or #EC4899") },
                singleLine = true,
                trailingIcon = if (resolvedPreview != null) {
                    {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(resolvedPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("med_custom_color_input")
            )
        }

        // Tablet Stock
        Text(I18nService.t(TKey.TOTAL_TABLETS_PRESENT, lang), style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(10, 15, 20, 30, 60).forEach { count ->
                FilterChip(
                    selected = totalStockText == count.toString(),
                    onClick = { totalStockText = count.toString() },
                    label = { Text("$count") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        OutlinedTextField(
            value = totalStockText,
            onValueChange = { v -> totalStockText = v.filter { it.isDigit() } },
            label = { Text("Tablets Count") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Bottle Photo (Zero-Permission Android Photo Picker)
        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("pick_bottle_photo_button")
        ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(I18nService.t(TKey.BOTTLE_PHOTO, lang))
        }
        photoPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = "Selected bottle photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }

        // Reminder Voice Note (Record / Stop / Play / Re-record / Delete)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("medicine_voice_note_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Reminder Voice Note (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                VoiceNoteInlineControls(
                    currentPath = voiceNotePath,
                    recorderState = recorderState,
                    recorderElapsedSec = recorderElapsedSec,
                    recorderError = recorderError,
                    onStartRecord = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            onStartRecordVoiceNote()
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onStopRecord = {
                        val saved = onStopRecordVoiceNote()
                        if (!saved.isNullOrBlank()) {
                            voiceNotePath = saved
                        }
                    },
                    onPlay = { onPlayVoiceNote(voiceNotePath) },
                    onStopPlay = onStopVoiceNoteAudio,
                    onDelete = {
                        onDeleteVoiceNote(voiceNotePath)
                        voiceNotePath = null
                    }
                )
            }
        }

        // Custom Early Reminder
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(I18nService.t(TKey.CUSTOM_REMINDER, lang), style = MaterialTheme.typography.titleSmall)
                Text(I18nService.t(TKey.SUGGESTED_LIMIT, lang), style = MaterialTheme.typography.bodySmall)
            }
            Switch(
                checked = earlyReminderEnabled,
                onCheckedChange = { earlyReminderEnabled = it }
            )
        }

        if (earlyReminderEnabled) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 5, 10, 15, 30).forEach { mins ->
                    FilterChip(
                        selected = reminderMinutes == mins,
                        onClick = { reminderMinutes = mins },
                        label = { Text("${mins}m") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Slider(
                value = reminderMinutes.toFloat().coerceIn(1f, 30f),
                onValueChange = { reminderMinutes = it.toInt() },
                valueRange = 1f..30f
            )
            Text(
                text = "Notify $reminderMinutes minute(s) before dose",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Escalate to guardian if +5m missed", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Switch(checked = alertAfter5Min, onCheckedChange = { alertAfter5Min = it })
        }

        if (showImmediateTriggerToggle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Trigger Due Dose Prompt immediately", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Switch(checked = triggerImmediatePrompt, onCheckedChange = { triggerImmediatePrompt = it })
            }
        }

        fun buildMedicineFromForm(): Medicine? {
            if (name.isBlank()) return null
            val todayKey = IndiaTime.dateKey()
            return Medicine(
                id = initialMedicine?.id ?: "med_${System.currentTimeMillis()}_${(100..999).random()}",
                patientId = patientId,
                name = name.trim(),
                dosage = dosage.trim().ifBlank { "1 tablet" },
                instructions = instructions.trim(),
                scheduledTimes = scheduledTimes,
                startDate = initialMedicine?.startDate?.ifBlank { todayKey } ?: todayKey,
                photoPath = photoPath,
                pillColor = pillColor.trim().ifBlank { "Red" },
                isActive = true,
                remind30MinBefore = earlyReminderEnabled && reminderMinutes >= 30,
                remind5MinBefore = earlyReminderEnabled && reminderMinutes >= 5,
                reminderMinutesBefore = if (earlyReminderEnabled) reminderMinutes else 0,
                alertAfter5MinMissed = alertAfter5Min,
                totalStock = (totalStockText.toIntOrNull() ?: 20).coerceAtLeast(0),
                lowStockThreshold = initialMedicine?.lowStockThreshold ?: 5,
                voiceNotePath = voiceNotePath
            )
        }

        val currentBuildDraft by rememberUpdatedState(newValue = { buildMedicineFromForm() })
        if (onRegisterCommitPending != null) {
            DisposableEffect(onRegisterCommitPending) {
                onRegisterCommitPending { currentBuildDraft() }
                onDispose { onRegisterCommitPending(null) }
            }
        }

        Button(
            onClick = {
                val med = buildMedicineFromForm() ?: return@Button
                onSaveMedicine(med, triggerImmediatePrompt)
                if (resetAfterSave) {
                    name = ""
                    dosage = ""
                    instructions = ""
                    scheduledTimes = listOf("08:00")
                    userTouchedTimeChips = false
                    pillColor = "Red"
                    customColorSelected = false
                    customColorText = ""
                    totalStockText = "20"
                    photoPath = null
                    voiceNotePath = null
                    earlyReminderEnabled = true
                    reminderMinutes = 30
                    alertAfter5Min = true
                }
            },
            enabled = name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("save_medicine_button")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(submitLabel ?: I18nService.t(TKey.SAVE_MEDICINE, lang))
        }
    }
}

@Composable
fun MedicineModal(
    patientId: String,
    initialMedicine: Medicine?,
    settings: AccessibilitySettings,
    onSavePhotoUri: (Uri) -> String?,
    onSaveMedicine: (Medicine, Boolean) -> Unit,
    onDismiss: () -> Unit,
    voicePrefill: AddMedicineVoiceDraft? = null,
    voiceSession: VoiceSessionUiState? = null,
    recorderState: VoiceNotePlaybackState = VoiceNotePlaybackState.IDLE,
    recorderElapsedSec: Int = 0,
    recorderError: String? = null,
    onStartRecordVoiceNote: () -> File? = { null },
    onStopRecordVoiceNote: () -> String? = { null },
    onPlayVoiceNote: (String?) -> Unit = {},
    onStopVoiceNoteAudio: () -> Unit = {},
    onDeleteVoiceNote: (String?) -> Unit = {},
    onVoiceRetry: () -> Unit = {}
) {
    val lang = settings.language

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
                .verticalScroll(rememberScrollState())
                .testTag("medicine_modal")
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
                    Text(
                        text = I18nService.t(TKey.SCHEDULE_MEDICINE, lang),
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                if (voiceSession?.isOpen == true && voiceSession.addKind == VoiceAddKind.MEDICINE) {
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
                                text = voiceSession.replyText.ifBlank { "Filled from voice. Say YES to save or tap Save Medicine." },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(
                                onClick = onVoiceRetry,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Speak Change")
                            }
                        }
                    }
                }

                MedicineFormContent(
                    patientId = patientId,
                    initialMedicine = initialMedicine,
                    settings = settings,
                    onSavePhotoUri = onSavePhotoUri,
                    onSaveMedicine = onSaveMedicine,
                    showImmediateTriggerToggle = true,
                    resetAfterSave = false,
                    voicePrefill = voicePrefill,
                    recorderState = recorderState,
                    recorderElapsedSec = recorderElapsedSec,
                    recorderError = recorderError,
                    onStartRecordVoiceNote = onStartRecordVoiceNote,
                    onStopRecordVoiceNote = onStopRecordVoiceNote,
                    onPlayVoiceNote = onPlayVoiceNote,
                    onStopVoiceNoteAudio = onStopVoiceNoteAudio,
                    onDeleteVoiceNote = onDeleteVoiceNote
                )
            }
        }
    }
}
