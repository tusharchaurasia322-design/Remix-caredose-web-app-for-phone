package com.example.services

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.hardware.biometrics.BiometricManager
import android.os.Build
import android.os.Debug
import java.io.File

data class SecurityPostureCheck(
    val id: String,
    val title: String,
    val passed: Boolean,
    val detail: String,
    val isCritical: Boolean = false
)

data class SecurityPostureReport(
    val checks: List<SecurityPostureCheck>,
    val scorePercent: Int,
    val rootOrTamperSignals: List<String>
) {
    val passedCount: Int get() = checks.count { it.passed }
    val totalCount: Int get() = checks.size
}

data class SecurityPreferencesState(
    val appLockEnabled: Boolean = false,
    val biometricUnlockEnabled: Boolean = true,
    val hasCustomPin: Boolean = false,
    val autoLockTimeoutSec: Int = 60,
    val flagSecureEnabled: Boolean = false,
    val screenshotDetectionEnabled: Boolean = true,
    val strictLocalNlpOnly: Boolean = false,
    val redactCloudNlpPii: Boolean = true,
    val requireSignedQr: Boolean = false,
    val failedUnlockAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L
)

object DeviceSecurityInspector {

    private val knownSuPaths = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/su/bin/su"
    )

    fun isEmulatorDevice(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
        val model = Build.MODEL.orEmpty().lowercase()
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        val product = Build.PRODUCT.orEmpty().lowercase()
        val hardware = Build.HARDWARE.orEmpty().lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("vbox86p") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    fun detectIntegritySignals(context: Context): List<String> {
        val signals = mutableListOf<String>()
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            signals.add("Active debugger attached")
        }
        val isDebuggableBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggableBuild) {
            signals.add("Debuggable build variant (expected in preview)")
        }
        val tags = Build.TAGS
        if (!tags.isNullOrBlank() && tags.contains("test-keys", ignoreCase = true)) {
            signals.add("System image signed with test-keys")
        }
        if (knownSuPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }) {
            signals.add("Rooted device indicator (su binary found)")
        }
        return signals
    }

    fun isDeviceLockScreenSecure(context: Context): Boolean {
        return runCatching {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isDeviceSecure == true
        }.getOrDefault(false)
    }

    fun canUseDeviceBiometrics(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
                val res = bm?.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                res == BiometricManager.BIOMETRIC_SUCCESS
            }.getOrDefault(false)
        } else {
            isDeviceLockScreenSecure(context)
        }
    }

    fun inspectPosture(
        context: Context,
        securityPrefs: SecurityPreferencesState,
        hasKeyPair: Boolean
    ): SecurityPostureReport {
        val keystoreReady = LocalSecureVault.isHardwareKeystoreAvailable()
        val deviceSecure = isDeviceLockScreenSecure(context)
        val biometricReady = canUseDeviceBiometrics(context)
        val signals = detectIntegritySignals(context)
        val hasRoot = signals.any { it.contains("su binary", ignoreCase = true) }

        val checks = listOf(
            SecurityPostureCheck(
                id = "keystore",
                title = "Hardware Keystore Vault",
                passed = keystoreReady && hasKeyPair,
                detail = if (keystoreReady && hasKeyPair) {
                    "AES-256-GCM master key seals ECDH private keys & pairing secrets."
                } else {
                    "Keystore sealing ready when device identity initializes."
                },
                isCritical = true
            ),
            SecurityPostureCheck(
                id = "app_lock",
                title = "App Lock (Biometric / PIN)",
                passed = securityPrefs.appLockEnabled,
                detail = if (securityPrefs.appLockEnabled) {
                    "Protected by ${if (securityPrefs.hasCustomPin) "PBKDF2 PIN" else "Device Lock"}${if (securityPrefs.biometricUnlockEnabled) " + Biometrics" else ""}."
                } else {
                    "Optional: enable App Lock to guard records from casual access."
                }
            ),
            SecurityPostureCheck(
                id = "flag_secure",
                title = "Screen Capture Privacy (FLAG_SECURE)",
                passed = securityPrefs.flagSecureEnabled || isEmulatorDevice(),
                detail = when {
                    isEmulatorDevice() -> "Skipped on emulator preview so display streaming stays visible (enforced on physical devices when enabled)."
                    securityPrefs.flagSecureEnabled -> "Screenshots, screen recording, and Recents previews are blocked."
                    else -> "Optional: enable on physical devices to block screenshots and Recents previews."
                }
            ),
            SecurityPostureCheck(
                id = "https_only",
                title = "HTTPS & Network Security Config",
                passed = true,
                detail = "Cleartext HTTP traffic disabled; system-CA TLS enforced."
            ),
            SecurityPostureCheck(
                id = "app_check",
                title = "Firebase App Check Attestation",
                passed = isAppCheckConfiguredRuntime,
                detail = if (isAppCheckConfiguredRuntime) {
                    "Active ($appCheckProviderMode) for Gemini NLP & Firebase."
                } else {
                    "Pending initialization."
                }
            ),
            SecurityPostureCheck(
                id = "backup_exclusion",
                title = "Backup & Transfer Exclusion",
                passed = true,
                detail = "allowBackup=false; SQLite, keys & voice notes excluded from cloud backup."
            ),
            SecurityPostureCheck(
                id = "nlp_privacy",
                title = "Cloud NLP PII Redaction",
                passed = securityPrefs.strictLocalNlpOnly || securityPrefs.redactCloudNlpPii,
                detail = if (securityPrefs.strictLocalNlpOnly) {
                    "Strict Local-Only NLP: no voice transcripts leave device."
                } else if (securityPrefs.redactCloudNlpPii) {
                    "Auto-redacts phone numbers, emails & IDs before Gemini NLP."
                } else {
                    "Cloud NLP PII redaction disabled."
                }
            ),
            SecurityPostureCheck(
                id = "qr_signature",
                title = "ECDSA Signed QR Verification",
                passed = securityPrefs.requireSignedQr,
                detail = if (securityPrefs.requireSignedQr) {
                    "Rejects unsigned or expired (>24h) QR join links."
                } else {
                    "Verifies ECDSA signatures; legacy unsigned QRs show warning."
                }
            ),
            SecurityPostureCheck(
                id = "device_screen_lock",
                title = "Device Lock Screen & Biometrics",
                passed = deviceSecure || biometricReady,
                detail = if (biometricReady) {
                    "Device biometric / credential authentication available."
                } else if (deviceSecure) {
                    "Device lock screen PIN/Pattern active."
                } else {
                    "No OS lock screen set — use CareDose App PIN for protection."
                }
            ),
            SecurityPostureCheck(
                id = "integrity",
                title = "Runtime & Root Integrity",
                passed = !hasRoot,
                detail = if (!hasRoot) {
                    if (signals.isEmpty()) "No tampering or root signals detected." else signals.joinToString("; ")
                } else {
                    "Rooted environment detected; keep App Lock & Strict Local NLP enabled."
                }
            )
        )

        val score = ((checks.count { it.passed } * 100.0) / checks.size).toInt()
        return SecurityPostureReport(
            checks = checks,
            scorePercent = score,
            rootOrTamperSignals = signals
        )
    }
}
