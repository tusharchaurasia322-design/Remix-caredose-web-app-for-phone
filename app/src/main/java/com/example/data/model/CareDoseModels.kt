package com.example.data.model

enum class AppMode { PATIENT, GUARDIAN, DUAL }

enum class UserRole { PATIENT, GUARDIAN }

enum class UiTab { SCHEDULE, MEDS, GUARDIANS, HISTORY, PROFILE, SETTINGS, SIMULATION, HELP, PERMISSIONS, SECURITY }

enum class ConnectionType { BLUETOOTH, WIFI_LAN, REMOTE, NONE }

enum class PairingStatus { UNPAIRED, PENDING, PAIRED, REVOKED }

enum class DoseStatus { PENDING, CONFIRMED_YES, CONFIRMED_NO, MISSED }

enum class DoseAlertStatus { NOT_APPLICABLE, LOCAL_ONLY, QUEUED, DELIVERED, ACKNOWLEDGED }

enum class AlertType { MISSED_DOSE, DOSE_DECLINED, SILENCE_48H_ESCALATION, SYSTEM_TEST }

enum class AlertDeliveryStatus { QUEUED, SENDING, DELIVERED, ACKNOWLEDGED, FAILED }

enum class AlertChannel { BLUETOOTH, WIFI_LAN, REMOTE_PUSH, LOCAL_FALLBACK }

enum class GuardianActionType { CONFIRMED_TAKEN, CONFIRMED_DECLINED, ACKNOWLEDGED_ONLY }

enum class FontSizeOption { NORMAL, LARGE, EXTRA_LARGE }

enum class FloatingPositionPreset { BOTTOM_RIGHT, BOTTOM_LEFT, TOP_RIGHT, TOP_LEFT }

enum class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val script: String,
    val isFullySupported: Boolean,
    val speechLangCode: String,
    val sampleSpokenText: String
) {
    EN("en", "English", "English", "Latin", true, "en-US", "English language selected. Welcome to CareDose."),
    HI("hi", "Hindi", "हिन्दी", "Devanagari", true, "hi-IN", "हिन्दी भाषा चुनी गई है। केयरडोज़ में आपका स्वागत है।"),
    MR("mr", "Marathi", "मराठी", "Devanagari", true, "mr-IN", "मराठी भाषा निवडली आहे. केअरडोस मध्ये आपले स्वागत आहे।"),
    BN("bn", "Bengali", "বাংলা", "Bengali", true, "bn-IN", "বাংলা ভাষা নির্বাচিত হয়েছে। কেয়ারডোজে আপনাকে স্বাগতম।"),
    GU("gu", "Gujarati", "ગુજરાતી", "Gujarati", false, "gu-IN", "ગુજરાતી ભાષા પસંદ કરેલ છે. કેરડોઝમાં આપનું સ્વાગત છે."),
    TA("ta", "Tamil", "தமிழ்", "Tamil", false, "ta-IN", "தமிழ் மொழி தேர்ந்தெடுக்கப்பட்டது. கேர்டோஸுக்கு வரவேற்கிறோம்."),
    TE("te", "Telugu", "తెలుగు", "Telugu", false, "te-IN", "తెలుగు భాష ఎంచుకోబడింది. కేర్‌డోస్‌కు స్వాగతం."),
    KN("kn", "Kannada", "ಕನ್ನಡ", "Kannada", false, "kn-IN", "ಕನ್ನಡ ಭಾಷೆಯನ್ನು ಆಯ್ಕೆಮಾಡಲಾಗಿದೆ. ಕೇರ್ಡೋಸ್‌ಗೆ ಸ್ವಾಗತ."),
    PA("pa", "Punjabi", "ਪੰਜਾਬੀ", "Gurmukhi", false, "pa-IN", "ਪੰਜਾਬੀ ਭਾਸ਼ਾ ਚੁਣੀ ਗਈ ਹੈ। ਕੇਅਰਡੋਜ਼ ਵਿੱਚ ਤੁਹਾਡਾ ਸੁਆਗત ਹੈ।"),
    ML("ml", "Malayalam", "മലയാളം", "Malayalam", false, "ml-IN", "മലയാളം ഭಾഷ തിരഞ്ഞെടുത്തു. കെയർഡോസിലേക്ക് സ്വാഗതം."),
    OR("or", "Odia", "ଓଡ଼ିଆ", "Odia", false, "or-IN", "ଓଡ଼ିଆ ଭାଷା ଚୟନ କରାଯାଇଛି। କେୟାରଡୋଜ୍ କୁ ସ୍ୱାଗତ।"),
    AS("as", "Assamese", "অসমীয়া", "Bengali-Assamese", false, "as-IN", "অসমীয়া ভাষা বাছনি কৰা হৈছে। কেয়াৰডোজলৈ স্বাগতম।");

    companion object {
        fun fromCode(code: String?): SupportedLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

data class PatientProfile(
    val id: String,
    val name: String,
    val dob: String? = null,
    val phone: String? = null,
    val preferredLanguage: String = "en",
    val highContrast: Boolean = false,
    val largeFont: Boolean = false,
    val screenReaderVoice: Boolean = true,
    val vibrationAlert: Boolean = true,
    val lastQualifyingCheckIn: Long,
    val createdAt: Long,
    val isDemo: Boolean = false,
    val condition: String? = null,
    val disabilities: List<String> = emptyList(),
    val disabilityOther: String? = null,
    val age: Int? = null
)

data class MyProfile(
    val id: String = "my_profile_primary",
    val profileId: String,
    val role: UserRole,
    val name: String,
    val age: Int? = null,
    val dob: String? = null,
    val phone: String? = null,
    val relationship: String? = null,
    val condition: String? = null,
    val disabilities: List<String> = emptyList(),
    val disabilityOther: String? = null,
    val preferredLanguage: String = "en",
    val updatedAt: Long = System.currentTimeMillis()
)

data class QrSharePreferences(
    val includeName: Boolean = true,
    val includeAge: Boolean = true,
    val includePhone: Boolean = true,
    val includeCondition: Boolean = true,
    val includeDisability: Boolean = true,
    val includeMedicines: Boolean = true
)

data class AppRolePrefs(
    val role: UserRole? = null,
    val careDoseOnboarded: Boolean = false,
    val profileUuid: String = "",
    val qrSharePrefs: QrSharePreferences = QrSharePreferences()
)

data class SharedMedicineSummary(
    val name: String,
    val dosage: String = "",
    val scheduledTimes: List<String> = emptyList(),
    val pillColor: String? = null,
    val instructions: String = ""
)

data class DecodedJoinProfile(
    val version: Int = 1,
    val role: UserRole = UserRole.PATIENT,
    val profileId: String = "",
    val name: String? = null,
    val age: Int? = null,
    val phone: String? = null,
    val condition: String? = null,
    val disabilities: List<String> = emptyList(),
    val disabilityOther: String? = null,
    val relationship: String? = null,
    val medicines: List<SharedMedicineSummary> = emptyList(),
    val publicKey: String? = null,
    val sasCode: String? = null,
    val ownerUid: String? = null,
    val signatureVerified: Boolean = false,
    val issuedAtMs: Long? = null,
    val isExpired: Boolean = false
)

enum class RelayConnectionStatus {
    UNCONFIGURED,
    SIGNED_OUT,
    OFFLINE,
    NO_PAIRINGS,
    QUEUED,
    CONNECTED
}

data class PairingLink(
    val pairingId: String,
    val peerRole: UserRole,
    val peerName: String,
    val peerPhone: String? = null,
    val peerRelationship: String? = null,
    val peerProfileId: String = "",
    val peerUid: String = "",
    val peerPublicKey: String,
    val sharedSecretBase64: String? = null,
    val status: PairingStatus = PairingStatus.PAIRED,
    val linkedPatientId: String? = null,
    val sasCode: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class IncomingPairRequestUi(
    val pairingId: String,
    val senderUid: String,
    val recipientUid: String,
    val targetProfileId: String,
    val guardianPublicKey: String,
    val guardianName: String,
    val guardianPhone: String? = null,
    val guardianRelationship: String = "Caregiver",
    val guardianProfileId: String = "",
    val sasCode: String,
    val status: String,
    val patientConfirmed: Boolean,
    val guardianConfirmed: Boolean
)

data class ActiveSasVerificationUi(
    val pairingId: String,
    val localRole: UserRole,
    val peerName: String,
    val peerPhone: String? = null,
    val peerRelationship: String? = null,
    val peerUid: String,
    val peerProfileId: String,
    val peerPublicKey: String,
    val sasCode: String,
    val localConfirmed: Boolean,
    val peerConfirmed: Boolean,
    val isTrusted: Boolean = false
)

data class GuardianProfile(
    val id: String,
    val name: String,
    val phone: String? = null,
    val relationship: String = "Caregiver",
    val pairingPublicKey: String,
    val sharedSecret: String? = null,
    val connectionType: ConnectionType = ConnectionType.BLUETOOTH,
    val pairingStatus: PairingStatus = PairingStatus.PAIRED,
    val pairedAt: Long? = null
)

data class Medicine(
    val id: String,
    val patientId: String,
    val name: String,
    val dosage: String,
    val instructions: String = "",
    val scheduledTimes: List<String> = listOf("08:00"),
    val startDate: String = "",
    val endDate: String? = null,
    val photoPath: String? = null,
    val pillColor: String? = "Red",
    val pillShape: String? = null,
    val isActive: Boolean = true,
    val remind30MinBefore: Boolean = true,
    val remind5MinBefore: Boolean = true,
    val reminderMinutesBefore: Int? = 30,
    val alertAfter5MinMissed: Boolean = true,
    val totalStock: Int = 20,
    val lowStockThreshold: Int = 5,
    val unitType: String = "tablets",
    val voiceNotePath: String? = null
)

data class DoseEvent(
    val id: String,
    val medicineId: String,
    val patientId: String,
    val scheduledTime: Long,
    val status: DoseStatus = DoseStatus.PENDING,
    val confirmedAt: Long? = null,
    val alertStatus: DoseAlertStatus = DoseAlertStatus.NOT_APPLICABLE,
    val acknowledgedByGuardianId: String? = null,
    val acknowledgedAt: Long? = null,
    val deliveryAttemptCount: Int = 0,
    val lastAttemptLog: String? = null
)

data class AlertLogItem(
    val id: String,
    val doseEventId: String? = null,
    val patientId: String,
    val type: AlertType,
    val timestamp: Long,
    val status: AlertDeliveryStatus = AlertDeliveryStatus.QUEUED,
    val channelUsed: AlertChannel = AlertChannel.LOCAL_FALLBACK,
    val details: String,
    val isDemo: Boolean = false,
    val archivedAt: Long? = null,
    val archivedReason: String? = null
)

data class AccessibilitySettings(
    val language: SupportedLanguage = SupportedLanguage.EN,
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val highContrast: Boolean = false,
    val simplifiedMode: Boolean = false,
    val largeButtonMode: Boolean = false,
    val ttsEnabled: Boolean = true,
    val ttsRate: Float = 0.85f,
    val vibrationEnabled: Boolean = true,
    val visualFlashingAlert: Boolean = true,
    val confirmationSafeguard: Boolean = false,
    val voiceCommandsEnabled: Boolean = true,
    val caregiverAssistantEnabled: Boolean = false,
    val caregiverName: String = "",
    val caregiverVoiceName: String = "",
    val caregiverVoiceRate: Float = 0.90f,
    val caregiverAlwaysListening: Boolean = false,
    val floatingBtnOffsetX: Float = 0f,
    val floatingBtnOffsetY: Float = 0f,
    val selectedDisabilities: Set<String> = emptySet(),
    val onboardingCompleted: Boolean = false
)

enum class TimedReminderStatus {
    PENDING,
    TAKEN,
    NOT_TAKEN,
    SNOOZED,
    DISMISSED
}

data class TimedReminder(
    val id: String,
    val patientId: String,
    val medicineId: String? = null,
    val medicineName: String,
    val dosage: String = "",
    val triggerAtMs: Long,
    val originalPhrase: String = "",
    val voiceNotePath: String? = null,
    val status: TimedReminderStatus = TimedReminderStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

enum class AssistantIntent {
    CONFIRM_TAKEN,
    DECLINE_NOT_TAKEN,
    QUERY_NEXT_MEDICINE,
    QUERY_MISSED_TODAY,
    CHECK_IN_SAFE,
    ADD_MEDICINE,
    ADD_MEDICINE_STEP,
    ADD_PATIENT,
    ADD_GUARDIAN,
    TIMED_REMINDER,
    VOICE_FLOW_STEP,
    DISAMBIGUATION_CHOICE,
    UNCLEAR,
    IGNORED
}

enum class AddMedicineVoiceStep {
    IDLE,
    ASK_NAME,
    ASK_TIME,
    ASK_DOSAGE,
    CONFIRM_SAVE
}

data class AddMedicineVoiceDraft(
    val step: AddMedicineVoiceStep = AddMedicineVoiceStep.IDLE,
    val name: String = "",
    val timeHHmm: String = "",
    val dosage: String = "",
    val pillColor: String? = null,
    val voiceNotePath: String? = null,
    val invalidAttemptsOnCurrentStep: Int = 0
)

enum class VoiceAddKind {
    NONE,
    MEDICINE,
    PATIENT,
    GUARDIAN,
    TIMED_REMINDER
}

enum class VoiceModalPhase {
    IDLE,
    LISTENING,
    PROCESSING,
    PROMPT_MISSING,
    REVIEW_CONFIRM,
    ERROR
}

data class VoicePatientDraft(
    val name: String = "",
    val ageText: String = "",
    val phone: String = "",
    val condition: String = ""
)

data class VoiceGuardianDraft(
    val name: String = "",
    val relationship: String = "Caregiver",
    val phone: String = "",
    val connectionType: ConnectionType = ConnectionType.BLUETOOTH
)

data class VoiceTimedReminderDraft(
    val medicineName: String = "",
    val dosage: String = "",
    val triggerAtMs: Long = 0L,
    val delayLabel: String = "",
    val rawCommand: String = ""
)

data class VoiceSessionUiState(
    val isOpen: Boolean = false,
    val phase: VoiceModalPhase = VoiceModalPhase.IDLE,
    val addKind: VoiceAddKind = VoiceAddKind.NONE,
    val missingFieldPrompt: String = "",
    val heardText: String = "",
    val replyText: String = "",
    val errorText: String = "",
    val invalidAttempts: Int = 0,
    val medicineDraft: AddMedicineVoiceDraft = AddMedicineVoiceDraft(),
    val patientDraft: VoicePatientDraft = VoicePatientDraft(),
    val guardianDraft: VoiceGuardianDraft = VoiceGuardianDraft(),
    val timedReminderDraft: VoiceTimedReminderDraft = VoiceTimedReminderDraft(),
    val nlpEngineLabel: String = "",
    val nlpRedactedCount: Int = 0,
    val nlpErrorDetail: String? = null
)

data class SecurityAuditEntry(
    val id: String,
    val timestampMs: Long,
    val category: String,
    val message: String,
    val severity: String = "INFO"
)

data class VoiceActionLog(
    val id: String,
    val patientId: String,
    val assistantName: String,
    val heardText: String,
    val intent: AssistantIntent,
    val replyText: String,
    val outcomeSummary: String,
    val timestamp: Long
)

data class SilenceEvaluation(
    val isViolated: Boolean,
    val elapsedMs: Long,
    val hoursRemaining: Double,
    val percentRemaining: Int,
    val lastCheckInTime: Long
)

data class AdherenceDayMetric(
    val dateKey: String,
    val dayLabel: String,
    val confirmed: Int,
    val missed: Int,
    val total: Int,
    val adherenceRate: Int
)

data class RefillEstimate(
    val stock: Int,
    val isLowStock: Boolean,
    val dailyDoses: Int,
    val daysRemaining: Int,
    val formattedDueDate: String,
    val isUrgentRefill: Boolean
)
