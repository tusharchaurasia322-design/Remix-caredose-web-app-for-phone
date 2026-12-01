package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.data.model.AccessibilitySettings
import com.example.data.model.FontSizeOption
import com.example.data.model.PatientProfile
import com.example.data.model.SupportedLanguage
import com.example.data.model.VoiceAddKind
import com.example.data.model.VoicePatientDraft
import com.example.data.model.VoiceSessionUiState
import com.example.services.DisabilityCatalog
import com.example.services.I18nService
import com.example.services.TKey
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface

@Composable
fun PatientModal(
    initialPatient: PatientProfile?,
    settings: AccessibilitySettings,
    onSavePatient: (PatientProfile) -> Unit,
    onDismiss: () -> Unit,
    voicePrefill: VoicePatientDraft? = null,
    voiceSession: VoiceSessionUiState? = null,
    onVoiceRetry: () -> Unit = {}
) {
    val lang = settings.language
    var name by remember(initialPatient) { mutableStateOf(initialPatient?.name ?: voicePrefill?.name.orEmpty()) }
    var phone by remember(initialPatient) { mutableStateOf(initialPatient?.phone ?: voicePrefill?.phone.orEmpty()) }
    var dob by remember(initialPatient) {
        mutableStateOf(
            initialPatient?.dob
                ?: initialPatient?.age?.toString()
                ?: voicePrefill?.ageText.orEmpty()
        )
    }
    var condition by remember(initialPatient) { mutableStateOf(initialPatient?.condition ?: voicePrefill?.condition.orEmpty()) }
    var preferredLanguage by remember(initialPatient) {
        mutableStateOf(
            initialPatient?.let { SupportedLanguage.fromCode(it.preferredLanguage) } ?: settings.language
        )
    }
    var highContrast by remember(initialPatient) {
        mutableStateOf(initialPatient?.highContrast ?: settings.highContrast)
    }
    var largeFont by remember(initialPatient) {
        mutableStateOf(initialPatient?.largeFont ?: (settings.fontSize != FontSizeOption.NORMAL))
    }
    var voiceEnabled by remember(initialPatient) {
        mutableStateOf(initialPatient?.screenReaderVoice ?: settings.ttsEnabled)
    }
    var vibrationEnabled by remember(initialPatient) {
        mutableStateOf(initialPatient?.vibrationAlert ?: settings.vibrationEnabled)
    }

    LaunchedEffect(voicePrefill) {
        if (initialPatient == null && voicePrefill != null) {
            if (voicePrefill.name.isNotBlank()) name = voicePrefill.name
            if (voicePrefill.ageText.isNotBlank()) dob = voicePrefill.ageText
            if (voicePrefill.phone.isNotBlank()) phone = voicePrefill.phone
            if (voicePrefill.condition.isNotBlank()) condition = voicePrefill.condition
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
                .verticalScroll(rememberScrollState())
                .testTag("patient_modal")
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
                        text = if (initialPatient != null) I18nService.t(TKey.EDIT_PATIENT, lang) else I18nService.t(TKey.ADD_NEW_PATIENT, lang),
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                if (voiceSession?.isOpen == true && voiceSession.addKind == VoiceAddKind.PATIENT) {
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
                                text = voiceSession.replyText.ifBlank { "Filled from voice. Say YES to save or tap Save Patient." },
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

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("${I18nService.t(TKey.PATIENT_NAME, lang)} *") },
                    placeholder = { Text("e.g. Ramesh Patel, Maria Silva") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("patient_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(I18nService.t(TKey.PHONE_NUMBER, lang)) },
                    placeholder = { Text("+91 98765 43210") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dob,
                    onValueChange = { dob = it },
                    label = { Text(I18nService.t(TKey.DOB, lang)) },
                    placeholder = { Text("e.g. 1952-05-14 or 72") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("Health Condition (optional)") },
                    placeholder = { Text("e.g. Diabetes, High blood pressure") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DisabilityCatalog.quickConditionChips.forEach { chip ->
                        FilterChip(
                            selected = condition.contains(chip, ignoreCase = true),
                            onClick = {
                                condition = if (condition.isBlank()) chip
                                else if (condition.contains(chip, ignoreCase = true)) condition
                                else "$condition, $chip"
                            },
                            label = { Text(chip) },
                            modifier = Modifier.heightIn(min = 44.dp)
                        )
                    }
                }

                Text(I18nService.t(TKey.LANGUAGE, lang), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedLanguage.entries.forEach { itemLang ->
                        FilterChip(
                            selected = preferredLanguage == itemLang,
                            onClick = { preferredLanguage = itemLang },
                            label = { Text(itemLang.nativeName) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(I18nService.t(TKey.HIGH_CONTRAST, lang), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = highContrast, onCheckedChange = { highContrast = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(I18nService.t(TKey.LARGE_TEXT, lang), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = largeFont, onCheckedChange = { largeFont = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(I18nService.t(TKey.SPEECH_VOICE, lang), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = voiceEnabled, onCheckedChange = { voiceEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(I18nService.t(TKey.VIBRATION, lang), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = vibrationEnabled, onCheckedChange = { vibrationEnabled = it })
                }

                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        val now = System.currentTimeMillis()
                        val trimmedDob = dob.trim().ifBlank { null }
                        val parsedAge = trimmedDob?.toIntOrNull() ?: initialPatient?.age
                        val saved = PatientProfile(
                            id = initialPatient?.id ?: "patient_$now",
                            name = name.trim(),
                            dob = trimmedDob,
                            phone = phone.trim().ifBlank { null },
                            preferredLanguage = preferredLanguage.code,
                            highContrast = highContrast,
                            largeFont = largeFont,
                            screenReaderVoice = voiceEnabled,
                            vibrationAlert = vibrationEnabled,
                            lastQualifyingCheckIn = initialPatient?.lastQualifyingCheckIn ?: now,
                            createdAt = initialPatient?.createdAt ?: now,
                            isDemo = initialPatient?.isDemo ?: false,
                            condition = condition.trim().ifBlank { null },
                            disabilities = initialPatient?.disabilities ?: emptyList(),
                            disabilityOther = initialPatient?.disabilityOther,
                            age = parsedAge
                        )
                        onSavePatient(saved)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("save_patient_button")
                ) {
                    Text(I18nService.t(TKey.SAVE_PATIENT, lang))
                }
            }
        }
    }
}
