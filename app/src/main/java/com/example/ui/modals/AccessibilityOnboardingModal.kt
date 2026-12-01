package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.AccessibilityPreferencesStore
import com.example.data.model.AccessibilitySettings
import com.example.data.model.SupportedLanguage
import com.example.services.I18nService
import com.example.services.TKey

@Composable
fun AccessibilityOnboardingModal(
    initialSettings: AccessibilitySettings,
    onComplete: (AccessibilitySettings) -> Unit,
    onSkip: () -> Unit
) {
    var step by remember { mutableIntStateOf(1) }
    var selectedLang by remember { mutableStateOf(initialSettings.language) }
    var selectedNeeds by remember { mutableStateOf(initialSettings.selectedDisabilities) }

    val needsOptions = listOf(
        "visual" to TKey.VISUAL_IMPAIRMENT,
        "hearing" to TKey.HEARING_IMPAIRMENT,
        "motor" to TKey.LIMITED_MOVEMENT,
        "tremors" to TKey.TREMORS,
        "reading" to TKey.DIFFICULTY_READING,
        "cognitive" to TKey.COGNITIVE_MEMORY,
        "speech" to TKey.SPEECH_IMPAIRMENT,
        "none" to TKey.NO_ASSISTANCE
    )

    val recommended = remember(selectedLang, selectedNeeds) {
        AccessibilityPreferencesStore.generateRecommendations(
            initialSettings.copy(language = selectedLang),
            selectedNeeds
        )
    }

    Dialog(
        onDismissRequest = onSkip,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("accessibility_onboarding_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = I18nService.t(TKey.ACCESSIBILITY_SETUP_TITLE, selectedLang),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = I18nService.t(TKey.ACCESSIBILITY_SETUP_SUB, selectedLang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = when (step) {
                        1 -> I18nService.t(TKey.STEP_SELECT_LANGUAGE, selectedLang)
                        2 -> I18nService.t(TKey.STEP_SELECT_NEEDS, selectedLang)
                        else -> I18nService.t(TKey.STEP_REVIEW_RECOMMENDATIONS, selectedLang)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (step) {
                        1 -> {
                            SupportedLanguage.entries.forEach { langItem ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedLang = langItem }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedLang == langItem,
                                        onClick = { selectedLang = langItem }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("${langItem.nativeName} (${langItem.displayName})", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        2 -> {
                            needsOptions.forEach { (key, labelKey) ->
                                val checked = key in selectedNeeds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedNeeds = if (key == "none") {
                                                setOf("none")
                                            } else {
                                                val base = selectedNeeds - "none"
                                                if (checked) base - key else base + key
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedNeeds = if (key == "none") {
                                                setOf("none")
                                            } else {
                                                val base = selectedNeeds - "none"
                                                if (checked) base - key else base + key
                                            }
                                        }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(I18nService.t(labelKey, selectedLang), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        else -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Language: ${recommended.language.nativeName}")
                                    Text("Font Size: ${recommended.fontSize.name}")
                                    Text("High Contrast: ${if (recommended.highContrast) "Enabled" else "Standard"}")
                                    Text("Large Touch Buttons: ${if (recommended.largeButtonMode) "80dp Enabled" else "Standard"}")
                                    Text("Tremor Double-Tap Safeguard: ${if (recommended.confirmationSafeguard) "Enabled" else "Off"}")
                                    Text("Spoken TTS & Visual Flash: ${if (recommended.ttsEnabled) "Enabled" else "Off"}")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(I18nService.t(TKey.SKIP_FOR_NOW, selectedLang))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (step > 1) {
                            OutlinedButton(
                                onClick = { step-- },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Back")
                            }
                        }
                        if (step < 3) {
                            Button(
                                onClick = { step++ },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_continue_button")
                            ) {
                                Text(I18nService.t(TKey.CONTINUE, selectedLang))
                            }
                        } else {
                            Button(
                                onClick = { onComplete(recommended) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_finish_button")
                            ) {
                                Text(I18nService.t(TKey.FINISH_SETUP, selectedLang))
                            }
                        }
                    }
                }
            }
        }
    }
}
