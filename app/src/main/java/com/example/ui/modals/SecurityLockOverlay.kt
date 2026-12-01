package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.services.BiometricAuthHelper
import com.example.services.SecurityPreferencesState

@Composable
fun SecurityLockOverlay(
    securityPrefs: SecurityPreferencesState,
    unlockError: String?,
    lockoutRemainingSec: Int,
    onUnlockWithPin: (String) -> Unit,
    onUnlockWithBiometricSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canBiometrics = remember(context) { BiometricAuthHelper.isBiometricOrCredentialAvailable(context) }
    var pinInput by remember { mutableStateOf("") }
    var bioStatusMsg by remember { mutableStateOf<String?>(null) }

    val launchBiometricPrompt = remember(context, canBiometrics) {
        {
            if (canBiometrics) {
                BiometricAuthHelper.authenticateWithPrompt(
                    context = context,
                    onSuccess = {
                        bioStatusMsg = null
                        onUnlockWithBiometricSuccess()
                    },
                    onUsePinFallback = {
                        bioStatusMsg = if (securityPrefs.hasCustomPin) {
                            "Enter your CareDose PIN below."
                        } else {
                            "Biometrics unavailable. Please try again."
                        }
                    },
                    onError = { err -> bioStatusMsg = err }
                )
            }
        }
    }

    LaunchedEffect(securityPrefs.biometricUnlockEnabled, canBiometrics) {
        if (securityPrefs.biometricUnlockEnabled && canBiometrics) {
            launchBiometricPrompt()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("security_lock_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "CareDose Locked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "CareDose is Locked",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Verify your identity to access medication records, guardian links, and voice recordings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (securityPrefs.hasCustomPin) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { v -> pinInput = v.filter { it.isDigit() }.take(8) },
                            label = { Text("CareDose PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (pinInput.length >= 4 && lockoutRemainingSec <= 0) {
                                        onUnlockWithPin(pinInput)
                                        pinInput = ""
                                    }
                                }
                            ),
                            singleLine = true,
                            enabled = lockoutRemainingSec <= 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_overlay_pin_input")
                        )
                        Button(
                            onClick = {
                                val entered = pinInput
                                pinInput = ""
                                onUnlockWithPin(entered)
                            },
                            enabled = pinInput.length >= 4 && lockoutRemainingSec <= 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("lock_overlay_unlock_pin_button")
                        ) {
                            Text(
                                if (lockoutRemainingSec > 0) {
                                    "Locked — wait ${lockoutRemainingSec}s"
                                } else {
                                    "Unlock with PIN"
                                }
                            )
                        }
                    }

                    if (securityPrefs.biometricUnlockEnabled && canBiometrics) {
                        OutlinedButton(
                            onClick = launchBiometricPrompt,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("lock_overlay_biometric_button")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock with Biometrics / Device Lock")
                        }
                    }

                    val err = unlockError ?: bioStatusMsg
                    if (!err.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Urgent due-dose reminders remain active for patient safety.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
