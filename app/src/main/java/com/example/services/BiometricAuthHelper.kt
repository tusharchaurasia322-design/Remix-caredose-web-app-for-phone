package com.example.services

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object BiometricAuthHelper {

    fun isBiometricOrCredentialAvailable(context: Context): Boolean {
        return DeviceSecurityInspector.canUseDeviceBiometrics(context)
    }

    fun authenticateWithPrompt(
        context: Context,
        title: String = "Unlock CareDose",
        subtitle: String = "Verify your identity to access medications and guardian records",
        negativeButtonText: String = "Use CareDose PIN",
        onSuccess: () -> Unit,
        onUsePinFallback: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onUsePinFallback()
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
                val canStrongOrCred = bm?.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                ) == BiometricManager.BIOMETRIC_SUCCESS
                if (canStrongOrCred) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    onUsePinFallback()
                    return
                }
            } else {
                builder.setNegativeButton(negativeButtonText, executor) { _, _ ->
                    onUsePinFallback()
                }
            }

            val prompt = builder.build()
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL
                        ) {
                            onUsePinFallback()
                        } else if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onError(errString?.toString() ?: "Biometric authentication failed.")
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // Framework handles retry prompt; no-op
                    }
                }
            )
        } catch (t: Throwable) {
            onUsePinFallback()
        }
    }

    @Suppress("DEPRECATION")
    fun createLegacyCredentialConfirmIntent(context: Context, title: String, desc: String): Intent? {
        return runCatching {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.createConfirmDeviceCredentialIntent(title, desc)
        }.getOrNull()
    }
}
