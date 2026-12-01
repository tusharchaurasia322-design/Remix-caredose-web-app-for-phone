package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AccessibilitySettings
import com.example.data.model.FontSizeOption
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PatientProfile
import com.example.data.model.SupportedLanguage
import com.example.data.model.UserRole
import com.example.services.CaregiverAssistantEngine
import com.example.services.DisabilityCatalog
import com.example.services.EarlyReminderScheduler
import com.example.ui.modals.MedicineFormContent
import com.example.ui.theme.CareTealDark
import com.example.ui.theme.CareTealPrimary
import java.util.UUID

private enum class WizardPage {
    ROLE_CHOICE,
    PATIENT_WIZARD,
    GUARDIAN_WIZARD
}

@Composable
fun FirstRunWizardScreen(
    initialSettings: AccessibilitySettings,
    existingPatient: PatientProfile?,
    existingMyProfile: MyProfile?,
    existingMedicines: List<Medicine>,
    canCancel: Boolean,
    startInGuardianWizard: Boolean = false,
    onLanguageSelected: (SupportedLanguage) -> Unit,
    onSpeakSample: (String, SupportedLanguage) -> Unit,
    onSavePhotoUri: (Uri) -> String?,
    onCompletePatientWizard: (
        patient: PatientProfile,
        medicines: List<Medicine>,
        updatedSettings: AccessibilitySettings
    ) -> Unit,
    onCompleteGuardianWizard: (
        guardianProfile: MyProfile,
        updatedSettings: AccessibilitySettings
    ) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPage by remember(startInGuardianWizard) {
        mutableStateOf(
            if (startInGuardianWizard) WizardPage.GUARDIAN_WIZARD else WizardPage.ROLE_CHOICE
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                when (currentPage) {
                    WizardPage.ROLE_CHOICE -> Page0RoleChoice(
                        highContrast = initialSettings.highContrast,
                        canCancel = canCancel,
                        onSelectPatient = { currentPage = WizardPage.PATIENT_WIZARD },
                        onSelectGuardian = { currentPage = WizardPage.GUARDIAN_WIZARD },
                        onCancel = onCancel
                    )

                    WizardPage.PATIENT_WIZARD -> PatientWizardFlow(
                        initialSettings = initialSettings,
                        existingPatient = existingPatient,
                        existingMedicines = existingMedicines,
                        onLanguageSelected = onLanguageSelected,
                        onSpeakSample = onSpeakSample,
                        onSavePhotoUri = onSavePhotoUri,
                        onBackToRole = { currentPage = WizardPage.ROLE_CHOICE },
                        onFinish = onCompletePatientWizard
                    )

                    WizardPage.GUARDIAN_WIZARD -> GuardianWizardFlow(
                        initialSettings = initialSettings,
                        existingMyProfile = existingMyProfile,
                        onBackToRole = { currentPage = WizardPage.ROLE_CHOICE },
                        onFinish = onCompleteGuardianWizard
                    )
                }
            }
        }
    }
}

@Composable
private fun Page0RoleChoice(
    highContrast: Boolean,
    canCancel: Boolean,
    onSelectPatient: () -> Unit,
    onSelectGuardian: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (canCancel) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (highContrast) MaterialTheme.colorScheme.primary else CareTealDark),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "C",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highContrast) Color.Black else Color.White
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "CareDose",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Offline Medication & Guardian Safety Shield",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Who is using this phone?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onSelectPatient,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (highContrast) MaterialTheme.colorScheme.primary else CareTealPrimary,
                contentColor = if (highContrast) Color.Black else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .testTag("page0_patient_button")
        ) {
            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "I am a Patient",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Track my medicines, reminders, and share my profile QR",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = onSelectGuardian,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .testTag("page0_guardian_button")
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "I am a Guardian / Caregiver",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Monitor alerts, check missed doses, and connect with patients",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun PatientWizardFlow(
    initialSettings: AccessibilitySettings,
    existingPatient: PatientProfile?,
    existingMedicines: List<Medicine>,
    onLanguageSelected: (SupportedLanguage) -> Unit,
    onSpeakSample: (String, SupportedLanguage) -> Unit,
    onSavePhotoUri: (Uri) -> String?,
    onBackToRole: () -> Unit,
    onFinish: (PatientProfile, List<Medicine>, AccessibilitySettings) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }

    // Step 1: About you
    var fullName by remember { mutableStateOf(existingPatient?.name.orEmpty()) }
    var ageOrDob by remember {
        mutableStateOf(
            existingPatient?.dob
                ?: existingPatient?.age?.toString()
                ?: ""
        )
    }
    var phone by remember { mutableStateOf(existingPatient?.phone.orEmpty()) }
    var preferredLang by remember {
        mutableStateOf(
            existingPatient?.preferredLanguage?.let { SupportedLanguage.fromCode(it) }
                ?: initialSettings.language
        )
    }

    // Step 2: Health condition
    var conditionText by remember { mutableStateOf(existingPatient?.condition.orEmpty()) }
    var conditionPreferNotToSay by remember {
        mutableStateOf(existingPatient?.condition == DisabilityCatalog.PREFER_NOT_TO_SAY)
    }

    // Step 3: Disabilities + suggested accessibility
    var selectedDisabilities by remember { mutableStateOf(existingPatient?.disabilities.orEmpty()) }
    var disabilityOther by remember { mutableStateOf(existingPatient?.disabilityOther.orEmpty()) }
    var workingSettings by remember { mutableStateOf(initialSettings) }

    // Step 4: Medicines added during wizard
    val wizardPatientId = remember(existingPatient) {
        existingPatient?.id ?: "patient_${System.currentTimeMillis()}"
    }
    val addedMedicines = remember {
        mutableStateListOf<Medicine>().apply {
            addAll(existingMedicines.filter { it.patientId == wizardPatientId })
        }
    }
    var showAddMedForm by remember { mutableStateOf(addedMedicines.isEmpty()) }
    var pendingStep4Committer by remember { mutableStateOf<(() -> Medicine?)?>(null) }

    val step1Valid = fullName.isNotBlank() && ageOrDob.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        WizardProgressHeader(
            title = "Patient Setup",
            currentStep = step,
            totalSteps = 5,
            onBack = {
                if (step == 1) onBackToRole() else step--
            }
        )

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (step) {
                1 -> {
                    Text("Step 1: About You", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "This stays offline on your phone and helps personalize reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name *") },
                        placeholder = { Text("e.g. Ramesh Patel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_patient_name")
                    )

                    OutlinedTextField(
                        value = ageOrDob,
                        onValueChange = { ageOrDob = it },
                        label = { Text("Age or Date of Birth *") },
                        placeholder = { Text("e.g. 72 or 1953-05-14") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_patient_age_dob")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number (optional)") },
                        placeholder = { Text("+91 98765 43210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Preferred Language", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportedLanguage.entries.forEach { langItem ->
                            FilterChip(
                                selected = preferredLang == langItem,
                                onClick = {
                                    preferredLang = langItem
                                    workingSettings = workingSettings.copy(language = langItem)
                                    onLanguageSelected(langItem)
                                },
                                label = { Text(langItem.nativeName) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onSpeakSample(preferredLang.sampleSpokenText, preferredLang) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Listen in ${preferredLang.nativeName}")
                    }
                }

                2 -> {
                    Text("Step 2: Health Information", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "What condition / disease do you have? (Optional)",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    OutlinedTextField(
                        value = if (conditionPreferNotToSay) "" else conditionText,
                        onValueChange = {
                            conditionPreferNotToSay = false
                            conditionText = it
                        },
                        enabled = !conditionPreferNotToSay,
                        label = { Text("Condition / Disease") },
                        placeholder = { Text("Type condition or tap a quick chip below") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_condition_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quick Chips (tap to add)", style = MaterialTheme.typography.labelLarge)
                        DisabilityCatalog.quickConditionChips.chunked(2).forEach { rowChips ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowChips.forEach { chip ->
                                    val selected = !conditionPreferNotToSay &&
                                        conditionText.contains(chip, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            conditionPreferNotToSay = false
                                            conditionText = if (conditionText.isBlank()) {
                                                chip
                                            } else if (selected) {
                                                conditionText.split(",")
                                                    .map { it.trim() }
                                                    .filter { !it.equals(chip, ignoreCase = true) && it.isNotBlank() }
                                                    .joinToString(", ")
                                            } else {
                                                "$conditionText, $chip"
                                            }
                                        },
                                        label = { Text(chip) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("condition_chip_${chip.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                conditionPreferNotToSay = !conditionPreferNotToSay
                                if (conditionPreferNotToSay) conditionText = ""
                            }
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = conditionPreferNotToSay,
                            onCheckedChange = {
                                conditionPreferNotToSay = it
                                if (it) conditionText = ""
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Prefer not to say", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                3 -> {
                    Text("Step 3: Disability & Accessibility", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Optional: select any disabilities or support needs. CareDose will suggest helpful settings you can accept or customize.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    DisabilitySelectorList(
                        selectedDisabilities = selectedDisabilities,
                        otherText = disabilityOther,
                        onToggleOption = { option ->
                            val next = DisabilityCatalog.toggleDisabilitySelection(selectedDisabilities, option)
                            selectedDisabilities = next
                            workingSettings = DisabilityCatalog.suggestAccessibility(workingSettings, next)
                        },
                        onOtherTextChange = { disabilityOther = it }
                    )

                    AccessibilitySuggestionsCard(
                        settings = workingSettings,
                        onUpdateSettings = { workingSettings = it }
                    )
                }

                4 -> {
                    Text("Step 4: Medicines & Schedule", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Add your medications now or skip and add them later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (addedMedicines.isNotEmpty()) {
                        Text(
                            text = "Added Medicines (${addedMedicines.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        addedMedicines.forEach { med ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(med.name, style = MaterialTheme.typography.titleSmall)
                                        val timeLabels = med.scheduledTimes.joinToString(", ") { t ->
                                            val label12 = CaregiverAssistantEngine.formatTime12Hour(t)
                                            if (EarlyReminderScheduler.isTimePastToday(t)) "$label12 (Tomorrow IST)" else "$label12 (Today IST)"
                                        }
                                        Text(
                                            text = "${med.dosage} • $timeLabels • ${med.totalStock} ${med.unitType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { addedMedicines.removeAll { it.id == med.id } },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove medicine")
                                    }
                                }
                            }
                        }
                    }

                    if (showAddMedForm) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                MedicineFormContent(
                                    patientId = wizardPatientId,
                                    initialMedicine = null,
                                    settings = workingSettings,
                                    onSavePhotoUri = onSavePhotoUri,
                                    onSaveMedicine = { med, _ ->
                                        addedMedicines.add(med)
                                        showAddMedForm = false
                                    },
                                    showImmediateTriggerToggle = false,
                                    resetAfterSave = true,
                                    submitLabel = "Add Medicine to List",
                                    onRegisterCommitPending = { committer ->
                                        pendingStep4Committer = committer
                                    }
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showAddMedForm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Filled.Medication, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add Another Medicine")
                        }
                    }

                    TextButton(
                        onClick = { step = 5 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wizard_skip_medicines_button")
                    ) {
                        Text("Skip, I will add medicines later")
                    }
                }

                5 -> {
                    Text("Step 5: All Set!", style = MaterialTheme.typography.headlineSmall)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Patient Profile Summary", style = MaterialTheme.typography.titleMedium)
                            }
                            HorizontalDivider()
                            SummaryLine("Name", fullName.trim())
                            SummaryLine("Age / DOB", ageOrDob.trim())
                            if (phone.isNotBlank()) SummaryLine("Phone", phone.trim())
                            SummaryLine("Language", "${preferredLang.nativeName} (${preferredLang.displayName})")
                            val resolvedCondition = if (conditionPreferNotToSay) DisabilityCatalog.PREFER_NOT_TO_SAY else conditionText.trim()
                            if (resolvedCondition.isNotBlank()) SummaryLine("Condition", resolvedCondition)
                            if (selectedDisabilities.isNotEmpty()) {
                                val extra = if (DisabilityCatalog.OTHER_OPTION in selectedDisabilities && disabilityOther.isNotBlank()) {
                                    " (${disabilityOther.trim()})"
                                } else ""
                                SummaryLine("Disabilities", selectedDisabilities.joinToString(", ") + extra)
                            }
                            SummaryLine("Medicines", "${addedMedicines.size} scheduled")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { if (step == 1) onBackToRole() else step-- },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .testTag("wizard_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Back")
            }

            if (step < 5) {
                Button(
                    onClick = {
                        if (step == 4 && showAddMedForm) {
                            pendingStep4Committer?.invoke()?.let { draftMed ->
                                addedMedicines.add(draftMed)
                                showAddMedForm = false
                            }
                        }
                        step++
                    },
                    enabled = if (step == 1) step1Valid else true,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 54.dp)
                        .testTag("wizard_next_button")
                ) {
                    Text("Next")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            } else {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val trimmedAgeOrDob = ageOrDob.trim()
                        val parsedAge = trimmedAgeOrDob.toIntOrNull()
                        val finalCondition = when {
                            conditionPreferNotToSay -> DisabilityCatalog.PREFER_NOT_TO_SAY
                            conditionText.isNotBlank() -> conditionText.trim()
                            else -> null
                        }
                        val patient = PatientProfile(
                            id = wizardPatientId,
                            name = fullName.trim(),
                            dob = if (parsedAge != null) "Age $parsedAge" else trimmedAgeOrDob,
                            phone = phone.trim().ifBlank { null },
                            preferredLanguage = preferredLang.code,
                            highContrast = workingSettings.highContrast,
                            largeFont = workingSettings.fontSize != FontSizeOption.NORMAL,
                            screenReaderVoice = workingSettings.ttsEnabled,
                            vibrationAlert = workingSettings.vibrationEnabled,
                            lastQualifyingCheckIn = existingPatient?.lastQualifyingCheckIn ?: now,
                            createdAt = existingPatient?.createdAt ?: now,
                            isDemo = false,
                            condition = finalCondition,
                            disabilities = selectedDisabilities,
                            disabilityOther = disabilityOther.trim().ifBlank { null },
                            age = parsedAge ?: existingPatient?.age
                        )
                        onFinish(
                            patient,
                            addedMedicines.toList(),
                            workingSettings.copy(onboardingCompleted = true)
                        )
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 54.dp)
                        .testTag("wizard_finish_button")
                ) {
                    Text("Finish & Start")
                }
            }
        }
    }
}

@Composable
private fun GuardianWizardFlow(
    initialSettings: AccessibilitySettings,
    existingMyProfile: MyProfile?,
    onBackToRole: () -> Unit,
    onFinish: (MyProfile, AccessibilitySettings) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }

    var name by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.name else ""
        )
    }
    var ageText by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.age?.toString().orEmpty() else ""
        )
    }
    var phone by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.phone.orEmpty() else ""
        )
    }
    var relationship by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.relationship.orEmpty() else ""
        )
    }
    var selectedDisabilities by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.disabilities else emptyList()
        )
    }
    var disabilityOther by remember {
        mutableStateOf(
            if (existingMyProfile?.role == UserRole.GUARDIAN) existingMyProfile.disabilityOther.orEmpty() else ""
        )
    }
    var workingSettings by remember { mutableStateOf(initialSettings) }

    val parsedAge = ageText.trim().toIntOrNull()
    val step1Valid = name.isNotBlank() && parsedAge != null && parsedAge in 1..125 && phone.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        WizardProgressHeader(
            title = "Guardian / Caregiver Setup",
            currentStep = step,
            totalSteps = 3,
            onBack = { if (step == 1) onBackToRole() else step-- }
        )

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (step) {
                1 -> {
                    Text("Step 1: About You", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_guardian_name")
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { v -> ageText = v.filter { it.isDigit() } },
                        label = { Text("Age *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_guardian_age")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_guardian_phone")
                    )
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it },
                        label = { Text("Relationship to Patient (optional)") },
                        placeholder = { Text("e.g. Daughter, Son, Spouse, Nurse") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                2 -> {
                    Text("Step 2: Disability & Accessibility", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Optional: select any support needs so CareDose can tailor alerts for you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DisabilitySelectorList(
                        selectedDisabilities = selectedDisabilities,
                        otherText = disabilityOther,
                        onToggleOption = { option ->
                            val next = DisabilityCatalog.toggleDisabilitySelection(selectedDisabilities, option)
                            selectedDisabilities = next
                            workingSettings = DisabilityCatalog.suggestAccessibility(workingSettings, next)
                        },
                        onOtherTextChange = { disabilityOther = it }
                    )
                    AccessibilitySuggestionsCard(
                        settings = workingSettings,
                        onUpdateSettings = { workingSettings = it }
                    )
                }

                3 -> {
                    Text("Step 3: Ready to Care", style = MaterialTheme.typography.headlineSmall)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Guardian Profile Summary", style = MaterialTheme.typography.titleMedium)
                            }
                            HorizontalDivider()
                            SummaryLine("Name", name.trim())
                            SummaryLine("Age", ageText.trim())
                            SummaryLine("Phone", phone.trim())
                            if (relationship.isNotBlank()) SummaryLine("Relationship", relationship.trim())
                            if (selectedDisabilities.isNotEmpty()) {
                                SummaryLine("Disabilities", selectedDisabilities.joinToString(", "))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { if (step == 1) onBackToRole() else step-- },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .testTag("wizard_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Back")
            }

            if (step < 3) {
                Button(
                    onClick = { step++ },
                    enabled = if (step == 1) step1Valid else true,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 54.dp)
                        .testTag("wizard_next_button")
                ) {
                    Text("Next")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            } else {
                Button(
                    onClick = {
                        val profile = MyProfile(
                            id = "my_profile_primary",
                            profileId = existingMyProfile?.profileId?.ifBlank { UUID.randomUUID().toString() }
                                ?: UUID.randomUUID().toString(),
                            role = UserRole.GUARDIAN,
                            name = name.trim(),
                            age = parsedAge,
                            phone = phone.trim(),
                            relationship = relationship.trim().ifBlank { null },
                            disabilities = selectedDisabilities,
                            disabilityOther = disabilityOther.trim().ifBlank { null },
                            preferredLanguage = workingSettings.language.code,
                            updatedAt = System.currentTimeMillis()
                        )
                        onFinish(profile, workingSettings.copy(onboardingCompleted = true))
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 54.dp)
                        .testTag("wizard_finish_button")
                ) {
                    Text("Finish & Open Guardians")
                }
            }
        }
    }
}

@Composable
private fun WizardProgressHeader(
    title: String,
    currentStep: Int,
    totalSteps: Int,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Step $currentStep of $totalSteps",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (idx in 1..totalSteps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx <= currentStep) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
    }
}

@Composable
fun DisabilitySelectorList(
    selectedDisabilities: List<String>,
    otherText: String,
    onToggleOption: (String) -> Unit,
    onOtherTextChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DisabilityCatalog.allDisabilityOptions.forEach { option ->
            val checked = option in selectedDisabilities
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = if (checked) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleOption(option) }
                    .heightIn(min = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleOption(option) }
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (DisabilityCatalog.OTHER_OPTION in selectedDisabilities) {
            OutlinedTextField(
                value = otherText,
                onValueChange = onOtherTextChange,
                label = { Text("Please specify your disability or support need") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AccessibilitySuggestionsCard(
    settings: AccessibilitySettings,
    onUpdateSettings: (AccessibilitySettings) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Accessibility Suggestions (Editable)",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                text = "Based on your selections above, you can toggle any helper below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SuggestionToggle("Spoken Voice Reminders (TTS)", settings.ttsEnabled) {
                onUpdateSettings(settings.copy(ttsEnabled = it))
            }
            SuggestionToggle(
                "Large Text",
                settings.fontSize != FontSizeOption.NORMAL
            ) { enabled ->
                onUpdateSettings(
                    settings.copy(fontSize = if (enabled) FontSizeOption.EXTRA_LARGE else FontSizeOption.NORMAL)
                )
            }
            SuggestionToggle("Extra-Large Touch Buttons", settings.largeButtonMode) {
                onUpdateSettings(settings.copy(largeButtonMode = it))
            }
            SuggestionToggle("Visual Flashing Alert & Vibration", settings.visualFlashingAlert && settings.vibrationEnabled) {
                onUpdateSettings(settings.copy(visualFlashingAlert = it, vibrationEnabled = it))
            }
            SuggestionToggle("Tremor Double-Tap Safeguard", settings.confirmationSafeguard) {
                onUpdateSettings(settings.copy(confirmationSafeguard = it))
            }
            SuggestionToggle("High Contrast Mode", settings.highContrast) {
                onUpdateSettings(settings.copy(highContrast = it))
            }
        }
    }
}

@Composable
private fun SuggestionToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}
