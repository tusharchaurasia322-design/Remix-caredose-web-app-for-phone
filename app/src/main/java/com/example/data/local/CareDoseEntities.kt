package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AlertChannel
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.AssistantIntent
import com.example.data.model.ConnectionType
import com.example.data.model.DoseAlertStatus
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianProfile
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PairingLink
import com.example.data.model.PairingStatus
import com.example.data.model.PatientProfile
import com.example.data.model.TimedReminder
import com.example.data.model.TimedReminderStatus
import com.example.data.model.UserRole
import com.example.data.model.VoiceActionLog

@Entity(tableName = "patients")
data class PatientEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = PatientProfile(
        id = id,
        name = name,
        dob = dob,
        phone = phone,
        preferredLanguage = preferredLanguage,
        highContrast = highContrast,
        largeFont = largeFont,
        screenReaderVoice = screenReaderVoice,
        vibrationAlert = vibrationAlert,
        lastQualifyingCheckIn = lastQualifyingCheckIn,
        createdAt = createdAt,
        isDemo = isDemo,
        condition = condition,
        disabilities = disabilities,
        disabilityOther = disabilityOther,
        age = age
    )
}

fun PatientProfile.toEntity() = PatientEntity(
    id = id,
    name = name,
    dob = dob,
    phone = phone,
    preferredLanguage = preferredLanguage,
    highContrast = highContrast,
    largeFont = largeFont,
    screenReaderVoice = screenReaderVoice,
    vibrationAlert = vibrationAlert,
    lastQualifyingCheckIn = lastQualifyingCheckIn,
    createdAt = createdAt,
    isDemo = isDemo,
    condition = condition,
    disabilities = disabilities,
    disabilityOther = disabilityOther,
    age = age
)

@Entity(tableName = "my_profile")
data class MyProfileEntity(
    @PrimaryKey val id: String = "my_profile_primary",
    val profileId: String,
    val role: String,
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
) {
    fun toDomain() = MyProfile(
        id = id,
        profileId = profileId,
        role = runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.PATIENT),
        name = name,
        age = age,
        dob = dob,
        phone = phone,
        relationship = relationship,
        condition = condition,
        disabilities = disabilities,
        disabilityOther = disabilityOther,
        preferredLanguage = preferredLanguage,
        updatedAt = updatedAt
    )
}

fun MyProfile.toEntity() = MyProfileEntity(
    id = id,
    profileId = profileId,
    role = role.name,
    name = name,
    age = age,
    dob = dob,
    phone = phone,
    relationship = relationship,
    condition = condition,
    disabilities = disabilities,
    disabilityOther = disabilityOther,
    preferredLanguage = preferredLanguage,
    updatedAt = updatedAt
)

@Entity(tableName = "guardians")
data class GuardianEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String? = null,
    val relationship: String = "Caregiver",
    val pairingPublicKey: String,
    val sharedSecret: String? = null,
    val connectionType: ConnectionType = ConnectionType.BLUETOOTH,
    val pairingStatus: PairingStatus = PairingStatus.PAIRED,
    val pairedAt: Long? = null
) {
    fun toDomain() = GuardianProfile(
        id = id,
        name = name,
        phone = phone,
        relationship = relationship,
        pairingPublicKey = pairingPublicKey,
        sharedSecret = sharedSecret,
        connectionType = connectionType,
        pairingStatus = pairingStatus,
        pairedAt = pairedAt
    )
}

fun GuardianProfile.toEntity() = GuardianEntity(
    id = id,
    name = name,
    phone = phone,
    relationship = relationship,
    pairingPublicKey = pairingPublicKey,
    sharedSecret = sharedSecret,
    connectionType = connectionType,
    pairingStatus = pairingStatus,
    pairedAt = pairedAt
)

@Entity(tableName = "medicines")
data class MedicineEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = Medicine(
        id = id,
        patientId = patientId,
        name = name,
        dosage = dosage,
        instructions = instructions,
        scheduledTimes = scheduledTimes,
        startDate = startDate,
        endDate = endDate,
        photoPath = photoPath,
        pillColor = pillColor,
        pillShape = pillShape,
        isActive = isActive,
        remind30MinBefore = remind30MinBefore,
        remind5MinBefore = remind5MinBefore,
        reminderMinutesBefore = reminderMinutesBefore,
        alertAfter5MinMissed = alertAfter5MinMissed,
        totalStock = totalStock,
        lowStockThreshold = lowStockThreshold,
        unitType = unitType,
        voiceNotePath = voiceNotePath
    )
}

fun Medicine.toEntity() = MedicineEntity(
    id = id,
    patientId = patientId,
    name = name,
    dosage = dosage,
    instructions = instructions,
    scheduledTimes = scheduledTimes,
    startDate = startDate,
    endDate = endDate,
    photoPath = photoPath,
    pillColor = pillColor,
    pillShape = pillShape,
    isActive = isActive,
    remind30MinBefore = remind30MinBefore,
    remind5MinBefore = remind5MinBefore,
    reminderMinutesBefore = reminderMinutesBefore,
    alertAfter5MinMissed = alertAfter5MinMissed,
    totalStock = totalStock,
    lowStockThreshold = lowStockThreshold,
    unitType = unitType,
    voiceNotePath = voiceNotePath
)

@Entity(tableName = "doses")
data class DoseEventEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = DoseEvent(
        id = id,
        medicineId = medicineId,
        patientId = patientId,
        scheduledTime = scheduledTime,
        status = status,
        confirmedAt = confirmedAt,
        alertStatus = alertStatus,
        acknowledgedByGuardianId = acknowledgedByGuardianId,
        acknowledgedAt = acknowledgedAt,
        deliveryAttemptCount = deliveryAttemptCount,
        lastAttemptLog = lastAttemptLog
    )
}

fun DoseEvent.toEntity() = DoseEventEntity(
    id = id,
    medicineId = medicineId,
    patientId = patientId,
    scheduledTime = scheduledTime,
    status = status,
    confirmedAt = confirmedAt,
    alertStatus = alertStatus,
    acknowledgedByGuardianId = acknowledgedByGuardianId,
    acknowledgedAt = acknowledgedAt,
    deliveryAttemptCount = deliveryAttemptCount,
    lastAttemptLog = lastAttemptLog
)

@Entity(tableName = "alerts")
data class AlertLogEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = AlertLogItem(
        id = id,
        doseEventId = doseEventId,
        patientId = patientId,
        type = type,
        timestamp = timestamp,
        status = status,
        channelUsed = channelUsed,
        details = details,
        isDemo = isDemo,
        archivedAt = archivedAt,
        archivedReason = archivedReason
    )
}

fun AlertLogItem.toEntity() = AlertLogEntity(
    id = id,
    doseEventId = doseEventId,
    patientId = patientId,
    type = type,
    timestamp = timestamp,
    status = status,
    channelUsed = channelUsed,
    details = details,
    isDemo = isDemo,
    archivedAt = archivedAt,
    archivedReason = archivedReason
)

@Entity(tableName = "pairings")
data class PairingEntity(
    @PrimaryKey val pairingId: String,
    val peerRole: String,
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
) {
    fun toDomain() = PairingLink(
        pairingId = pairingId,
        peerRole = runCatching { UserRole.valueOf(peerRole) }.getOrDefault(UserRole.GUARDIAN),
        peerName = peerName,
        peerPhone = peerPhone,
        peerRelationship = peerRelationship,
        peerProfileId = peerProfileId,
        peerUid = peerUid,
        peerPublicKey = peerPublicKey,
        sharedSecretBase64 = sharedSecretBase64,
        status = status,
        linkedPatientId = linkedPatientId,
        sasCode = sasCode,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun PairingLink.toEntity() = PairingEntity(
    pairingId = pairingId,
    peerRole = peerRole.name,
    peerName = peerName,
    peerPhone = peerPhone,
    peerRelationship = peerRelationship,
    peerProfileId = peerProfileId,
    peerUid = peerUid,
    peerPublicKey = peerPublicKey,
    sharedSecretBase64 = sharedSecretBase64,
    status = status,
    linkedPatientId = linkedPatientId,
    sasCode = sasCode,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(tableName = "voice_actions")
data class VoiceActionEntity(
    @PrimaryKey val id: String,
    val patientId: String,
    val assistantName: String,
    val heardText: String,
    val intent: String,
    val replyText: String,
    val outcomeSummary: String,
    val timestamp: Long
) {
    fun toDomain() = VoiceActionLog(
        id = id,
        patientId = patientId,
        assistantName = assistantName,
        heardText = heardText,
        intent = runCatching { AssistantIntent.valueOf(intent) }.getOrDefault(AssistantIntent.UNCLEAR),
        replyText = replyText,
        outcomeSummary = outcomeSummary,
        timestamp = timestamp
    )
}

fun VoiceActionLog.toEntity() = VoiceActionEntity(
    id = id,
    patientId = patientId,
    assistantName = assistantName,
    heardText = heardText,
    intent = intent.name,
    replyText = replyText,
    outcomeSummary = outcomeSummary,
    timestamp = timestamp
)

@Entity(tableName = "timed_reminders")
data class TimedReminderEntity(
    @PrimaryKey val id: String,
    val patientId: String,
    val medicineId: String? = null,
    val medicineName: String,
    val dosage: String = "",
    val triggerAtMs: Long,
    val originalPhrase: String = "",
    val voiceNotePath: String? = null,
    val status: String = TimedReminderStatus.PENDING.name,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain() = TimedReminder(
        id = id,
        patientId = patientId,
        medicineId = medicineId,
        medicineName = medicineName,
        dosage = dosage,
        triggerAtMs = triggerAtMs,
        originalPhrase = originalPhrase,
        voiceNotePath = voiceNotePath,
        status = runCatching { TimedReminderStatus.valueOf(status) }.getOrDefault(TimedReminderStatus.PENDING),
        createdAt = createdAt
    )
}

fun TimedReminder.toEntity() = TimedReminderEntity(
    id = id,
    patientId = patientId,
    medicineId = medicineId,
    medicineName = medicineName,
    dosage = dosage,
    triggerAtMs = triggerAtMs,
    originalPhrase = originalPhrase,
    voiceNotePath = voiceNotePath,
    status = status.name,
    createdAt = createdAt
)
