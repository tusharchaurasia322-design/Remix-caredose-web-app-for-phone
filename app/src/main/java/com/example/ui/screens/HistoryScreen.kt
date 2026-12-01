package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertType
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.RefillCalculator
import com.example.services.TKey
import com.example.viewmodel.CareDoseUiState

private enum class AlertFilter {
    ALL, MISSED_DOSE, DOSE_DECLINED, SILENCE_48H_ESCALATION, VOICE_ASSISTANT
}

@Composable
fun HistoryScreen(
    uiState: CareDoseUiState,
    onExportAuditJson: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = uiState.settings.language
    var selectedFilter by remember { mutableStateOf(AlertFilter.ALL) }
    var selectedBarIndex by remember { mutableIntStateOf(6) }

    val patientDoses = remember(uiState.doses, uiState.activePatient) {
        val pid = uiState.activePatient?.id
        if (pid == null) uiState.doses else uiState.doses.filter { it.patientId == pid }
    }
    val metrics = remember(patientDoses, uiState.nowTickMs) {
        RefillCalculator.computeLast7DaysAdherence(patientDoses, uiState.nowTickMs)
    }
    val totalConfirmed = metrics.sumOf { it.confirmed }
    val totalAll = metrics.sumOf { it.total }
    val overallRate = if (totalAll > 0) (totalConfirmed * 100) / totalAll else 0

    val filteredAlerts = remember(uiState.alerts, selectedFilter) {
        uiState.alerts
            .filter { alert ->
                when (selectedFilter) {
                    AlertFilter.ALL -> true
                    AlertFilter.MISSED_DOSE -> alert.type == AlertType.MISSED_DOSE
                    AlertFilter.DOSE_DECLINED -> alert.type == AlertType.DOSE_DECLINED
                    AlertFilter.SILENCE_48H_ESCALATION -> alert.type == AlertType.SILENCE_48H_ESCALATION
                    AlertFilter.VOICE_ASSISTANT -> false
                }
            }
            .sortedByDescending { it.timestamp }
    }

    val sortedVoiceActions = remember(uiState.voiceActions) {
        uiState.voiceActions.sortedByDescending { it.timestamp }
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
                    Icon(Icons.Filled.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(I18nService.t(TKey.HISTORY, lang), style = MaterialTheme.typography.headlineSmall)
                }

                Button(
                    onClick = {
                        val json = onExportAuditJson()
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "CareDose Offline Adherence & Alert Audit Log")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        context.startActivity(Intent.createChooser(share, "Export CareDose Audit JSON"))
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_audit_json_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export JSON")
                }
            }
        }

        // 7-Day Grouped Bar Chart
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("7-Day Dose Adherence", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tap any day bar for breakdown",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$overallRate% Adherence",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    val takenColor = MaterialTheme.colorScheme.tertiary
                    val missedColor = MaterialTheme.colorScheme.error
                    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .pointerInput(metrics) {
                                detectTapGestures { offset ->
                                    if (metrics.isNotEmpty()) {
                                        val colW = size.width / metrics.size.toFloat()
                                        val tapped = (offset.x / colW).toInt().coerceIn(0, metrics.lastIndex)
                                        selectedBarIndex = tapped
                                    }
                                }
                            }
                            .testTag("adherence_bar_chart")
                    ) {
                        val maxCount = (metrics.maxOfOrNull { maxOf(it.confirmed, it.missed) } ?: 1).coerceAtLeast(2)
                        val chartHeight = size.height - 16f
                        val colWidth = size.width / metrics.size.coerceAtLeast(1)

                        // Baseline & mid guide lines
                        drawLine(gridColor, Offset(0f, chartHeight), Offset(size.width, chartHeight), strokeWidth = 2f)
                        drawLine(gridColor, Offset(0f, chartHeight * 0.5f), Offset(size.width, chartHeight * 0.5f), strokeWidth = 1f)

                        metrics.forEachIndexed { idx, day ->
                            val xStart = idx * colWidth
                            if (idx == selectedBarIndex) {
                                drawRoundRect(
                                    color = highlightColor,
                                    topLeft = Offset(xStart + 4f, 0f),
                                    size = Size(colWidth - 8f, chartHeight),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                            val barWidth = (colWidth * 0.28f).coerceAtLeast(10f)
                            val confirmedH = (day.confirmed.toFloat() / maxCount.toFloat()) * (chartHeight - 12f)
                            val missedH = (day.missed.toFloat() / maxCount.toFloat()) * (chartHeight - 12f)

                            if (confirmedH > 0f) {
                                drawRoundRect(
                                    color = takenColor,
                                    topLeft = Offset(xStart + colWidth * 0.18f, chartHeight - confirmedH),
                                    size = Size(barWidth, confirmedH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                            if (missedH > 0f) {
                                drawRoundRect(
                                    color = missedColor,
                                    topLeft = Offset(xStart + colWidth * 0.52f, chartHeight - missedH),
                                    size = Size(barWidth, missedH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        metrics.forEachIndexed { idx, day ->
                            Text(
                                text = day.dayLabel.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (idx == selectedBarIndex) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (idx == selectedBarIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Selected Day Tooltip
                    metrics.getOrNull(selectedBarIndex)?.let { chosen ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${chosen.dayLabel} (${chosen.dateKey})", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = "Taken: ${chosen.confirmed} • Missed/No: ${chosen.missed} (${chosen.adherenceRate}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Escalation & Alert Audit Trail", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        AlertFilter.ALL to "All Alerts (${uiState.alerts.size})",
                        AlertFilter.VOICE_ASSISTANT to "Voice Assistant (${uiState.voiceActions.size})",
                        AlertFilter.MISSED_DOSE to "Missed Dose",
                        AlertFilter.DOSE_DECLINED to "Declined (NO)",
                        AlertFilter.SILENCE_48H_ESCALATION to "48h Silence"
                    )
                    chips.forEach { (filter, label) ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("history_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (selectedFilter == AlertFilter.VOICE_ASSISTANT) {
            if (sortedVoiceActions.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "No voice assistant actions recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(sortedVoiceActions, key = { it.id }) { action ->
                    val dateStr = remember(action.timestamp) {
                        "${IndiaTime.format("MMM d, hh:mm a", action.timestamp)} IST"
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${action.assistantName} • ${action.intent.name.replace("_", " ")}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Heard: \"${action.heardText}\"",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Reply: ${action.replyText}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = action.outcomeSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (filteredAlerts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "No alert history recorded for this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredAlerts, key = { it.id }) { alert ->
                val dateStr = remember(alert.timestamp) {
                    "${IndiaTime.format("MMM d, hh:mm a", alert.timestamp)} IST"
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = alert.type.name.replace("_", " "),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(alert.details, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${alert.channelUsed.name} • ${alert.status.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (alert.archivedAt != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "Archived (${alert.archivedReason ?: "RESOLVED"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedFilter == AlertFilter.ALL && sortedVoiceActions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Recent Voice Assistant Actions", style = MaterialTheme.typography.titleMedium)
            }
            items(sortedVoiceActions.take(10), key = { "recent_${it.id}" }) { action ->
                val dateStr = remember(action.timestamp) {
                    "${IndiaTime.format("MMM d, hh:mm a", action.timestamp)} IST"
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${action.assistantName} • ${action.intent.name.replace("_", " ")}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Heard: \"${action.heardText}\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Reply: ${action.replyText}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = action.outcomeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
