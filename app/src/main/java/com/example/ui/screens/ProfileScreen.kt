package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MyProfile
import com.example.data.model.QrSharePreferences
import com.example.data.model.UserRole
import com.example.services.QrCodeGenerator
import com.example.ui.modals.EnlargedQrDialog
import com.example.viewmodel.CareDoseUiState

@Composable
fun ProfileScreen(
    uiState: CareDoseUiState,
    onEditProfile: () -> Unit,
    onUpdateQrSharePrefs: ((QrSharePreferences) -> QrSharePreferences) -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sharePrefs = uiState.appRolePrefs.qrSharePrefs
    val myProfile = uiState.myProfile
    val activePatient = uiState.activePatient
    val displayRole = myProfile?.role ?: uiState.appRolePrefs.role ?: UserRole.PATIENT
    var showEnlargedQr by remember { mutableStateOf(false) }

    val displayName = myProfile?.name?.ifBlank { null }
        ?: activePatient?.name
        ?: "Not Set"
    val displayAge = myProfile?.age?.toString()
        ?: activePatient?.age?.toString()
        ?: myProfile?.dob
        ?: activePatient?.dob
        ?: "Not provided"
    val displayPhone = myProfile?.phone?.ifBlank { null }
        ?: activePatient?.phone
        ?: "Not provided"
    val displayCondition = myProfile?.condition?.ifBlank { null }
        ?: activePatient?.condition
    val displayDisabilities = myProfile?.disabilities?.ifEmpty { activePatient?.disabilities.orEmpty() }
        ?: activePatient?.disabilities.orEmpty()
    val displayRelationship = myProfile?.relationship?.ifBlank { null }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("My Profile", style = MaterialTheme.typography.headlineSmall)
            }
        }

        // Personal Details Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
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
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (displayRole == UserRole.GUARDIAN) "GUARDIAN / CAREGIVER" else "PATIENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onEditProfile,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_my_profile_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }
                    }

                    HorizontalDivider()

                    ProfileFieldRow("Age / DOB", displayAge)
                    ProfileFieldRow("Phone", displayPhone)
                    if (displayRole == UserRole.PATIENT && !displayCondition.isNullOrBlank()) {
                        ProfileFieldRow("Condition", displayCondition)
                    }
                    if (displayRole == UserRole.GUARDIAN && !displayRelationship.isNullOrBlank()) {
                        ProfileFieldRow("Relationship", displayRelationship)
                    }
                    if (displayDisabilities.isNotEmpty()) {
                        val extra = myProfile?.disabilityOther?.takeIf { it.isNotBlank() }
                            ?: activePatient?.disabilityOther?.takeIf { it.isNotBlank() }
                        ProfileFieldRow(
                            "Disabilities",
                            displayDisabilities.joinToString(", ") + (extra?.let { " ($it)" } ?: "")
                        )
                    }
                    if (displayRole == UserRole.PATIENT) {
                        ProfileFieldRow("Medicines", "${uiState.medicines.size} active scheduled")
                    }
                }
            }
        }

        // QR Privacy Controls + Large Profile QR
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("What goes in my QR code", style = MaterialTheme.typography.titleMedium)
                    }

                    QrFieldSwitch("Name", sharePrefs.includeName, "qr_toggle_name") { v ->
                        onUpdateQrSharePrefs { it.copy(includeName = v) }
                    }
                    QrFieldSwitch("Age", sharePrefs.includeAge, "qr_toggle_age") { v ->
                        onUpdateQrSharePrefs { it.copy(includeAge = v) }
                    }
                    QrFieldSwitch("Phone", sharePrefs.includePhone, "qr_toggle_phone") { v ->
                        onUpdateQrSharePrefs { it.copy(includePhone = v) }
                    }
                    QrFieldSwitch("Condition", sharePrefs.includeCondition, "qr_toggle_condition") { v ->
                        onUpdateQrSharePrefs { it.copy(includeCondition = v) }
                    }
                    QrFieldSwitch("Disability", sharePrefs.includeDisability, "qr_toggle_disability") { v ->
                        onUpdateQrSharePrefs { it.copy(includeDisability = v) }
                    }
                    QrFieldSwitch("Medicines and schedule", sharePrefs.includeMedicines, "qr_toggle_medicines") { v ->
                        onUpdateQrSharePrefs { it.copy(includeMedicines = v) }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Anyone who scans this QR can read these details. Turn off anything you do not want to share.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (uiState.profileQrMedicinesDropped) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Notice: Your medicines list was omitted automatically so the QR code stays compact and easy to scan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Large QR Code
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        uiState.profileQrBitmap?.let { bmp ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(14.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "CareDose Profile QR Code",
                                    modifier = Modifier
                                        .size(220.dp)
                                        .testTag("profile_qr_image")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEnlargedQr = true },
                            enabled = uiState.profileQrBitmap != null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_qr_enlarge_button")
                        ) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Enlarge", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val bmp = uiState.profileQrBitmap
                                if (bmp != null) {
                                    val saved = QrCodeGenerator.saveQrPngToGallery(context, bmp)
                                    onShowMessage(
                                        if (saved) "Profile QR saved to Pictures/CareDose."
                                        else "Could not save QR image."
                                    )
                                }
                            },
                            enabled = uiState.profileQrBitmap != null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_qr_save_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save QR", maxLines = 1)
                        }
                    }

                    Button(
                        onClick = {
                            if (uiState.profileQrUrl.isNotBlank()) {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "CareDose Profile Invite")
                                    putExtra(Intent.EXTRA_TEXT, uiState.profileQrUrl)
                                }
                                context.startActivity(Intent.createChooser(share, "Share CareDose Profile Link"))
                            }
                        },
                        enabled = uiState.profileQrUrl.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_qr_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share link")
                    }

                    OutlinedButton(
                        onClick = onOpenQrScanner,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_scan_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan QR")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showEnlargedQr && uiState.profileQrBitmap != null) {
        EnlargedQrDialog(
            qrBitmap = uiState.profileQrBitmap,
            sasCode = uiState.deviceFingerprint,
            onDismiss = { showEnlargedQr = false }
        )
    }
}

@Composable
private fun ProfileFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QrFieldSwitch(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
