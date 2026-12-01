package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccessibilitySettings
import com.example.data.model.AppMode
import com.example.data.model.PatientProfile
import com.example.services.I18nService
import com.example.services.TKey
import com.example.ui.theme.CareDualButtonBg
import com.example.ui.theme.CareDualButtonText
import com.example.ui.theme.CareTealDark
import com.example.ui.theme.HighContrastCyan

@Composable
fun HeaderBar(
    settings: AccessibilitySettings,
    appMode: AppMode,
    activePatient: PatientProfile?,
    patients: List<PatientProfile>,
    onSelectPatient: (PatientProfile) -> Unit,
    onOpenAddPatient: () -> Unit,
    onSetAppMode: (AppMode) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleHighContrast: () -> Unit,
    onOpenAuditGuide: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenQrScanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val highContrast = settings.highContrast
    val containerColor = if (highContrast) MaterialTheme.colorScheme.surface else CareTealDark
    val contentColor = if (highContrast) MaterialTheme.colorScheme.primary else Color.White
    val pillBg = if (highContrast) Color(0xFF1F1F24) else Color.White.copy(alpha = 0.14f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Brand & Quick Accessibility Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (highContrast) contentColor else Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "C",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (highContrast) Color.Black else CareTealDark
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = I18nService.t(TKey.APP_NAME, settings.language),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = pillBg
                            ) {
                                Text(
                                    text = I18nService.t(TKey.ZERO_COST_BADGE, settings.language).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!settings.simplifiedMode) {
                            Text(
                                text = I18nService.t(TKey.TAGLINE, settings.language),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (highContrast) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (highContrast) MaterialTheme.colorScheme.onSurface else contentColor.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    Surface(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(12.dp),
                        color = pillBg,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("header_language_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = I18nService.t(TKey.LANGUAGE, settings.language),
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = settings.language.nativeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }

                    HeaderIconPill(
                        icon = Icons.Filled.QrCodeScanner,
                        contentDescription = "Scan QR",
                        pillBg = pillBg,
                        tint = contentColor,
                        testTag = "header_scan_qr_button",
                        onClick = onOpenQrScanner
                    )

                    HeaderIconPill(
                        icon = Icons.Filled.Tune,
                        contentDescription = I18nService.t(TKey.ACCESSIBILITY_SETTINGS, settings.language),
                        pillBg = pillBg,
                        tint = contentColor,
                        testTag = "header_a11y_settings_button",
                        onClick = onOpenAccessibilitySettings
                    )

                    HeaderIconPill(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Architecture & Audit Guide",
                        pillBg = pillBg,
                        tint = contentColor,
                        testTag = "header_audit_guide_button",
                        onClick = onOpenAuditGuide
                    )

                    HeaderIconPill(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = I18nService.t(TKey.HELP_AND_SUPPORT, settings.language),
                        pillBg = pillBg,
                        tint = contentColor,
                        testTag = "header_help_button",
                        onClick = onOpenHelp
                    )
                }
            }

            HorizontalDivider(color = contentColor.copy(alpha = if (highContrast) 0.55f else 0.2f))

            // Patient selector + Prominent High-Contrast Toggle Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                var patientMenuExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (patients.isNotEmpty()) patientMenuExpanded = true else onOpenAddPatient()
                            }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 4.dp)
                            .testTag("header_patient_selector")
                    ) {
                        Text(
                            text = "${I18nService.t(TKey.PATIENT, settings.language)}: ",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (highContrast) MaterialTheme.colorScheme.onSurface else contentColor.copy(alpha = 0.85f)
                        )
                        Text(
                            text = activePatient?.name ?: "+ ${I18nService.t(TKey.ADD_PATIENT_INFO, settings.language)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (highContrast) MaterialTheme.colorScheme.primary else Color.White,
                            textDecoration = TextDecoration.Underline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (patients.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Switch patient",
                                tint = contentColor
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = patientMenuExpanded,
                        onDismissRequest = { patientMenuExpanded = false }
                    ) {
                        patients.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name, fontWeight = if (p.id == activePatient?.id) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    onSelectPatient(p)
                                    patientMenuExpanded = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("+ ${I18nService.t(TKey.ADD_PATIENT_INFO, settings.language)}") },
                            onClick = {
                                patientMenuExpanded = false
                                onOpenAddPatient()
                            }
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Clear, accessible High-Contrast Toggle Pill visible across all screens
                Surface(
                    onClick = onToggleHighContrast,
                    shape = RoundedCornerShape(12.dp),
                    color = if (highContrast) HighContrastCyan else pillBg,
                    contentColor = if (highContrast) Color.Black else Color.White,
                    border = BorderStroke(
                        if (highContrast) 1.5.dp else 1.dp,
                        if (highContrast) Color.White else Color.White.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            toggleableState = if (highContrast) ToggleableState.On else ToggleableState.Off
                        }
                        .testTag("header_high_contrast_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Contrast,
                            contentDescription = I18nService.t(TKey.HIGH_CONTRAST, settings.language),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (highContrast) "Contrast ON" else "Contrast",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Role Switcher Row: Patient | Guardian | Dual (Test)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (highContrast) Color(0xFF18181D) else Color.Black.copy(alpha = 0.22f))
                    .then(
                        if (highContrast) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        else Modifier
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val modes = buildList {
                    add(Triple(AppMode.PATIENT, I18nService.t(TKey.PATIENT, settings.language), Icons.Filled.Person))
                    add(Triple(AppMode.GUARDIAN, I18nService.t(TKey.GUARDIAN, settings.language).substringBefore(" ("), Icons.Filled.Shield))
                    if (appMode == AppMode.DUAL) {
                        add(Triple(AppMode.DUAL, I18nService.t(TKey.DUAL_MODE, settings.language), Icons.Filled.VerifiedUser))
                    }
                }
                modes.forEach { (mode, label, icon) ->
                    val selected = appMode == mode
                    val selectedBg = when {
                        selected && highContrast -> contentColor
                        selected && mode == AppMode.DUAL -> CareDualButtonBg
                        selected -> Color.White
                        else -> Color.Transparent
                    }
                    val selectedFg = when {
                        selected && highContrast -> Color.Black
                        selected && mode == AppMode.DUAL -> CareDualButtonText
                        selected -> CareTealDark
                        highContrast -> MaterialTheme.colorScheme.onSurface
                        else -> Color.White.copy(alpha = 0.92f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(selectedBg)
                            .then(
                                if (selected && highContrast) Modifier.border(1.dp, Color.White, RoundedCornerShape(9.dp))
                                else Modifier
                            )
                            .clickable(role = Role.Tab) { onSetAppMode(mode) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = selectedFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = selectedFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconPill(
    icon: ImageVector,
    contentDescription: String,
    pillBg: Color,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = pillBg,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
