package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.Medicine
import com.example.services.CaregiverAssistantEngine
import com.example.services.I18nService
import com.example.services.RefillCalculator
import com.example.services.TKey
import com.example.ui.components.PillColorCatalog
import com.example.viewmodel.CareDoseUiState
import java.io.File

@Composable
fun MedicinesScreen(
    uiState: CareDoseUiState,
    onAddMedicine: () -> Unit,
    onEditMedicine: (Medicine) -> Unit,
    onDeleteMedicine: (String) -> Unit,
    onRefillMedicine: (Medicine, Int) -> Unit,
    onTestDuePrompt: (DoseEvent, Medicine) -> Unit,
    onRefreshNlpInsight: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lang = uiState.settings.language
    var customRefillMed by remember { mutableStateOf<Medicine?>(null) }
    var customRefillInput by remember { mutableStateOf("30") }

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
                Column {
                    Text(
                        text = I18nService.t(TKey.MEDICINES, lang),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${uiState.medicines.size} active prescription(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddMedicine,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("medicines_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(I18nService.t(TKey.ADD_MEDICINE, lang))
                }
            }
        }

        if (uiState.medicines.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("medicines_nlp_insight_card")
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.securityPrefs.strictLocalNlpOnly) {
                                        "Routine Insight (Local Privacy)"
                                    } else {
                                        "Routine Insight (Gemini NLP)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onRefreshNlpInsight,
                                enabled = !uiState.isLoadingNlpInsight,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("medicines_nlp_insight_button")
                            ) {
                                if (uiState.isLoadingNlpInsight) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(if (uiState.nlpInsightSummary == null) "Analyze" else "Refresh")
                                }
                            }
                        }
                        if (!uiState.nlpInsightSummary.isNullOrBlank()) {
                            Text(
                                text = uiState.nlpInsightSummary,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            uiState.nlpInsightTips.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        } else if (!uiState.nlpInsightError.isNullOrBlank()) {
                            Text(
                                text = uiState.nlpInsightError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = "Get a quick non-diagnostic summary of your daily IST dosing times without sharing personal identifiers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (uiState.medicines.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalPharmacy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No medicines in cabinet yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Add medications to track tablet stock, refill due dates, and due-dose prompts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onAddMedicine,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ ${I18nService.t(TKey.ADD_MEDICINE, lang)}")
                        }
                    }
                }
            }
        } else {
            items(uiState.medicines, key = { it.id }) { med ->
                val estimate = remember(med, uiState.nowTickMs) {
                    RefillCalculator.estimateRefill(med, uiState.nowTickMs)
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        if (estimate.isUrgentRefill || uiState.settings.highContrast) 2.dp else 1.dp,
                        if (estimate.isUrgentRefill) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("medicine_card_${med.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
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
                                val file = med.photoPath?.let { File(it) }
                                if (file != null && file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = med.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.LocalPharmacy,
                                            contentDescription = med.name,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(med.name, style = MaterialTheme.typography.titleMedium)
                                    val formattedTimes = med.scheduledTimes.joinToString(", ") {
                                        CaregiverAssistantEngine.formatTime12Hour(it)
                                    }
                                    Text(
                                        text = "${med.dosage} • Times (IST): $formattedTimes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!med.pillColor.isNullOrBlank()) {
                                        val swatchColor = PillColorCatalog.resolveColorOrNull(med.pillColor)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            if (swatchColor != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(11.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                )
                                            }
                                            Text(
                                                text = "Color: ${med.pillColor}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (med.instructions.isNotBlank()) {
                                        Text(
                                            text = med.instructions,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = { onEditMedicine(med) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${med.name}")
                                }
                                IconButton(
                                    onClick = { onDeleteMedicine(med.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = I18nService.t(TKey.DELETE_MEDICINE, lang),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        // Stock & Refill Forecast Box
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (estimate.isUrgentRefill) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${estimate.stock} ${med.unitType} remaining",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (estimate.isUrgentRefill) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    if (estimate.isUrgentRefill) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.Warning,
                                                contentDescription = "Urgent refill",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = I18nService.t(TKey.REFILL_DUE_SOON, lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${I18nService.t(TKey.CONSUMPTION_RATE, lang)}: ${estimate.dailyDoses}/day • Est. ${estimate.daysRemaining} days left",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${I18nService.t(TKey.REFILL_DUE_DATE, lang)}: ${estimate.formattedDueDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Quick Refill & Test Due Prompt
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(10, 20, 30).forEach { amount ->
                                OutlinedButton(
                                    onClick = { onRefillMedicine(med, amount) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("refill_${amount}_${med.id}")
                                ) {
                                    Text("+$amount", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    customRefillInput = "30"
                                    customRefillMed = med
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Custom", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        HorizontalDivider()

                        Button(
                            onClick = {
                                val pending = uiState.todayDoses.firstOrNull {
                                    it.medicineId == med.id && it.status == DoseStatus.PENDING
                                } ?: DoseEvent(
                                    id = "dose_test_${med.id}_${System.currentTimeMillis()}",
                                    medicineId = med.id,
                                    patientId = med.patientId,
                                    scheduledTime = System.currentTimeMillis(),
                                    status = DoseStatus.PENDING
                                )
                                onTestDuePrompt(pending, med)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_due_prompt_${med.id}")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Test Due Prompt")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    customRefillMed?.let { med ->
        AlertDialog(
            onDismissRequest = { customRefillMed = null },
            title = { Text("${I18nService.t(TKey.REFILL_STOCK, lang)}: ${med.name}") },
            text = {
                OutlinedTextField(
                    value = customRefillInput,
                    onValueChange = { value -> customRefillInput = value.filter { it.isDigit() } },
                    label = { Text(I18nService.t(TKey.ADD_TABLETS, lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = customRefillInput.toIntOrNull() ?: 0
                        if (qty > 0) onRefillMedicine(med, qty)
                        customRefillMed = null
                    }
                ) {
                    Text(I18nService.t(TKey.REFILL_STOCK, lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { customRefillMed = null }) { Text("Cancel") }
            }
        )
    }
}
