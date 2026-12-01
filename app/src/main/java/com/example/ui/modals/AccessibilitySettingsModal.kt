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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.SupportedLanguage
import com.example.services.I18nService
import com.example.services.TKey

@Composable
fun AccessibilitySettingsModal(
    settings: AccessibilitySettings,
    ttsSupported: Boolean,
    onUpdateSettings: ((AccessibilitySettings) -> AccessibilitySettings) -> Unit,
    onTestAccessibility: () -> Unit,
    onSpeakSample: (String, SupportedLanguage) -> Unit,
    onResetFloatingBtn: () -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val lang = settings.language
    var selectedTab by remember { mutableIntStateOf(0) }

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
                .padding(14.dp)
                .testTag("accessibility_settings_modal")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = I18nService.t(TKey.ACCESSIBILITY_SETTINGS, lang),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Display & Motor", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(I18nService.t(TKey.LANGUAGE, lang), maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Audio & Test", maxLines = 1) }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            ToggleSettingRow(
                                title = I18nService.t(TKey.HIGH_CONTRAST, lang),
                                subtitle = "WCAG AAA #000000 black background + white text & cyan (#22D3EE) accents",
                                checked = settings.highContrast,
                                testTag = "toggle_high_contrast",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(highContrast = v) } }
                            )

                            Text("Font Size", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FontSizeOption.entries.forEach { option ->
                                    FilterChip(
                                        selected = settings.fontSize == option,
                                        onClick = { onUpdateSettings { it.copy(fontSize = option) } },
                                        label = {
                                            Text(
                                                when (option) {
                                                    FontSizeOption.NORMAL -> "Normal"
                                                    FontSizeOption.LARGE -> "Large"
                                                    FontSizeOption.EXTRA_LARGE -> "XL"
                                                }
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            ToggleSettingRow(
                                title = I18nService.t(TKey.SIMPLIFIED_MODE, lang),
                                subtitle = I18nService.t(TKey.SIMPLIFIED_MODE_DESC, lang),
                                checked = settings.simplifiedMode,
                                testTag = "toggle_simplified",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(simplifiedMode = v) } }
                            )
                            ToggleSettingRow(
                                title = I18nService.t(TKey.LARGE_BUTTON_MODE, lang),
                                subtitle = I18nService.t(TKey.LARGE_BUTTON_MODE_DESC, lang),
                                checked = settings.largeButtonMode,
                                testTag = "toggle_large_buttons",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(largeButtonMode = v) } }
                            )
                            ToggleSettingRow(
                                title = I18nService.t(TKey.TREMOR_SAFEGUARD, lang),
                                subtitle = I18nService.t(TKey.TREMOR_SAFEGUARD_DESC, lang),
                                checked = settings.confirmationSafeguard,
                                testTag = "toggle_tremor_safeguard",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(confirmationSafeguard = v) } }
                            )

                            OutlinedButton(
                                onClick = onResetFloatingBtn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(I18nService.t(TKey.RESET_BTN_POS, lang))
                            }
                        }

                        1 -> {
                            Text(I18nService.t(TKey.SELECT_LANGUAGE, lang), style = MaterialTheme.typography.titleSmall)
                            if (!lang.isFullySupported) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = I18nService.t(TKey.PARTIAL_SUPPORT_NOTICE, lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            SupportedLanguage.entries.forEach { itemLang ->
                                val selected = settings.language == itemLang
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdateSettings { it.copy(language = itemLang) } }
                                        .testTag("lang_option_${itemLang.code}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${itemLang.nativeName} (${itemLang.displayName})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (itemLang.isFullySupported) {
                                                    "${itemLang.script} • ${I18nService.t(TKey.FULLY_SUPPORTED, lang)}"
                                                } else {
                                                    "${itemLang.script} • Fallback HI/EN"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onSpeakSample(itemLang.sampleSpokenText, itemLang) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = I18nService.t(TKey.LANGUAGE_SPOKEN_PREVIEW, lang)
                                                )
                                            }
                                            if (selected) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            ToggleSettingRow(
                                title = I18nService.t(TKey.SPEECH_VOICE, lang),
                                subtitle = I18nService.t(TKey.SPEECH_VOICE_DESC, lang),
                                checked = settings.ttsEnabled,
                                testTag = "toggle_tts",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(ttsEnabled = v) } }
                            )

                            Text(
                                text = "Speech Rate: ${String.format("%.2fx", settings.ttsRate)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Slider(
                                value = settings.ttsRate,
                                onValueChange = { rate -> onUpdateSettings { it.copy(ttsRate = rate) } },
                                valueRange = 0.6f..1.3f
                            )

                            ToggleSettingRow(
                                title = I18nService.t(TKey.VOICE_COMMANDS, lang),
                                subtitle = I18nService.t(TKey.VOICE_COMMANDS_DESC, lang),
                                checked = settings.voiceCommandsEnabled,
                                testTag = "toggle_voice_commands",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(voiceCommandsEnabled = v) } }
                            )
                            ToggleSettingRow(
                                title = I18nService.t(TKey.VIBRATION, lang),
                                subtitle = I18nService.t(TKey.VIBRATION_DESC, lang),
                                checked = settings.vibrationEnabled,
                                testTag = "toggle_vibration",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(vibrationEnabled = v) } }
                            )
                            ToggleSettingRow(
                                title = I18nService.t(TKey.VISUAL_ALERT, lang),
                                subtitle = I18nService.t(TKey.VISUAL_ALERT_DESC, lang),
                                checked = settings.visualFlashingAlert,
                                testTag = "toggle_visual_flash",
                                onCheckedChange = { v -> onUpdateSettings { it.copy(visualFlashingAlert = v) } }
                            )

                            if (!ttsSupported) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = I18nService.t(TKey.TTS_NOT_SUPPORTED_NOTICE, lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(I18nService.t(TKey.TALKBACK_GUIDANCE, lang), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "All buttons expose >=48dp touch targets and descriptive accessibility labels for Android TalkBack.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            Button(
                                onClick = onTestAccessibility,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("test_accessibility_hardware_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(I18nService.t(TKey.TEST_ACCESSIBILITY, lang))
                            }

                            HorizontalDivider()
                            OutlinedButton(
                                onClick = onResetDefaults,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("reset_a11y_defaults_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(I18nService.t(TKey.RESET_SETTINGS, lang))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
