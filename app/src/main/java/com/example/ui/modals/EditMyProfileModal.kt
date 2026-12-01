package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.MyProfile
import com.example.data.model.PatientProfile
import com.example.data.model.UserRole
import com.example.services.DisabilityCatalog
import com.example.ui.screens.DisabilitySelectorList
import java.util.UUID

@Composable
fun EditMyProfileModal(
    initialMyProfile: MyProfile?,
    activePatient: PatientProfile?,
    currentRole: UserRole,
    preferredLanguageCode: String,
    onSave: (MyProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialMyProfile, activePatient) {
        mutableStateOf(initialMyProfile?.name?.ifBlank { null } ?: activePatient?.name.orEmpty())
    }
    var ageOrDob by remember(initialMyProfile, activePatient) {
        mutableStateOf(
            initialMyProfile?.age?.toString()
                ?: initialMyProfile?.dob
                ?: activePatient?.age?.toString()
                ?: activePatient?.dob
                ?: ""
        )
    }
    var phone by remember(initialMyProfile, activePatient) {
        mutableStateOf(initialMyProfile?.phone?.ifBlank { null } ?: activePatient?.phone.orEmpty())
    }
    var condition by remember(initialMyProfile, activePatient) {
        mutableStateOf(initialMyProfile?.condition?.ifBlank { null } ?: activePatient?.condition.orEmpty())
    }
    var relationship by remember(initialMyProfile) {
        mutableStateOf(initialMyProfile?.relationship.orEmpty())
    }
    var disabilities by remember(initialMyProfile, activePatient) {
        mutableStateOf(initialMyProfile?.disabilities?.ifEmpty { activePatient?.disabilities.orEmpty() }
            ?: activePatient?.disabilities.orEmpty())
    }
    var disabilityOther by remember(initialMyProfile, activePatient) {
        mutableStateOf(initialMyProfile?.disabilityOther ?: activePatient?.disabilityOther.orEmpty())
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
                .testTag("edit_my_profile_modal")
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
                    Text("Edit My Profile", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ageOrDob,
                    onValueChange = { ageOrDob = it },
                    label = { Text("Age or Date of Birth") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (currentRole == UserRole.PATIENT) {
                    OutlinedTextField(
                        value = condition,
                        onValueChange = { condition = it },
                        label = { Text("Condition / Disease") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DisabilityCatalog.quickConditionChips.take(3).forEach { chip ->
                            FilterChip(
                                selected = condition.contains(chip, ignoreCase = true),
                                onClick = {
                                    condition = if (condition.isBlank()) chip else "$condition, $chip"
                                },
                                label = { Text(chip, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it },
                        label = { Text("Relationship to Patient") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Disability / Support Needs (optional)", style = MaterialTheme.typography.titleSmall)
                DisabilitySelectorList(
                    selectedDisabilities = disabilities,
                    otherText = disabilityOther,
                    onToggleOption = { option ->
                        disabilities = DisabilityCatalog.toggleDisabilitySelection(disabilities, option)
                    },
                    onOtherTextChange = { disabilityOther = it }
                )

                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        val trimmedAge = ageOrDob.trim()
                        val parsedAge = trimmedAge.toIntOrNull()
                        val saved = MyProfile(
                            id = "my_profile_primary",
                            profileId = initialMyProfile?.profileId?.ifBlank { UUID.randomUUID().toString() }
                                ?: UUID.randomUUID().toString(),
                            role = currentRole,
                            name = name.trim(),
                            age = parsedAge,
                            dob = if (parsedAge != null) "Age $parsedAge" else trimmedAge.ifBlank { null },
                            phone = phone.trim().ifBlank { null },
                            relationship = relationship.trim().ifBlank { null },
                            condition = condition.trim().ifBlank { null },
                            disabilities = disabilities,
                            disabilityOther = disabilityOther.trim().ifBlank { null },
                            preferredLanguage = preferredLanguageCode,
                            updatedAt = System.currentTimeMillis()
                        )
                        onSave(saved)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("save_my_profile_button")
                ) {
                    Text("Save Profile")
                }
            }
        }
    }
}
