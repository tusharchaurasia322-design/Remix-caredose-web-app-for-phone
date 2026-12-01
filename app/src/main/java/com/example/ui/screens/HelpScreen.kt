package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.services.I18nService
import com.example.services.TKey
import com.example.viewmodel.CareDoseUiState

private data class FaqItem(val question: String, val answer: String)

private val faqList = listOf(
    FaqItem(
        "Does CareDose require paid cloud servers or subscriptions?",
        "No. CareDose runs 100% offline using local Room SQLite, DataStore, AudioTrack PCM chimes, and peer-to-peer Bluetooth LE / Wi-Fi LAN with ECDH P-256 + AES-256-GCM encryption."
    ),
    FaqItem(
        "Why does opening the app not reset the 48-hour Silence Watchdog?",
        "Passive phone unlocks or screen opens do not confirm the patient is conscious or safe. Only tapping YES on a dose or tapping 'I am Safe' resets the 48-hour clock."
    ),
    FaqItem(
        "How does hands-free voice confirmation work?",
        "When a dose prompt is open and Voice Commands are enabled, say 'CareDose, I took my medicine' (or Hindi equivalents). CareDose matches the wake word and action phrase to confirm automatically."
    ),
    FaqItem(
        "How are bottle photos stored safely?",
        "Photos selected via the zero-permission Android Photo Picker are copied directly into the app's private internal storage directory without requesting broad storage permissions."
    ),
    FaqItem(
        "What happens when tablet stock drops low?",
        "Each confirmed YES dose deducts 1 tablet automatically, updates the Refill Due Date forecast, and highlights low-stock warnings when stock drops at or below the threshold."
    )
)

@Composable
fun HelpScreen(
    uiState: CareDoseUiState,
    onOpenAuditGuide: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lang = uiState.settings.language

    var category by remember { mutableStateOf("Suggestion") }
    var feedbackText by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(true) }
    var expandedFaqIndex by remember { mutableIntStateOf(0) }

    fun buildFeedbackBody(): String = buildString {
        appendLine("Category: $category")
        appendLine("Message:")
        appendLine(feedbackText.ifBlank { "(No details entered)" })
        if (includeDiagnostics) {
            appendLine()
            appendLine("--- Diagnostics ---")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
            appendLine("Language: ${lang.code} | HighContrast: ${uiState.settings.highContrast} | FontSize: ${uiState.settings.fontSize}")
            appendLine("Patients: ${uiState.patients.size} | Meds: ${uiState.allMedicines.size} | ActiveAlerts: ${uiState.activeAlerts.size}")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(I18nService.t(TKey.HELP_AND_SUPPORT, lang), style = MaterialTheme.typography.headlineSmall)
                }
                OutlinedButton(
                    onClick = onOpenAuditGuide,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Specs Guide")
                }
            }
        }

        // Feedback Form
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Send Problem Report or Suggestion", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Problem", "Suggestion", "Accessibility").forEach { itemCat ->
                            FilterChip(
                                selected = category == itemCat,
                                onClick = { category = itemCat },
                                label = { Text(itemCat) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        label = { Text("Describe issue or improvement") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("help_feedback_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include device & accessibility diagnostics", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = includeDiagnostics,
                            onCheckedChange = { includeDiagnostics = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(buildFeedbackBody()))
                                onShowMessage("Feedback draft copied to clipboard.")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_feedback_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Draft")
                        }

                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:tusharchaurasia322@gmail.com")
                                    putExtra(Intent.EXTRA_SUBJECT, "CareDose Android Feedback [$category]")
                                    putExtra(Intent.EXTRA_TEXT, buildFeedbackBody())
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Send Feedback Email"))
                                }.onFailure {
                                    clipboard.setText(AnnotatedString(buildFeedbackBody()))
                                    onShowMessage("No email app found; feedback copied to clipboard.")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("send_feedback_email_button")
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Email Support")
                        }
                    }
                }
            }
        }

        // FAQ Accordion
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Frequently Asked Questions", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    faqList.forEachIndexed { idx, faq ->
                        val expanded = expandedFaqIndex == idx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedFaqIndex = if (expanded) -1 else idx }
                                .padding(vertical = 10.dp)
                                .testTag("faq_item_$idx")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = faq.question,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (expanded) "Collapse" else "Expand"
                                )
                            }
                            AnimatedVisibility(visible = expanded) {
                                Text(
                                    text = faq.answer,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                        if (idx < faqList.lastIndex) HorizontalDivider()
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
