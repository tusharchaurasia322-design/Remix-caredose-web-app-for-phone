package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccessibilitySettings
import com.example.data.model.AppRolePrefs
import com.example.data.model.FontSizeOption
import com.example.data.model.QrSharePreferences
import com.example.data.model.SecurityAuditEntry
import com.example.data.model.SupportedLanguage
import com.example.data.model.UserRole
import com.example.services.LocalSecureVault
import com.example.services.PinHashRecord
import com.example.services.SecurityPreferencesState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "caredose_prefs")

class AccessibilityPreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val SIMPLIFIED_MODE = booleanPreferencesKey("simplified_mode")
        val LARGE_BUTTON_MODE = booleanPreferencesKey("large_button_mode")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val VISUAL_FLASH = booleanPreferencesKey("visual_flash")
        val TREMOR_SAFEGUARD = booleanPreferencesKey("tremor_safeguard")
        val VOICE_COMMANDS = booleanPreferencesKey("voice_commands")
        val CAREGIVER_ASSISTANT_ENABLED = booleanPreferencesKey("caregiver_assistant_enabled")
        val CAREGIVER_NAME = stringPreferencesKey("caregiver_name")
        val CAREGIVER_VOICE_NAME = stringPreferencesKey("caregiver_voice_name")
        val CAREGIVER_VOICE_RATE = floatPreferencesKey("caregiver_voice_rate")
        val CAREGIVER_ALWAYS_LISTENING = booleanPreferencesKey("caregiver_always_listening")
        val FLOATING_X = floatPreferencesKey("floating_x")
        val FLOATING_Y = floatPreferencesKey("floating_y")
        val DISABILITIES = stringSetPreferencesKey("selected_disabilities")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ECDH_PUB_KEY = stringPreferencesKey("ecdh_pub_key")
        val ECDH_PRIV_KEY = stringPreferencesKey("ecdh_priv_key")
        val REMOTE_PUSH_ENABLED = booleanPreferencesKey("remote_push_enabled")

        // First-run role, onboarding & QR sharing privacy toggles
        val CAREDOSE_ROLE = stringPreferencesKey("CAREDOSE_ROLE")
        val CAREDOSE_ONBOARDED = booleanPreferencesKey("CAREDOSE_ONBOARDED")
        val PROFILE_UUID = stringPreferencesKey("CAREDOSE_PROFILE_UUID")
        val QR_SHARE_NAME = booleanPreferencesKey("qr_share_name")
        val QR_SHARE_AGE = booleanPreferencesKey("qr_share_age")
        val QR_SHARE_PHONE = booleanPreferencesKey("qr_share_phone")
        val QR_SHARE_CONDITION = booleanPreferencesKey("qr_share_condition")
        val QR_SHARE_DISABILITY = booleanPreferencesKey("qr_share_disability")
        val QR_SHARE_MEDICINES = booleanPreferencesKey("qr_share_medicines")
        val FIRED_REMINDER_KEYS = stringSetPreferencesKey("fired_reminder_keys")

        // Security Center & Privacy Controls
        val SEC_APP_LOCK_ENABLED = booleanPreferencesKey("sec_app_lock_enabled")
        val SEC_BIOMETRIC_ENABLED = booleanPreferencesKey("sec_biometric_enabled")
        val SEC_PIN_SALT = stringPreferencesKey("sec_pin_salt")
        val SEC_PIN_HASH = stringPreferencesKey("sec_pin_hash")
        val SEC_AUTO_LOCK_SEC = intPreferencesKey("sec_auto_lock_sec")
        val SEC_FLAG_SECURE = booleanPreferencesKey("sec_flag_secure")
        val SEC_SCREENSHOT_DETECT = booleanPreferencesKey("sec_screenshot_detect")
        val SEC_STRICT_LOCAL_NLP = booleanPreferencesKey("sec_strict_local_nlp")
        val SEC_REDACT_NLP_PII = booleanPreferencesKey("sec_redact_nlp_pii")
        val SEC_REQUIRE_SIGNED_QR = booleanPreferencesKey("sec_require_signed_qr")
        val SEC_FAILED_ATTEMPTS = intPreferencesKey("sec_failed_attempts")
        val SEC_LOCKOUT_UNTIL_MS = longPreferencesKey("sec_lockout_until_ms")
        val SEC_AUDIT_LOG_JSON = stringPreferencesKey("sec_audit_log_json")
    }

    val settingsFlow: Flow<AccessibilitySettings> = context.dataStore.data.map { prefs ->
        AccessibilitySettings(
            language = SupportedLanguage.fromCode(prefs[Keys.LANGUAGE]),
            fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizeOption.valueOf(it) }.getOrNull() }
                ?: FontSizeOption.NORMAL,
            highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            simplifiedMode = prefs[Keys.SIMPLIFIED_MODE] ?: false,
            largeButtonMode = prefs[Keys.LARGE_BUTTON_MODE] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsRate = prefs[Keys.TTS_RATE] ?: 0.85f,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            visualFlashingAlert = prefs[Keys.VISUAL_FLASH] ?: true,
            confirmationSafeguard = prefs[Keys.TREMOR_SAFEGUARD] ?: false,
            voiceCommandsEnabled = prefs[Keys.VOICE_COMMANDS] ?: true,
            caregiverAssistantEnabled = prefs[Keys.CAREGIVER_ASSISTANT_ENABLED] ?: false,
            caregiverName = prefs[Keys.CAREGIVER_NAME] ?: "",
            caregiverVoiceName = prefs[Keys.CAREGIVER_VOICE_NAME] ?: "",
            caregiverVoiceRate = prefs[Keys.CAREGIVER_VOICE_RATE] ?: 0.90f,
            caregiverAlwaysListening = prefs[Keys.CAREGIVER_ALWAYS_LISTENING] ?: false,
            floatingBtnOffsetX = prefs[Keys.FLOATING_X] ?: 0f,
            floatingBtnOffsetY = prefs[Keys.FLOATING_Y] ?: 0f,
            selectedDisabilities = prefs[Keys.DISABILITIES] ?: emptySet(),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    val appRolePrefsFlow: Flow<AppRolePrefs> = context.dataStore.data.map { prefs ->
        val role = prefs[Keys.CAREDOSE_ROLE]?.let { runCatching { UserRole.valueOf(it) }.getOrNull() }
        AppRolePrefs(
            role = role,
            careDoseOnboarded = prefs[Keys.CAREDOSE_ONBOARDED] ?: false,
            profileUuid = prefs[Keys.PROFILE_UUID].orEmpty(),
            qrSharePrefs = QrSharePreferences(
                includeName = prefs[Keys.QR_SHARE_NAME] ?: true,
                includeAge = prefs[Keys.QR_SHARE_AGE] ?: true,
                includePhone = prefs[Keys.QR_SHARE_PHONE] ?: true,
                includeCondition = prefs[Keys.QR_SHARE_CONDITION] ?: true,
                includeDisability = prefs[Keys.QR_SHARE_DISABILITY] ?: true,
                includeMedicines = prefs[Keys.QR_SHARE_MEDICINES] ?: true
            )
        )
    }

    val securityPrefsFlow: Flow<SecurityPreferencesState> = context.dataStore.data.map { prefs ->
        val hasPin = !prefs[Keys.SEC_PIN_SALT].isNullOrBlank() && !prefs[Keys.SEC_PIN_HASH].isNullOrBlank()
        SecurityPreferencesState(
            appLockEnabled = prefs[Keys.SEC_APP_LOCK_ENABLED] ?: false,
            biometricUnlockEnabled = prefs[Keys.SEC_BIOMETRIC_ENABLED] ?: true,
            hasCustomPin = hasPin,
            autoLockTimeoutSec = prefs[Keys.SEC_AUTO_LOCK_SEC] ?: 60,
            flagSecureEnabled = prefs[Keys.SEC_FLAG_SECURE] ?: false,
            screenshotDetectionEnabled = prefs[Keys.SEC_SCREENSHOT_DETECT] ?: true,
            strictLocalNlpOnly = prefs[Keys.SEC_STRICT_LOCAL_NLP] ?: false,
            redactCloudNlpPii = prefs[Keys.SEC_REDACT_NLP_PII] ?: true,
            requireSignedQr = prefs[Keys.SEC_REQUIRE_SIGNED_QR] ?: false,
            failedUnlockAttempts = prefs[Keys.SEC_FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMs = prefs[Keys.SEC_LOCKOUT_UNTIL_MS] ?: 0L
        )
    }

    val securityAuditFlow: Flow<List<SecurityAuditEntry>> = context.dataStore.data.map { prefs ->
        parseAuditJson(prefs[Keys.SEC_AUDIT_LOG_JSON])
    }

    suspend fun getOrCreateProfileUuid(): String {
        val current = context.dataStore.data.first()[Keys.PROFILE_UUID]
        if (!current.isNullOrBlank()) return current
        val created = UUID.randomUUID().toString()
        context.dataStore.edit { it[Keys.PROFILE_UUID] = created }
        return created
    }

    suspend fun saveRoleAndOnboarding(role: UserRole, onboarded: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAREDOSE_ROLE] = role.name
            prefs[Keys.CAREDOSE_ONBOARDED] = onboarded
            if (onboarded) {
                prefs[Keys.ONBOARDING_COMPLETED] = true
            }
        }
    }

    suspend fun saveRoleOnly(role: UserRole) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAREDOSE_ROLE] = role.name
        }
    }

    suspend fun updateQrSharePrefs(transform: (QrSharePreferences) -> QrSharePreferences) {
        context.dataStore.edit { prefs ->
            val current = QrSharePreferences(
                includeName = prefs[Keys.QR_SHARE_NAME] ?: true,
                includeAge = prefs[Keys.QR_SHARE_AGE] ?: true,
                includePhone = prefs[Keys.QR_SHARE_PHONE] ?: true,
                includeCondition = prefs[Keys.QR_SHARE_CONDITION] ?: true,
                includeDisability = prefs[Keys.QR_SHARE_DISABILITY] ?: true,
                includeMedicines = prefs[Keys.QR_SHARE_MEDICINES] ?: true
            )
            val updated = transform(current)
            prefs[Keys.QR_SHARE_NAME] = updated.includeName
            prefs[Keys.QR_SHARE_AGE] = updated.includeAge
            prefs[Keys.QR_SHARE_PHONE] = updated.includePhone
            prefs[Keys.QR_SHARE_CONDITION] = updated.includeCondition
            prefs[Keys.QR_SHARE_DISABILITY] = updated.includeDisability
            prefs[Keys.QR_SHARE_MEDICINES] = updated.includeMedicines
        }
    }

    suspend fun clearAllRoleAndOnboarding() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CAREDOSE_ROLE)
            prefs.remove(Keys.CAREDOSE_ONBOARDED)
            prefs[Keys.ONBOARDING_COMPLETED] = false
        }
    }

    suspend fun getFiredReminderKeys(): Set<String> {
        return context.dataStore.data.first()[Keys.FIRED_REMINDER_KEYS].orEmpty()
    }

    suspend fun markReminderKeysFired(newKeys: Collection<String>) {
        if (newKeys.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FIRED_REMINDER_KEYS].orEmpty()
            // Keep up to the most recent 200 reminder keys so the set remains bounded
            val merged = (current + newKeys).toList().takeLast(200).toSet()
            prefs[Keys.FIRED_REMINDER_KEYS] = merged
        }
    }

    suspend fun updateSettings(transform: (AccessibilitySettings) -> AccessibilitySettings) {
        context.dataStore.edit { prefs ->
            val current = AccessibilitySettings(
                language = SupportedLanguage.fromCode(prefs[Keys.LANGUAGE]),
                fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizeOption.valueOf(it) }.getOrNull() }
                    ?: FontSizeOption.NORMAL,
                highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
                simplifiedMode = prefs[Keys.SIMPLIFIED_MODE] ?: false,
                largeButtonMode = prefs[Keys.LARGE_BUTTON_MODE] ?: false,
                ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
                ttsRate = prefs[Keys.TTS_RATE] ?: 0.85f,
                vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                visualFlashingAlert = prefs[Keys.VISUAL_FLASH] ?: true,
                confirmationSafeguard = prefs[Keys.TREMOR_SAFEGUARD] ?: false,
                voiceCommandsEnabled = prefs[Keys.VOICE_COMMANDS] ?: true,
                caregiverAssistantEnabled = prefs[Keys.CAREGIVER_ASSISTANT_ENABLED] ?: false,
                caregiverName = prefs[Keys.CAREGIVER_NAME] ?: "",
                caregiverVoiceName = prefs[Keys.CAREGIVER_VOICE_NAME] ?: "",
                caregiverVoiceRate = prefs[Keys.CAREGIVER_VOICE_RATE] ?: 0.90f,
                caregiverAlwaysListening = prefs[Keys.CAREGIVER_ALWAYS_LISTENING] ?: false,
                floatingBtnOffsetX = prefs[Keys.FLOATING_X] ?: 0f,
                floatingBtnOffsetY = prefs[Keys.FLOATING_Y] ?: 0f,
                selectedDisabilities = prefs[Keys.DISABILITIES] ?: emptySet(),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            )
            val updated = transform(current)
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.FONT_SIZE] = updated.fontSize.name
            prefs[Keys.HIGH_CONTRAST] = updated.highContrast
            prefs[Keys.SIMPLIFIED_MODE] = updated.simplifiedMode
            prefs[Keys.LARGE_BUTTON_MODE] = updated.largeButtonMode
            prefs[Keys.TTS_ENABLED] = updated.ttsEnabled
            prefs[Keys.TTS_RATE] = updated.ttsRate
            prefs[Keys.VIBRATION_ENABLED] = updated.vibrationEnabled
            prefs[Keys.VISUAL_FLASH] = updated.visualFlashingAlert
            prefs[Keys.TREMOR_SAFEGUARD] = updated.confirmationSafeguard
            prefs[Keys.VOICE_COMMANDS] = updated.voiceCommandsEnabled
            prefs[Keys.CAREGIVER_ASSISTANT_ENABLED] = updated.caregiverAssistantEnabled
            prefs[Keys.CAREGIVER_NAME] = updated.caregiverName
            prefs[Keys.CAREGIVER_VOICE_NAME] = updated.caregiverVoiceName
            prefs[Keys.CAREGIVER_VOICE_RATE] = updated.caregiverVoiceRate
            prefs[Keys.CAREGIVER_ALWAYS_LISTENING] = updated.caregiverAlwaysListening
            prefs[Keys.FLOATING_X] = updated.floatingBtnOffsetX
            prefs[Keys.FLOATING_Y] = updated.floatingBtnOffsetY
            prefs[Keys.DISABILITIES] = updated.selectedDisabilities
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
        }
    }

    suspend fun resetDefaults() {
        updateSettings { current ->
            AccessibilitySettings(
                language = current.language,
                caregiverAssistantEnabled = current.caregiverAssistantEnabled,
                caregiverName = current.caregiverName,
                caregiverVoiceName = current.caregiverVoiceName,
                caregiverVoiceRate = current.caregiverVoiceRate,
                caregiverAlwaysListening = current.caregiverAlwaysListening,
                onboardingCompleted = true
            )
        }
    }

    suspend fun getOrSaveEcdhKeyPair(generator: () -> Pair<String, String>): Pair<String, String> {
        val prefs = context.dataStore.data.first()
        val pub = prefs[Keys.ECDH_PUB_KEY]
        val storedPriv = prefs[Keys.ECDH_PRIV_KEY]
        val unsealedPriv = LocalSecureVault.unsealString(storedPriv)
        if (!pub.isNullOrBlank() && !unsealedPriv.isNullOrBlank()) {
            // Migrate legacy unsealed private keys transparently to hardware Keystore sealed ciphertext
            if (!LocalSecureVault.isSealedValue(storedPriv)) {
                saveEcdhKeyPair(pub, unsealedPriv)
            }
            return pub to unsealedPriv
        }
        val generated = generator()
        saveEcdhKeyPair(generated.first, generated.second)
        return generated
    }

    suspend fun saveEcdhKeyPair(pubBase64: String, privBase64: String) {
        val sealedPriv = LocalSecureVault.sealString(privBase64)
        context.dataStore.edit { prefs ->
            prefs[Keys.ECDH_PUB_KEY] = pubBase64
            prefs[Keys.ECDH_PRIV_KEY] = sealedPriv
        }
    }

    suspend fun updateSecurityPrefs(transform: (SecurityPreferencesState) -> SecurityPreferencesState) {
        context.dataStore.edit { prefs ->
            val hasPin = !prefs[Keys.SEC_PIN_SALT].isNullOrBlank() && !prefs[Keys.SEC_PIN_HASH].isNullOrBlank()
            val current = SecurityPreferencesState(
                appLockEnabled = prefs[Keys.SEC_APP_LOCK_ENABLED] ?: false,
                biometricUnlockEnabled = prefs[Keys.SEC_BIOMETRIC_ENABLED] ?: true,
                hasCustomPin = hasPin,
                autoLockTimeoutSec = prefs[Keys.SEC_AUTO_LOCK_SEC] ?: 60,
                flagSecureEnabled = prefs[Keys.SEC_FLAG_SECURE] ?: false,
                screenshotDetectionEnabled = prefs[Keys.SEC_SCREENSHOT_DETECT] ?: true,
                strictLocalNlpOnly = prefs[Keys.SEC_STRICT_LOCAL_NLP] ?: false,
                redactCloudNlpPii = prefs[Keys.SEC_REDACT_NLP_PII] ?: true,
                requireSignedQr = prefs[Keys.SEC_REQUIRE_SIGNED_QR] ?: false,
                failedUnlockAttempts = prefs[Keys.SEC_FAILED_ATTEMPTS] ?: 0,
                lockoutUntilMs = prefs[Keys.SEC_LOCKOUT_UNTIL_MS] ?: 0L
            )
            val updated = transform(current)
            prefs[Keys.SEC_APP_LOCK_ENABLED] = updated.appLockEnabled
            prefs[Keys.SEC_BIOMETRIC_ENABLED] = updated.biometricUnlockEnabled
            prefs[Keys.SEC_AUTO_LOCK_SEC] = updated.autoLockTimeoutSec
            prefs[Keys.SEC_FLAG_SECURE] = updated.flagSecureEnabled
            prefs[Keys.SEC_SCREENSHOT_DETECT] = updated.screenshotDetectionEnabled
            prefs[Keys.SEC_STRICT_LOCAL_NLP] = updated.strictLocalNlpOnly
            prefs[Keys.SEC_REDACT_NLP_PII] = updated.redactCloudNlpPii
            prefs[Keys.SEC_REQUIRE_SIGNED_QR] = updated.requireSignedQr
            prefs[Keys.SEC_FAILED_ATTEMPTS] = updated.failedUnlockAttempts
            prefs[Keys.SEC_LOCKOUT_UNTIL_MS] = updated.lockoutUntilMs
        }
    }

    suspend fun savePinHashRecord(record: PinHashRecord) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEC_PIN_SALT] = LocalSecureVault.sealString(record.saltBase64)
            prefs[Keys.SEC_PIN_HASH] = LocalSecureVault.sealString(record.hashBase64)
            prefs[Keys.SEC_FAILED_ATTEMPTS] = 0
            prefs[Keys.SEC_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun clearCustomPin() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SEC_PIN_SALT)
            prefs.remove(Keys.SEC_PIN_HASH)
            prefs[Keys.SEC_FAILED_ATTEMPTS] = 0
            prefs[Keys.SEC_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun getPinHashRecord(): PinHashRecord? {
        val prefs = context.dataStore.data.first()
        val salt = LocalSecureVault.unsealString(prefs[Keys.SEC_PIN_SALT]) ?: return null
        val hash = LocalSecureVault.unsealString(prefs[Keys.SEC_PIN_HASH]) ?: return null
        if (salt.isBlank() || hash.isBlank()) return null
        return PinHashRecord(saltBase64 = salt, hashBase64 = hash)
    }

    suspend fun appendSecurityAudit(category: String, message: String, severity: String = "INFO") {
        context.dataStore.edit { prefs ->
            val current = parseAuditJson(prefs[Keys.SEC_AUDIT_LOG_JSON])
            val entry = SecurityAuditEntry(
                id = "sec_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                timestampMs = System.currentTimeMillis(),
                category = category,
                message = message,
                severity = severity
            )
            val updated = (listOf(entry) + current).take(80)
            val arr = JSONArray()
            updated.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("ts", item.timestampMs)
                    put("cat", item.category)
                    put("msg", item.message)
                    put("sev", item.severity)
                })
            }
            prefs[Keys.SEC_AUDIT_LOG_JSON] = arr.toString()
        }
    }

    suspend fun clearSecurityAudit() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SEC_AUDIT_LOG_JSON)
        }
    }

    suspend fun clearSecuritySecretsOnWipe() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ECDH_PUB_KEY)
            prefs.remove(Keys.ECDH_PRIV_KEY)
            prefs.remove(Keys.SEC_PIN_SALT)
            prefs.remove(Keys.SEC_PIN_HASH)
            prefs.remove(Keys.SEC_AUDIT_LOG_JSON)
            prefs.remove(Keys.FIRED_REMINDER_KEYS)
            prefs[Keys.SEC_APP_LOCK_ENABLED] = false
            prefs[Keys.SEC_FAILED_ATTEMPTS] = 0
            prefs[Keys.SEC_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    private fun parseAuditJson(raw: String?): List<SecurityAuditEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SecurityAuditEntry(
                            id = o.optString("id"),
                            timestampMs = o.optLong("ts"),
                            category = o.optString("cat"),
                            message = o.optString("msg"),
                            severity = o.optString("sev", "INFO")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun isRemotePushEnabled(): Boolean {
        return context.dataStore.data.first()[Keys.REMOTE_PUSH_ENABLED] ?: false
    }

    companion object {
        fun generateRecommendations(
            base: AccessibilitySettings,
            needs: Set<String>
        ): AccessibilitySettings {
            var res = base.copy(selectedDisabilities = needs)
            val hasHearing = "hearing" in needs
            val hasVisual = "visual" in needs
            val hasMotor = "motor" in needs || "tremors" in needs
            val hasReading = "reading" in needs
            val hasCognitive = "cognitive" in needs

            if (hasVisual) {
                res = res.copy(
                    highContrast = true,
                    fontSize = FontSizeOption.EXTRA_LARGE,
                    largeButtonMode = true,
                    ttsEnabled = true,
                    ttsRate = 0.85f
                )
            }
            if (hasHearing) {
                res = res.copy(
                    vibrationEnabled = true,
                    visualFlashingAlert = true
                )
            }
            if (hasMotor) {
                res = res.copy(
                    largeButtonMode = true,
                    confirmationSafeguard = true,
                    simplifiedMode = true,
                    fontSize = if (res.fontSize == FontSizeOption.EXTRA_LARGE) FontSizeOption.EXTRA_LARGE else FontSizeOption.LARGE
                )
            }
            if (hasReading || hasCognitive) {
                res = res.copy(
                    simplifiedMode = true,
                    ttsEnabled = true,
                    largeButtonMode = true,
                    ttsRate = 0.80f
                )
            }
            return res
        }
    }
}
