package com.example

import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.Medicine
import com.example.data.model.PatientProfile
import com.example.data.model.SupportedLanguage
import com.example.services.AlertLifecycle
import com.example.services.AlertManager
import com.example.services.CryptoEngine
import com.example.services.EarlyReminderScheduler
import com.example.services.EscalationWatchdog
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.RefillCalculator
import com.example.services.RelayPayloadCodec
import com.example.services.SoundAndSpeechEngine
import com.example.services.TKey
import com.example.services.VoiceCommandManager
import com.example.data.model.AssistantIntent
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianActionType
import com.example.services.CaregiverAssistantEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.example.data.local.toEntity
import com.example.data.model.AccessibilitySettings
import com.example.data.model.FontSizeOption
import com.example.data.model.MyProfile
import com.example.data.model.QrSharePreferences
import com.example.data.model.UserRole
import com.example.services.DisabilityCatalog
import com.example.services.DoseReminderType
import com.example.services.LocalSecureVault
import com.example.services.ProfileQrCodec
import com.example.services.SecuritySanitizer
import com.example.ui.components.PillColorCatalog
import com.example.ui.theme.HighContrastBlack
import com.example.ui.theme.HighContrastCyan
import com.example.ui.theme.HighContrastGreen
import com.example.ui.theme.HighContrastWhite
import com.example.ui.theme.careDoseTypography
import java.io.File

class CareDoseUnitTest {

    @Test
    fun voiceConfirmationPhraseMatchingWorks() {
        assertTrue(VoiceCommandManager.matchConfirmationPhrase("CareDose, I took my medicine").matched)
        assertTrue(VoiceCommandManager.matchConfirmationPhrase("केयरडोज़ मैंने दवाई ले ली").matched)
        assertFalse(VoiceCommandManager.matchConfirmationPhrase("Hello world").matched)
    }

    @Test
    fun alertLifecycleFiltersArchivedAndOrphanAlerts() {
        val now = 1_700_000_000_000L
        val livePatient = PatientProfile(
            id = "p1",
            name = "Maria Silva",
            lastQualifyingCheckIn = now,
            createdAt = now
        )
        val alerts = listOf(
            AlertLogItem(id = "a1", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.QUEUED, details = "Live"),
            AlertLogItem(id = "a2", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.ACKNOWLEDGED, details = "Ack"),
            AlertLogItem(id = "a3", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.QUEUED, details = "Archived", archivedAt = now),
            AlertLogItem(id = "a4", patientId = "deleted_p", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.DELIVERED, details = "Orphan")
        )
        val active = AlertLifecycle.getActiveAlerts(alerts, listOf(livePatient))
        assertEquals(1, active.size)
        assertEquals("a1", active.first().id)
    }

    @Test
    fun refillCalculatorForecastsUrgentAndSupplyDays() {
        val med = Medicine(
            id = "m1",
            patientId = "p1",
            name = "Lisinopril",
            dosage = "10mg",
            scheduledTimes = listOf("08:00", "20:00"),
            totalStock = 5,
            lowStockThreshold = 5
        )
        val estimate = RefillCalculator.estimateRefill(med)
        assertEquals(2, estimate.dailyDoses)
        assertEquals(2, estimate.daysRemaining)
        assertTrue(estimate.isLowStock)
        assertTrue(estimate.isUrgentRefill)
    }

    @Test
    fun i18nFallsBackSafelyForPartialLanguages() {
        val text = I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.GU)
        assertTrue(text.isNotBlank())
        assertEquals("YES", I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.EN))
        assertEquals("हाँ", I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.HI))
        assertEquals("Profile", I18nService.t(TKey.PROFILE, SupportedLanguage.EN))
        assertEquals("Settings", I18nService.t(TKey.SETTINGS, SupportedLanguage.EN))
        assertEquals("Patients", I18nService.t(TKey.PATIENTS_TAB, SupportedLanguage.EN))
        assertTrue(I18nService.t(TKey.PROFILE, SupportedLanguage.HI).isNotBlank())
        assertTrue(I18nService.t(TKey.SETTINGS, SupportedLanguage.HI).isNotBlank())
    }

    @Test
    fun silenceWatchdogTriggersOnlyAt48Hours() {
        val now = 2_000_000_000_000L
        val safeEval = EscalationWatchdog.evaluateSilence(now - 10L * 3600_000L, now)
        assertFalse(safeEval.isViolated)

        val violatedEval = EscalationWatchdog.evaluateSilence(now - 49L * 3600_000L, now)
        assertTrue(violatedEval.isViolated)
    }

    @Test
    fun cleanTextForSpeechStripsMarkdownAndEmojis() {
        val cleaned = SoundAndSpeechEngine.cleanTextForSpeech("**Take** _Lisinopril_ — 10mg 💊")
        assertEquals("Take Lisinopril , 10mg", cleaned)
    }

    @Test
    fun ecdhAesGcmRoundtripAndSasCode() {
        val selfTest = com.example.services.CryptoEngine.runSelfTest("CareDose:TEST_ALERT")
        assertTrue(selfTest.passed)
        assertEquals("CareDose:TEST_ALERT", selfTest.decryptedText)
        assertEquals(6, selfTest.sasCode.length)
        assertTrue(selfTest.sasCode.all { it.isDigit() })
    }

    @Test
    fun highContrastTypographyEnhancesReadability() {
        val standard = careDoseTypography(FontSizeOption.NORMAL, highContrast = false)
        val highContrast = careDoseTypography(FontSizeOption.NORMAL, highContrast = true)

        assertTrue(highContrast.bodyMedium.fontSize.value > standard.bodyMedium.fontSize.value)
        assertTrue(highContrast.bodyMedium.letterSpacing.value > standard.bodyMedium.letterSpacing.value)
        assertEquals(FontWeight.Normal, standard.bodyMedium.fontWeight)
        assertEquals(FontWeight.Medium, highContrast.bodyMedium.fontWeight)
        assertEquals(FontWeight.Bold, standard.titleMedium.fontWeight)
        assertEquals(FontWeight.ExtraBold, highContrast.titleMedium.fontWeight)

        assertEquals(Color(0xFF000000), HighContrastBlack)
        assertEquals(Color(0xFFFFFFFF), HighContrastWhite)
        assertEquals(Color(0xFF22D3EE), HighContrastCyan)
        assertEquals(Color(0xFF86EFAC), HighContrastGreen)
    }

    @Test
    fun profileQrEncodeDecodeRoundtripRespectsPrivacyTogglesAndExcludesPhotos() {
        val profile = MyProfile(
            profileId = "11111111-2222-3333-4444-555555555555",
            role = UserRole.PATIENT,
            name = "Asha Devi",
            age = 68,
            phone = "+91 9876543210",
            condition = "Diabetes, High blood pressure",
            disabilities = listOf("Blindness / Low vision", DisabilityCatalog.OTHER_OPTION),
            disabilityOther = "Mild tremor"
        )
        val patient = PatientProfile(
            id = "p1",
            name = "Asha Devi",
            lastQualifyingCheckIn = 1_700_000_000_000L,
            createdAt = 1_700_000_000_000L,
            age = 68
        )
        val meds = listOf(
            Medicine(
                id = "m1",
                patientId = "p1",
                name = "Metformin",
                dosage = "500mg",
                pillColor = "White",
                scheduledTimes = listOf("08:00", "20:00"),
                instructions = "After food",
                photoPath = "file:///data/user/0/com.example/files/secret_photo.jpg"
            )
        )

        val fullPayload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = patient,
            medicines = meds,
            sharePrefs = QrSharePreferences(),
            publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
            sasCode = "482910"
        )
        assertTrue(fullPayload.url.startsWith("https://caredose.ai.studio/#/join?d="))
        assertFalse(fullPayload.url.contains("secret_photo.jpg"))
        assertFalse(fullPayload.medicinesDropped)

        val decoded = ProfileQrCodec.decodeJoinUrl(fullPayload.url)!!
        assertEquals(1, decoded.version)
        assertEquals(UserRole.PATIENT, decoded.role)
        assertEquals("11111111-2222-3333-4444-555555555555", decoded.profileId)
        assertEquals("Asha Devi", decoded.name)
        assertEquals(68, decoded.age)
        assertEquals("+91 9876543210", decoded.phone)
        assertEquals("Diabetes, High blood pressure", decoded.condition)
        assertEquals(listOf("Blindness / Low vision", DisabilityCatalog.OTHER_OPTION), decoded.disabilities)
        assertEquals("Mild tremor", decoded.disabilityOther)
        assertEquals(1, decoded.medicines.size)
        assertEquals("Metformin", decoded.medicines.first().name)
        assertEquals("482910", decoded.sasCode)

        val restrictedPayload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = patient,
            medicines = meds,
            sharePrefs = QrSharePreferences(
                includeName = true,
                includeAge = true,
                includePhone = false,
                includeCondition = false,
                includeDisability = false,
                includeMedicines = false
            ),
            publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
            sasCode = "482910"
        )
        val restrictedDecoded = ProfileQrCodec.decodeJoinUrl(restrictedPayload.url)!!
        assertEquals("Asha Devi", restrictedDecoded.name)
        assertEquals(68, restrictedDecoded.age)
        assertEquals(null, restrictedDecoded.phone)
        assertEquals(null, restrictedDecoded.condition)
        assertTrue(restrictedDecoded.disabilities.isEmpty())
        assertTrue(restrictedDecoded.medicines.isEmpty())
    }

    @Test
    fun profileQrAutoCompressesAndDropsMedicinesWhenExceedingSizeLimit() {
        val profile = MyProfile(
            profileId = "uuid-compress-test",
            role = UserRole.PATIENT,
            name = "Ramesh Kumar",
            age = 72,
            condition = "Heart disease"
        )
        val manyMeds = (1..25).map { idx ->
            Medicine(
                id = "m_$idx",
                patientId = "p1",
                name = "LongMedicationNameNumber$idx",
                dosage = "250mg twice daily",
                scheduledTimes = listOf("08:00", "14:00", "20:00"),
                pillColor = "Blue",
                instructions = "Take carefully with a full glass of water after meal #$idx"
            )
        }

        // First force gzip compression (z_ prefix) while still fitting inside maxQrLength
        val compressedPayload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = null,
            medicines = manyMeds.take(6),
            sharePrefs = QrSharePreferences(),
            publicKeyBase64 = "PK123456",
            sasCode = "123456",
            maxQrLength = 650
        )
        assertTrue(compressedPayload.wasCompressed)
        assertFalse(compressedPayload.medicinesDropped)
        assertTrue(compressedPayload.url.contains("?d=z_"))
        val decodedCompressed = ProfileQrCodec.decodeJoinUrl(compressedPayload.url)!!
        assertEquals(6, decodedCompressed.medicines.size)
        assertEquals("Ramesh Kumar", decodedCompressed.name)

        // Now enforce a strict maxQrLength so medicines must be dropped gracefully
        val droppedPayload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = null,
            medicines = manyMeds,
            sharePrefs = QrSharePreferences(),
            publicKeyBase64 = "PK123456",
            sasCode = "123456",
            maxQrLength = 350
        )
        assertTrue(droppedPayload.medicinesDropped)
        val decodedDropped = ProfileQrCodec.decodeJoinUrl(droppedPayload.url)!!
        assertEquals("Ramesh Kumar", decodedDropped.name)
        assertTrue(decodedDropped.medicines.isEmpty())
    }

    @Test
    fun guardianQrIncludesRelationshipAndOmitsMedicines() {
        val guardianProfile = MyProfile(
            profileId = "guardian-uuid-99",
            role = UserRole.GUARDIAN,
            name = "Meera Nair",
            age = 41,
            relationship = "Daughter"
        )
        val meds = listOf(Medicine(id = "m1", patientId = "p1", name = "Aspirin", dosage = "75mg"))
        val payload = ProfileQrCodec.encodeProfileQr(
            profile = guardianProfile,
            linkedPatient = null,
            medicines = meds,
            sharePrefs = QrSharePreferences(includeMedicines = true),
            publicKeyBase64 = "GUARDIAN_PK",
            sasCode = "654321"
        )
        val decoded = ProfileQrCodec.decodeJoinUrl(payload.url)!!
        assertEquals(UserRole.GUARDIAN, decoded.role)
        assertEquals("Daughter", decoded.relationship)
        assertTrue(decoded.medicines.isEmpty())
    }

    @Test
    fun disabilitySelectionAndAccessibilitySuggestionsWorkCorrectly() {
        val afterBlindness = DisabilityCatalog.toggleDisabilitySelection(emptyList(), "Blindness / Low vision")
        assertEquals(listOf("Blindness / Low vision"), afterBlindness)

        val afterNone = DisabilityCatalog.toggleDisabilitySelection(afterBlindness, DisabilityCatalog.NONE_OPTION)
        assertEquals(listOf(DisabilityCatalog.NONE_OPTION), afterNone)

        val afterDeaf = DisabilityCatalog.toggleDisabilitySelection(afterNone, "Deaf / Hard of hearing")
        assertEquals(listOf("Deaf / Hard of hearing"), afterDeaf)

        val base = AccessibilitySettings()
        val visionSuggested = DisabilityCatalog.suggestAccessibility(base, listOf("Blindness / Low vision"))
        assertTrue(visionSuggested.ttsEnabled)
        assertEquals(FontSizeOption.EXTRA_LARGE, visionSuggested.fontSize)
        assertTrue(visionSuggested.largeButtonMode)

        val hearingSuggested = DisabilityCatalog.suggestAccessibility(base, listOf("Deaf / Hard of hearing"))
        assertTrue(hearingSuggested.visualFlashingAlert)
        assertTrue(hearingSuggested.vibrationEnabled)

        val motorSuggested = DisabilityCatalog.suggestAccessibility(
            base,
            listOf("Locomotor disability (limited movement / walking)")
        )
        assertTrue(motorSuggested.largeButtonMode)
        assertTrue(motorSuggested.confirmationSafeguard)

        val noneSuggested = DisabilityCatalog.suggestAccessibility(base, listOf(DisabilityCatalog.NONE_OPTION))
        assertEquals(base, noneSuggested)
    }

    @Test
    fun commutativeSasCodeMatchesAcrossPatientAndGuardianAndEncryptsRelayPackets() {
        val patientKp = CryptoEngine.generateKeyPair()
        val guardianKp = CryptoEngine.generateKeyPair()
        val patientPub = CryptoEngine.exportPublicKeyBase64(patientKp.public)
        val patientPriv = CryptoEngine.exportPrivateKeyBase64(patientKp.private)
        val guardianPub = CryptoEngine.exportPublicKeyBase64(guardianKp.public)
        val guardianPriv = CryptoEngine.exportPrivateKeyBase64(guardianKp.private)

        // SAS verification code MUST match on both devices regardless of key argument order
        val patientSideSas = CryptoEngine.get6DigitVerificationCode(patientPub, guardianPub)
        val guardianSideSas = CryptoEngine.get6DigitVerificationCode(guardianPub, patientPub)
        assertEquals(6, patientSideSas.length)
        assertTrue(patientSideSas.all { it.isDigit() })
        assertEquals(patientSideSas, guardianSideSas)

        // Shared secret derivation & export/import roundtrip
        val secretPatientB64 = CryptoEngine.deriveSharedSecretBase64(patientPriv, guardianPub)
        val secretGuardianB64 = CryptoEngine.deriveSharedSecretBase64(guardianPriv, patientPub)
        assertEquals(secretPatientB64, secretGuardianB64)

        val patientKey = CryptoEngine.importSecretKey(secretPatientB64)
        val guardianKey = CryptoEngine.importSecretKey(secretGuardianB64)

        // Pair metadata roundtrip
        val metaJson = RelayPayloadCodec.encodePairMeta(
            RelayPayloadCodec.EncryptedPairMeta(
                guardianName = "Elena Silva",
                guardianPhone = "+15550193340",
                guardianRelationship = "Daughter",
                guardianProfileId = "g-profile-1"
            )
        )
        val metaEncrypted = CryptoEngine.encryptPayload(guardianKey, metaJson)
        assertFalse(metaEncrypted.cipherBase64.contains("Elena"))
        val decryptedMeta = RelayPayloadCodec.decodePairMeta(
            CryptoEngine.decryptPayload(patientKey, metaEncrypted.ivBase64, metaEncrypted.cipherBase64)
        )!!
        assertEquals("Elena Silva", decryptedMeta.guardianName)
        assertEquals("Daughter", decryptedMeta.guardianRelationship)

        // Alert -> Receipt -> Ack E2EE roundtrips
        val alertJson = RelayPayloadCodec.encodeAlertPacket(
            RelayPayloadCodec.DecryptedRelayEnvelope.AlertPacket(
                alertId = "MISSED_DOSE_dose_42",
                patientId = "patient_asha",
                patientName = "Asha Devi",
                patientPhone = "+919876543210",
                medicineName = "Metformin",
                dosage = "500mg",
                scheduledTimeText = "08:00 AM",
                alertType = AlertType.MISSED_DOSE,
                doseEventId = "dose_42",
                details = "Asha Devi missed 08:00 AM Metformin (500mg).",
                timestamp = 1_700_000_000_000L
            )
        )
        val alertEncrypted = CryptoEngine.encryptPayload(patientKey, alertJson)
        assertFalse(alertEncrypted.cipherBase64.contains("Metformin"))
        val decodedAlert = RelayPayloadCodec.decodeEnvelope(
            CryptoEngine.decryptPayload(guardianKey, alertEncrypted.ivBase64, alertEncrypted.cipherBase64)
        ) as RelayPayloadCodec.DecryptedRelayEnvelope.AlertPacket
        assertEquals("MISSED_DOSE_dose_42", decodedAlert.alertId)
        assertEquals("Asha Devi", decodedAlert.patientName)
        assertEquals("Metformin", decodedAlert.medicineName)

        val receiptJson = RelayPayloadCodec.encodeReceiptPacket(
            RelayPayloadCodec.DecryptedRelayEnvelope.ReceiptPacket(
                alertId = decodedAlert.alertId,
                receivedAt = 1_700_000_005_000L,
                guardianName = "Elena Silva"
            )
        )
        val rcptEncrypted = CryptoEngine.encryptPayload(guardianKey, receiptJson)
        val decodedReceipt = RelayPayloadCodec.decodeEnvelope(
            CryptoEngine.decryptPayload(patientKey, rcptEncrypted.ivBase64, rcptEncrypted.cipherBase64)
        ) as RelayPayloadCodec.DecryptedRelayEnvelope.ReceiptPacket
        assertEquals("MISSED_DOSE_dose_42", decodedReceipt.alertId)

        val ackJson = RelayPayloadCodec.encodeAckPacket(
            RelayPayloadCodec.DecryptedRelayEnvelope.AckPacket(
                alertId = decodedAlert.alertId,
                doseEventId = "dose_42",
                action = GuardianActionType.CONFIRMED_TAKEN,
                guardianId = "g_uid_1",
                guardianName = "Elena Silva",
                ackAt = 1_700_000_010_000L
            )
        )
        val ackEncrypted = CryptoEngine.encryptPayload(guardianKey, ackJson)
        val decodedAck = RelayPayloadCodec.decodeEnvelope(
            CryptoEngine.decryptPayload(patientKey, ackEncrypted.ivBase64, ackEncrypted.cipherBase64)
        ) as RelayPayloadCodec.DecryptedRelayEnvelope.AckPacket
        assertEquals(GuardianActionType.CONFIRMED_TAKEN, decodedAck.action)
    }

    @Test
    fun strictQrValidationRejectsNonCareDoseQrsAndPreservesOwnerUid() {
        assertFalse(ProfileQrCodec.isCareDoseJoinLink("https://google.com"))
        assertFalse(ProfileQrCodec.isCareDoseJoinLink("WIFI:T:WPA;S:Home;P:pass;;"))
        assertNull(ProfileQrCodec.decodeStrictJoinLink("https://example.com/hello"))
        assertNull(ProfileQrCodec.decodeJoinUrl("just-some-random-text"))

        val profile = MyProfile(
            profileId = "p-uid-check",
            role = UserRole.PATIENT,
            name = "Asha Devi"
        )
        val payload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = null,
            medicines = emptyList(),
            sharePrefs = QrSharePreferences(),
            publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
            sasCode = "112233",
            ownerFirebaseUid = "firebase_uid_patient_1"
        )
        assertTrue(ProfileQrCodec.isCareDoseJoinLink(payload.url))
        val decoded = ProfileQrCodec.decodeStrictJoinLink(payload.url)!!
        assertEquals("firebase_uid_patient_1", decoded.ownerUid)
        assertEquals("Asha Devi", decoded.name)
    }

    @Test
    fun deterministicAlertIdsMatchSameDoseEvent() {
        val id1 = AlertManager.buildDeterministicAlertId(
            type = AlertType.MISSED_DOSE,
            patientId = "p1",
            doseEventId = "dose_morning_1"
        )
        val id2 = AlertManager.buildDeterministicAlertId(
            type = AlertType.MISSED_DOSE,
            patientId = "p1",
            doseEventId = "dose_morning_1"
        )
        assertEquals(id1, id2)
        assertEquals("MISSED_DOSE_dose_morning_1", id1)

        val deduped = AlertManager.buildDeterministicAlertId(
            type = AlertType.SILENCE_48H_ESCALATION,
            patientId = "p1",
            dedupeKey = "silence_p1_day_200"
        )
        assertEquals("silence_p1_day_200", deduped)
    }

    @Test
    fun caregiverAssistantConfirmAndDeclineEnglishHindiAndFuzzyWakeName() {
        // (a) Taken YES in English, fuzzy mis-hearing ("Zack"), and Hindi
        val p1 = CaregiverAssistantEngine.parseUtterance("Jack, I have taken my medicine", "Jack")
        assertEquals(AssistantIntent.CONFIRM_TAKEN, p1.intent)

        val pFuzzy = CaregiverAssistantEngine.parseUtterance("Zack I took my medicine", "Jack")
        assertEquals(AssistantIntent.CONFIRM_TAKEN, pFuzzy.intent)

        val pHindi = CaregiverAssistantEngine.parseUtterance("जैक, मैंने दवाई ले ली", "Jack")
        assertEquals(AssistantIntent.CONFIRM_TAKEN, pHindi.intent)

        val med = Medicine(id = "m1", patientId = "p1", name = "Lisinopril", dosage = "10mg", instructions = "After breakfast", totalStock = 20)
        val yesReply = CaregiverAssistantEngine.buildConfirmedYesReply("Jack", med, SupportedLanguage.EN, remainingCount = 19)
        assertTrue(yesReply.startsWith("Jack"))
        assertTrue(yesReply.contains("Lisinopril"))
        assertTrue(yesReply.contains("19 tablets left"))

        // (b) Declined NO in English and Hindi, plus deterministic alert id dedupe check
        val n1 = CaregiverAssistantEngine.parseUtterance("Jack, I did not take my medicine yet", "Jack")
        assertEquals(AssistantIntent.DECLINE_NOT_TAKEN, n1.intent)

        val n2 = CaregiverAssistantEngine.parseUtterance("Hey Jack I have not taken it", "Jack")
        assertEquals(AssistantIntent.DECLINE_NOT_TAKEN, n2.intent)

        val nHindi = CaregiverAssistantEngine.parseUtterance("जैक, मैंने दवाई नहीं ली", "Jack")
        assertEquals(AssistantIntent.DECLINE_NOT_TAKEN, nHindi.intent)

        val noReply = CaregiverAssistantEngine.buildDeclinedNoReply("Jack", med, SupportedLanguage.EN)
        assertTrue(noReply.startsWith("Jack"))

        val declinedAlertId1 = AlertManager.buildDeterministicAlertId(AlertType.DOSE_DECLINED, "p1", "dose_1")
        val declinedAlertId2 = AlertManager.buildDeterministicAlertId(AlertType.DOSE_DECLINED, "p1", "dose_1")
        assertEquals(declinedAlertId1, declinedAlertId2)
    }

    @Test
    fun earlyReminderFiresOnceAtChosenLeadTime() {
        val scheduledAt = 1_700_000_000_000L
        val med = Medicine(
            id = "m_early",
            patientId = "p1",
            name = "Metformin",
            dosage = "500mg",
            reminderMinutesBefore = 15
        )
        val dose = DoseEvent(
            id = "d_early_1",
            medicineId = med.id,
            patientId = "p1",
            scheduledTime = scheduledAt,
            status = DoseStatus.PENDING
        )
        val fired = mutableSetOf<String>()

        assertFalse(
            EarlyReminderScheduler.shouldFireEarlyReminder(
                dose = dose,
                med = med,
                nowMs = scheduledAt - 20L * 60_000L,
                firedEarlyIds = fired
            )
        )
        assertTrue(
            EarlyReminderScheduler.shouldFireEarlyReminder(
                dose = dose,
                med = med,
                nowMs = scheduledAt - 15L * 60_000L,
                firedEarlyIds = fired
            )
        )
        assertFalse(
            EarlyReminderScheduler.shouldFireEarlyReminder(
                dose = dose,
                med = med,
                nowMs = scheduledAt - 10L * 60_000L,
                firedEarlyIds = fired
            )
        )
    }

    @Test
    fun caregiverAssistantQueriesNextMissedAndSafeCheckIn() {
        val now = 1_700_000_000_000L
        val med1 = Medicine(id = "m1", patientId = "p1", name = "Lisinopril", dosage = "10mg", instructions = "With water")
        val med2 = Medicine(id = "m2", patientId = "p1", name = "Metformin", dosage = "500mg", instructions = "After lunch")
        val missedDose = DoseEvent(
            id = "d_missed",
            medicineId = "m1",
            patientId = "p1",
            scheduledTime = now - 3600_000L,
            status = DoseStatus.MISSED
        )
        val nextDose = DoseEvent(
            id = "d_next",
            medicineId = "m2",
            patientId = "p1",
            scheduledTime = now + 3600_000L,
            status = DoseStatus.PENDING
        )

        // (c) Next medicine & Missed today queries
        assertEquals(
            AssistantIntent.QUERY_NEXT_MEDICINE,
            CaregiverAssistantEngine.parseUtterance("Jack, what is my next medicine?", "Jack").intent
        )
        assertEquals(
            AssistantIntent.QUERY_NEXT_MEDICINE,
            CaregiverAssistantEngine.parseUtterance("Jack, when is my next dose?", "Jack").intent
        )
        val nextAns = CaregiverAssistantEngine.buildNextMedicineAnswer(
            assistantName = "Jack",
            todayDoses = listOf(missedDose, nextDose),
            medicines = listOf(med1, med2),
            nowMs = now,
            language = SupportedLanguage.EN
        )
        assertTrue(nextAns.startsWith("Jack"))
        assertTrue(nextAns.contains("Metformin"))
        assertTrue(nextAns.contains("After lunch"))

        assertEquals(
            AssistantIntent.QUERY_MISSED_TODAY,
            CaregiverAssistantEngine.parseUtterance("Jack, what did I miss today?", "Jack").intent
        )
        val missedAns = CaregiverAssistantEngine.buildMissedTodayAnswer(
            assistantName = "Jack",
            todayDoses = listOf(missedDose, nextDose),
            medicines = listOf(med1, med2),
            nowMs = now,
            language = SupportedLanguage.EN
        )
        assertTrue(missedAns.startsWith("Jack"))
        assertTrue(missedAns.contains("Lisinopril"))
        assertFalse(missedAns.contains("Metformin"))

        // Check-in safe command
        assertEquals(
            AssistantIntent.CHECK_IN_SAFE,
            CaregiverAssistantEngine.parseUtterance("Jack, I am okay", "Jack").intent
        )
        val safeReply = CaregiverAssistantEngine.buildSafeCheckInAnswer("Jack", SupportedLanguage.EN)
        assertTrue(safeReply.startsWith("Jack"))
    }

    @Test
    fun caregiverAssistantRenameNoiseRejectionLegacyCareDoseAndDisambiguation() {
        // (d) Rename assistant to Priya -> responds to Priya, ignores Jack
        assertEquals(
            AssistantIntent.CONFIRM_TAKEN,
            CaregiverAssistantEngine.parseUtterance("Priya, I took my medicine", "Priya").intent
        )
        assertEquals(
            AssistantIntent.CONFIRM_TAKEN,
            CaregiverAssistantEngine.parseUtterance("Preeya I have taken my medicine", "Priya").intent
        )
        assertEquals(
            AssistantIntent.IGNORED,
            CaregiverAssistantEngine.parseUtterance("Jack, I took my medicine", "Priya").intent
        )

        // (e) Wrong name or random noise or missing wake name does nothing
        assertEquals(
            AssistantIntent.IGNORED,
            CaregiverAssistantEngine.parseUtterance("Bob, I took my medicine", "Jack").intent
        )
        assertEquals(
            AssistantIntent.IGNORED,
            CaregiverAssistantEngine.parseUtterance("the weather is nice outside", "Jack").intent
        )
        assertEquals(
            AssistantIntent.IGNORED,
            CaregiverAssistantEngine.parseUtterance("I took my medicine", "Jack").intent
        )

        // (f) Legacy CareDose phrase continues to work both with & without custom name
        assertEquals(
            AssistantIntent.CONFIRM_TAKEN,
            CaregiverAssistantEngine.parseUtterance("CareDose, I took my medicine", "Jack").intent
        )
        assertEquals(
            AssistantIntent.CONFIRM_TAKEN,
            CaregiverAssistantEngine.parseUtterance("CareDose, I took my medicine", "").intent
        )

        // (g) Vague utterance after wake word asks again and never confirms a dose
        assertEquals(
            AssistantIntent.UNCLEAR,
            CaregiverAssistantEngine.parseUtterance("Jack, maybe later", "Jack").intent
        )

        // (g) Multi-dose disambiguation resolves by medicine name or ordinal or time
        val baseTime = 1_700_000_000_000L
        val medA = Medicine(id = "ma", patientId = "p1", name = "Lisinopril", dosage = "10mg")
        val medB = Medicine(id = "mb", patientId = "p1", name = "Metformin", dosage = "500mg")
        val doseA = DoseEvent(id = "da", medicineId = "ma", patientId = "p1", scheduledTime = baseTime)
        val doseB = DoseEvent(id = "db", medicineId = "mb", patientId = "p1", scheduledTime = baseTime + 5L * 3600_000L)
        val candidates = listOf(doseA to medA, doseB to medB)

        val question = CaregiverAssistantEngine.buildDisambiguationQuestion("Jack", candidates, SupportedLanguage.EN)
        assertTrue(question.contains("Which one"))
        assertTrue(question.contains("Lisinopril"))
        assertTrue(question.contains("Metformin"))

        val followUp = CaregiverAssistantEngine.parseUtterance("Metformin", "Jack", hasPendingDisambiguation = true)
        assertEquals(AssistantIntent.DISAMBIGUATION_CHOICE, followUp.intent)
        val resolvedByName = CaregiverAssistantEngine.resolveDueDoseSelection(candidates, followUp.commandText)
        assertNotNull(resolvedByName)
        assertEquals("db", resolvedByName?.first?.id)

        val resolvedFirst = CaregiverAssistantEngine.resolveDueDoseSelection(candidates, "the first one")
        assertEquals("da", resolvedFirst?.first?.id)
    }

    @Test
    fun voiceAssistantAddMedicineIntentAndGuidedValidators() {
        val addCmd = CaregiverAssistantEngine.parseUtterance("Jack, add medicine", "Jack")
        assertEquals(AssistantIntent.ADD_MEDICINE, addCmd.intent)

        val legacyAddCmd = CaregiverAssistantEngine.parseUtterance("CareDose, add a new medicine", "Jack")
        assertEquals(AssistantIntent.ADD_MEDICINE, legacyAddCmd.intent)

        val stepCmd = CaregiverAssistantEngine.parseUtterance("Aspirin", "Jack", hasPendingAddMedicine = true)
        assertEquals(AssistantIntent.ADD_MEDICINE_STEP, stepCmd.intent)

        assertEquals("Metformin", CaregiverAssistantEngine.parseSpokenMedicineName("the medicine name is metformin"))
        assertNull(CaregiverAssistantEngine.parseSpokenMedicineName("123"))

        assertEquals("18:35", CaregiverAssistantEngine.parseSpokenTimeToHHmm("6:35 PM"))
        assertEquals("08:00", CaregiverAssistantEngine.parseSpokenTimeToHHmm("8 AM"))
        assertEquals("12:00", CaregiverAssistantEngine.parseSpokenTimeToHHmm("noon"))
        assertNull(CaregiverAssistantEngine.parseSpokenTimeToHHmm("later maybe"))

        assertEquals("500mg", CaregiverAssistantEngine.parseSpokenDosage("the dosage is 500mg"))
        assertEquals("1 tablet", CaregiverAssistantEngine.parseSpokenDosage("1 tablet"))
        assertNull(CaregiverAssistantEngine.parseSpokenDosage("purple"))

        assertEquals(true, CaregiverAssistantEngine.parseSpokenYesNo("yes save it"))
        assertEquals(false, CaregiverAssistantEngine.parseSpokenYesNo("no cancel"))
        assertNull(CaregiverAssistantEngine.parseSpokenYesNo("banana"))
    }

    @Test
    fun schedulerEvaluates635EarlyOneMinDueCatchUpAnd30MinMissedGrace() {
        val cal = IndiaTime.calendar().apply {
            set(java.util.Calendar.YEAR, 2026)
            set(java.util.Calendar.MONTH, java.util.Calendar.NOVEMBER)
            set(java.util.Calendar.DAY_OF_MONTH, 28)
            set(java.util.Calendar.HOUR_OF_DAY, 18)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val sixPm = cal.timeInMillis
        val scheduled635 = EarlyReminderScheduler.computeScheduledTimeMs("18:35", sixPm, scheduleNextIfPastToday = true)
        // 18:35 is in the future relative to 18:00 -> stays today
        assertEquals(sixPm + 35L * 60_000L, scheduled635)

        // Saving a past time today ("08:00" when it's 18:00) schedules tomorrow when scheduleNextIfPastToday = true
        val pastRollover = EarlyReminderScheduler.computeScheduledTimeMs("08:00", sixPm, scheduleNextIfPastToday = true)
        assertTrue(pastRollover > sixPm)

        val med = Medicine(
            id = "m_635",
            patientId = "p1",
            name = "Metformin",
            dosage = "500mg",
            scheduledTimes = listOf("18:35"),
            reminderMinutesBefore = 5,
            alertAfter5MinMissed = true
        )
        val dose = DoseEvent(
            id = "dose_m_635_2026-11-28_18:35",
            medicineId = med.id,
            patientId = "p1",
            scheduledTime = scheduled635,
            status = DoseStatus.PENDING
        )
        val firedKeys = mutableSetOf<String>()

        // At 18:29 -> nothing fires
        assertTrue(
            EarlyReminderScheduler.evaluateDueReminders(
                dose, med, scheduled635 - 6L * 60_000L, firedKeys
            ).isEmpty()
        )
        // At 18:30 -> EARLY fires once
        assertEquals(
            listOf(com.example.services.DoseReminderType.EARLY),
            EarlyReminderScheduler.evaluateDueReminders(dose, med, scheduled635 - 5L * 60_000L, firedKeys)
        )
        // Repeated check at 18:31 -> does not repeat EARLY
        assertTrue(
            EarlyReminderScheduler.evaluateDueReminders(
                dose, med, scheduled635 - 4L * 60_000L, firedKeys
            ).isEmpty()
        )
        // At 18:34 -> ONE_MIN fires once
        assertEquals(
            listOf(com.example.services.DoseReminderType.ONE_MIN),
            EarlyReminderScheduler.evaluateDueReminders(dose, med, scheduled635 - 60_000L, firedKeys)
        )
        // At 18:35 -> DUE fires once
        assertEquals(
            listOf(com.example.services.DoseReminderType.DUE),
            EarlyReminderScheduler.evaluateDueReminders(dose, med, scheduled635, firedKeys)
        )

        // Catch-up window if app opens 12 minutes late (18:47) on a fresh firedKeys set
        val lateFired = mutableSetOf<String>()
        val caughtUp = EarlyReminderScheduler.evaluateDueReminders(
            dose, med, scheduled635 + 12L * 60_000L, lateFired
        )
        assertTrue(caughtUp.contains(com.example.services.DoseReminderType.DUE))

        // Missed grace is strictly 30 minutes (NOT 5 min)
        assertFalse(EarlyReminderScheduler.shouldMarkMissedAfterGrace(dose, med, scheduled635 + 5L * 60_000L))
        assertFalse(EarlyReminderScheduler.shouldMarkMissedAfterGrace(dose, med, scheduled635 + 29L * 60_000L))
        assertTrue(EarlyReminderScheduler.shouldMarkMissedAfterGrace(dose, med, scheduled635 + 30L * 60_000L))
    }

    @Test
    fun pushToTalkAndNBestVoiceParsingWorks() {
        // Common STT mishearing of CareDose
        val sttVariant = CaregiverAssistantEngine.parseUtterance("care does I took my medicine", "Jack")
        assertEquals(AssistantIntent.CONFIRM_TAKEN, sttVariant.intent)

        // Short confirmation with wake word
        val shortConfirm = CaregiverAssistantEngine.parseUtterance("Jack, yes", "Jack")
        assertEquals(AssistantIntent.CONFIRM_TAKEN, shortConfirm.intent)

        // Direct command when user explicitly tapped Talk (requireWakeWord = false)
        val pushToTalkTaken = CaregiverAssistantEngine.parseUtterance(
            rawText = "I took my medicine",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.CONFIRM_TAKEN, pushToTalkTaken.intent)

        val pushToTalkNext = CaregiverAssistantEngine.parseUtterance(
            rawText = "what is my next medicine",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.QUERY_NEXT_MEDICINE, pushToTalkNext.intent)

        // N-best hypotheses pick the valid CareDose match over a noisy first candidate
        val picked = CaregiverAssistantEngine.pickBestParsedUtterance(
            candidates = listOf("car doors I took something", "CareDose, I took my medicine"),
            caregiverName = "Jack",
            requireWakeWord = true
        )
        assertNotNull(picked)
        assertEquals(AssistantIntent.CONFIRM_TAKEN, picked?.second?.intent)
    }

    @Test
    fun voiceAddParsersHandleSingleShotPartialAndNeverGuess() {
        // Bare add medication -> intent matched, NO fields guessed
        val bareMedIntent = CaregiverAssistantEngine.parseUtterance(
            rawText = "add medication",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.ADD_MEDICINE, bareMedIntent.intent)
        val bareFields = CaregiverAssistantEngine.extractMedicineFieldsFromSentence("add medication")
        assertNull(bareFields.name)
        assertNull(bareFields.dosage)
        assertNull(bareFields.timeHHmm)

        // Hindi add medication bare phrase -> never guesses
        assertEquals(
            AssistantIntent.ADD_MEDICINE,
            CaregiverAssistantEngine.parseUtterance("नई दवाई जोड़ें", "Jack", requireWakeWord = false).intent
        )
        val bareHi = CaregiverAssistantEngine.extractMedicineFieldsFromSentence("नई दवाई जोड़ें")
        assertNull(bareHi.name)
        assertNull(bareHi.dosage)
        assertNull(bareHi.timeHHmm)

        // Single-shot EN medicine sentence
        val singleShot = CaregiverAssistantEngine.extractMedicineFieldsFromSentence("add Metformin 500 mg at 8 PM")
        assertEquals("Metformin", singleShot.name)
        assertEquals("500 mg", singleShot.dosage)
        assertEquals("20:00", singleShot.timeHHmm)

        // Patient & Guardian intents + extractors
        assertEquals(
            AssistantIntent.ADD_PATIENT,
            CaregiverAssistantEngine.parseUtterance("add new patient", "Jack", requireWakeWord = false).intent
        )
        assertEquals(
            AssistantIntent.ADD_PATIENT,
            CaregiverAssistantEngine.parseUtterance("नया मरीज जोड़ें", "Jack", requireWakeWord = false).intent
        )
        val patientFields = CaregiverAssistantEngine.extractPatientFieldsFromSentence(
            "add new patient Asha Devi age 68 phone 9876543210"
        )
        assertEquals("Asha Devi", patientFields.name)
        assertEquals("68", patientFields.ageText)
        assertEquals("9876543210", patientFields.phone)

        assertEquals(
            AssistantIntent.ADD_GUARDIAN,
            CaregiverAssistantEngine.parseUtterance("add guardian", "Jack", requireWakeWord = false).intent
        )
        assertEquals(
            AssistantIntent.ADD_GUARDIAN,
            CaregiverAssistantEngine.parseUtterance("अभिभावक जोड़ें", "Jack", requireWakeWord = false).intent
        )
        val guardianFields = CaregiverAssistantEngine.extractGuardianFieldsFromSentence(
            "add guardian Meera daughter 9876543210"
        )
        assertEquals("Meera", guardianFields.name)
        assertEquals("Daughter", guardianFields.relationship)
        assertEquals("9876543210", guardianFields.phone)

        // Spoken correction
        val corr = CaregiverAssistantEngine.parseFieldCorrection("change time to 9 PM")
        assertNotNull(corr)
        assertEquals("time", corr?.field)
        assertEquals("21:00", corr?.value)
    }

    @Test
    fun timedReminderParserHandlesMinutesHoursClockTimesAndHindi() {
        val nowMs = 1_700_000_000_000L

        val intent5m = CaregiverAssistantEngine.parseUtterance(
            rawText = "Remind me to take Metformin in 5 minutes",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.TIMED_REMINDER, intent5m.intent)
        val parsed5m = CaregiverAssistantEngine.parseTimedReminderCommand(
            "Remind me to take Metformin in 5 minutes",
            nowMs
        )
        assertEquals("Metformin", parsed5m.medicineName)
        assertEquals(nowMs + 5L * 60_000L, parsed5m.triggerAtMs)
        assertEquals("in 5 minutes", parsed5m.delayLabel)

        val parsed2h = CaregiverAssistantEngine.parseTimedReminderCommand(
            "Remind me to take Aspirin in 2 hours",
            nowMs
        )
        assertEquals("Aspirin", parsed2h.medicineName)
        assertEquals(nowMs + 2L * 3_600_000L, parsed2h.triggerAtMs)

        val parsedClock = CaregiverAssistantEngine.parseTimedReminderCommand(
            "Remind me to take Lisinopril 10 mg at 8:30 PM",
            nowMs
        )
        assertEquals("Lisinopril", parsedClock.medicineName)
        assertEquals("10 mg", parsedClock.dosage)
        assertTrue((parsedClock.triggerAtMs ?: 0L) > nowMs)
        assertEquals("at 8:30 PM", parsedClock.delayLabel)

        val hindiIntent = CaregiverAssistantEngine.parseUtterance(
            rawText = "5 मिनट में मेटफॉर्मिन लेने की याद दिलाना",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.TIMED_REMINDER, hindiIntent.intent)
        val parsedHi = CaregiverAssistantEngine.parseTimedReminderCommand(
            "5 मिनट में मेटफॉर्मिन लेने की याद दिलाना",
            nowMs
        )
        assertEquals(nowMs + 5L * 60_000L, parsedHi.triggerAtMs)
    }

    @Test
    fun indiaTimeSchedulingMatchesAsiaKolkataRegardlessOfDeviceTimezone() {
        val originalTz = java.util.TimeZone.getDefault()
        try {
            // Test under US Pacific and UTC JVM defaults to verify emulator timezone cannot drift IST scheduling
            listOf("America/Los_Angeles", "UTC").forEach { tzId ->
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(tzId))

                // 2026-11-29 21:10:00 IST == 2026-11-29 15:40:00 UTC
                val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                    set(2026, java.util.Calendar.NOVEMBER, 29, 15, 40, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                val nowMs = utcCal.timeInMillis
                assertEquals("2026-11-29", IndiaTime.dateKey(nowMs))
                assertEquals("9:10 PM", IndiaTime.format12Hour(nowMs))

                // 21:14 IST is still ahead today -> schedules for 2026-11-29 21:14 IST (15:44 UTC)
                assertFalse(EarlyReminderScheduler.isTimePastToday("21:14", nowMs))
                val scheduled2114 = EarlyReminderScheduler.computeScheduledTimeMs(
                    hhmm = "21:14",
                    nowMs = nowMs,
                    scheduleNextIfPastToday = true
                )
                assertEquals("2026-11-29", IndiaTime.dateKey(scheduled2114))
                assertEquals("21:14", IndiaTime.formatHHmm(scheduled2114))
                assertEquals("9:14 PM", IndiaTime.format12Hour(scheduled2114))
                assertEquals(nowMs + 4L * 60_000L, scheduled2114)

                // Day bounds match IST midnight to next IST midnight
                val (dayStart, dayEnd) = IndiaTime.dayBounds(nowMs)
                assertTrue(scheduled2114 in dayStart until dayEnd)
                assertEquals("2026-11-29", IndiaTime.dateKey(dayStart))
                assertEquals("00:00", IndiaTime.formatHHmm(dayStart))

                // 20:00 IST has already passed at 21:10 IST -> schedules for tomorrow 2026-11-30 20:00 IST
                assertTrue(EarlyReminderScheduler.isTimePastToday("20:00", nowMs))
                val scheduledTomorrow = EarlyReminderScheduler.computeScheduledTimeMs(
                    hhmm = "20:00",
                    nowMs = nowMs,
                    scheduleNextIfPastToday = true
                )
                assertEquals("2026-11-30", IndiaTime.dateKey(scheduledTomorrow))
                assertEquals("20:00", IndiaTime.formatHHmm(scheduledTomorrow))
                assertFalse(scheduledTomorrow in dayStart until dayEnd)

                // DUE fires right at 21:14 IST
                val med = Medicine(
                    id = "m_ist",
                    patientId = "p1",
                    name = "Atorvastatin",
                    dosage = "10mg",
                    scheduledTimes = listOf("21:14"),
                    reminderMinutesBefore = 0
                )
                val dose = DoseEvent(
                    id = "dose_m_ist_2026-11-29_21:14",
                    medicineId = med.id,
                    patientId = "p1",
                    scheduledTime = scheduled2114,
                    status = DoseStatus.PENDING
                )
                val fired = mutableSetOf<String>()
                val triggers = EarlyReminderScheduler.evaluateDueReminders(
                    dose = dose,
                    med = med,
                    nowMs = scheduled2114,
                    firedKeys = fired
                )
                assertTrue(com.example.services.DoseReminderType.DUE in triggers)
            }
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun voiceAddBpMedicineNaturalAndDotTimeParsingWorks() {
        // Natural spoken phrasing without exact "add medication" boilerplate
        val bpCmd = CaregiverAssistantEngine.parseUtterance(
            rawText = "add BP medicine",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.ADD_MEDICINE, bpCmd.intent)
        val bpFields = CaregiverAssistantEngine.extractMedicineFieldsFromSentence("add BP medicine")
        assertEquals("BP", bpFields.name)
        assertNull(bpFields.dosage)
        assertNull(bpFields.timeHHmm)

        // Single-shot with dot-separated time (common Indian English STT formatting)
        val dotTimeFields = CaregiverAssistantEngine.extractMedicineFieldsFromSentence(
            "add Amlodipine 5 mg at 9.14 PM"
        )
        assertEquals("Amlodipine", dotTimeFields.name)
        assertEquals("5 mg", dotTimeFields.dosage)
        assertEquals("21:14", dotTimeFields.timeHHmm)
        assertEquals("21:14", CaregiverAssistantEngine.parseSpokenTimeToHHmm("9.14 pm"))

        // Hindi add medicine command
        val hiCmd = CaregiverAssistantEngine.parseUtterance(
            rawText = "बीपी की दवाई जोड़ें",
            caregiverName = "Jack",
            requireWakeWord = false
        )
        assertEquals(AssistantIntent.ADD_MEDICINE, hiCmd.intent)
    }

    @Test
    fun endToEndPatientWizardBpMedicineToTodayRegimenReminderAndConfirmFlow() {
        // 1. Setup timestamp at 9:10 PM IST (15:40 UTC)
        val calUtc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.NOVEMBER, 29, 15, 40, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val setupNowMs = calUtc.timeInMillis
        val (todayStart, todayEnd) = IndiaTime.dayBounds(setupNowMs)
        val tomorrowEnd = todayEnd + 24L * 60L * 60L * 1000L

        // 2. Patient + BP medicine added during wizard (one slot ahead today: 21:14, one slot past: 08:00)
        val patient = PatientProfile(
            id = "patient_wizard_1",
            name = "Ramesh Sharma",
            dob = "Age 68",
            age = 68,
            condition = "High Blood Pressure",
            preferredLanguage = "en",
            lastQualifyingCheckIn = setupNowMs,
            createdAt = setupNowMs
        )
        val bpMed = Medicine(
            id = "med_bp_1",
            patientId = patient.id,
            name = "BP Medicine",
            dosage = "5 mg • 1 tablet",
            scheduledTimes = listOf("08:00", "21:14"),
            startDate = IndiaTime.dateKey(setupNowMs),
            totalStock = 20,
            lowStockThreshold = 5,
            reminderMinutesBefore = 2,
            alertAfter5MinMissed = true
        )

        val generatedDoses = bpMed.scheduledTimes.map { hhmm ->
            val schedMs = EarlyReminderScheduler.computeScheduledTimeMs(
                hhmm = hhmm,
                nowMs = setupNowMs,
                scheduleNextIfPastToday = true
            )
            DoseEvent(
                id = "dose_${bpMed.id}_${IndiaTime.dateKey(schedMs)}_$hhmm",
                medicineId = bpMed.id,
                patientId = patient.id,
                scheduledTime = schedMs,
                status = DoseStatus.PENDING
            )
        }

        val todayRegimen = generatedDoses.filter { it.scheduledTime in todayStart until todayEnd }
        val tomorrowRegimen = generatedDoses.filter { it.scheduledTime in todayEnd until tomorrowEnd }

        // 21:14 IST appears in Today's Regimen; past 08:00 IST rolls cleanly to tomorrow
        assertEquals(1, todayRegimen.size)
        assertEquals("21:14", IndiaTime.formatHHmm(todayRegimen.first().scheduledTime))
        assertEquals(1, tomorrowRegimen.size)
        assertEquals("08:00", IndiaTime.formatHHmm(tomorrowRegimen.first().scheduledTime))

        // 3. Before 9:12 PM IST (2m early lead) -> nothing fires yet
        val firedKeys = mutableSetOf<String>()
        val dueDose = todayRegimen.first()
        assertTrue(
            EarlyReminderScheduler.evaluateDueReminders(
                dose = dueDose,
                med = bpMed,
                nowMs = setupNowMs + 60_000L, // 21:11 IST
                firedKeys = firedKeys
            ).isEmpty()
        )

        // 4. At 9:12 PM IST -> EARLY fires once
        assertEquals(
            listOf(com.example.services.DoseReminderType.EARLY),
            EarlyReminderScheduler.evaluateDueReminders(
                dose = dueDose,
                med = bpMed,
                nowMs = setupNowMs + 2L * 60_000L, // 21:12 IST
                firedKeys = firedKeys
            )
        )

        // 5. At 9:14 PM IST -> DUE reminder triggers (in-app pop-up / alarm)
        val atDueTriggers = EarlyReminderScheduler.evaluateDueReminders(
            dose = dueDose,
            med = bpMed,
            nowMs = setupNowMs + 4L * 60_000L, // 21:14 IST
            firedKeys = firedKeys
        )
        assertTrue(com.example.services.DoseReminderType.DUE in atDueTriggers)

        // 6. User taps YES -> dose confirmed, stock decrements from 20 to 19, refill estimate updates
        val confirmedDose = dueDose.copy(
            status = DoseStatus.CONFIRMED_YES,
            confirmedAt = setupNowMs + 4L * 60_000L
        )
        val decrementedMed = bpMed.copy(totalStock = bpMed.totalStock - 1)
        assertEquals(DoseStatus.CONFIRMED_YES, confirmedDose.status)
        assertEquals(19, decrementedMed.totalStock)
        val refill = RefillCalculator.estimateRefill(decrementedMed)
        assertEquals(2, refill.dailyDoses)
        assertEquals(9, refill.daysRemaining)
        assertFalse(EarlyReminderScheduler.shouldMarkMissedAfterGrace(confirmedDose, decrementedMed, setupNowMs + 40L * 60_000L))
    }

    @Test
    fun customPillColorCatalogVoiceColorParsingAndRoomEntityRoundtripWork() {
        // Preset vs Custom detection & hex resolution
        assertTrue(PillColorCatalog.isPresetColor("Red"))
        assertTrue(PillColorCatalog.isPresetColor("white"))
        assertFalse(PillColorCatalog.isPresetColor("Pink"))
        assertFalse(PillColorCatalog.isPresetColor("#EC4899"))
        assertNotNull(PillColorCatalog.resolveColorOrNull("Pink"))
        assertNotNull(PillColorCatalog.resolveColorOrNull("#EC4899"))
        assertEquals(Color(0xFFEC4899), PillColorCatalog.resolveColorOrNull("#EC4899"))
        assertNull(PillColorCatalog.resolveColorOrNull("NotAColorHex"))

        // Voice sentence extraction with custom color & spaced time
        val parsed = CaregiverAssistantEngine.extractMedicineFieldsFromSentence(
            "add Atorvastatin 10 mg custom color Pink at 9 30 pm"
        )
        assertEquals("Atorvastatin", parsed.name)
        assertEquals("10 mg", parsed.dosage)
        assertEquals("21:30", parsed.timeHHmm)
        assertEquals("Pink", parsed.pillColor)

        // Color correction command
        val colorCorrection = CaregiverAssistantEngine.parseFieldCorrection("change color to #0D9488")
        assertNotNull(colorCorrection)
        assertEquals("color", colorCorrection?.field)
        assertEquals("#0D9488", colorCorrection?.value)

        // Room entity roundtrip preserves custom color and scheduled slots
        val domainMed = Medicine(
            id = "med_custom_color_1",
            patientId = "p1",
            name = parsed.name ?: "Atorvastatin",
            dosage = parsed.dosage ?: "10 mg",
            scheduledTimes = listOf("08:00", parsed.timeHHmm ?: "21:30"),
            startDate = "2026-11-30",
            pillColor = parsed.pillColor ?: "Pink",
            reminderMinutesBefore = 30
        )
        val roundtripMed = domainMed.toEntity().toDomain()
        assertEquals(domainMed.id, roundtripMed.id)
        assertEquals(domainMed.name, roundtripMed.name)
        assertEquals(domainMed.dosage, roundtripMed.dosage)
        assertEquals(domainMed.scheduledTimes, roundtripMed.scheduledTimes)
        assertEquals("Pink", roundtripMed.pillColor)
        assertEquals("2026-11-30", roundtripMed.startDate)

        // Distinct reminder keys for multiple daily doses of the same medicine
        val nowMs = 1_764_470_000_000L
        val morningMs = EarlyReminderScheduler.computeScheduledTimeMs("08:00", nowMs, scheduleNextIfPastToday = false)
        val nightMs = EarlyReminderScheduler.computeScheduledTimeMs("21:30", nowMs, scheduleNextIfPastToday = false)
        val keyMorning = EarlyReminderScheduler.buildReminderKey(domainMed.id, morningMs, DoseReminderType.DUE)
        val keyNight = EarlyReminderScheduler.buildReminderKey(domainMed.id, nightMs, DoseReminderType.DUE)
        assertTrue(keyMorning != keyNight)
    }

    @Test
    fun securitySanitizerRedactsPiiAndBlocksPathTraversalAndUnsafeUrls() {
        val redacted = SecuritySanitizer.redactSensitiveForCloudNlp(
            "add guardian Ramesh phone +91 9876543210 email ramesh@example.com id 1234 5678 9012"
        )
        assertFalse(redacted.sanitizedText.contains("9876543210"))
        assertFalse(redacted.sanitizedText.contains("ramesh@example.com"))
        assertFalse(redacted.sanitizedText.contains("9012"))
        assertTrue(redacted.redactedCount >= 3)

        val baseDir = File("/tmp/caredose_test_dir")
        assertTrue(SecuritySanitizer.isSafeInternalFile(baseDir, File(baseDir, "note_1.m4a").path))
        assertFalse(SecuritySanitizer.isSafeInternalFile(baseDir, File(baseDir, "../secret.db").path))

        assertTrue(SecuritySanitizer.isAllowedJoinUrl("https://caredose.ai.studio/#/join?d=abc123"))
        assertTrue(SecuritySanitizer.isAllowedJoinUrl("caredose://join?d=abc123"))
        assertFalse(SecuritySanitizer.isAllowedJoinUrl("javascript:alert(1)"))
        assertFalse(SecuritySanitizer.isAllowedJoinUrl("http://insecure.example/#/join?d=abc"))
    }

    @Test
    fun localSecureVaultSealUnsealAndPbkdf2PinVerification() {
        val sealed = LocalSecureVault.sealString("sensitive_ecdh_private_key_material")
        assertTrue(LocalSecureVault.isSealedValue(sealed))
        assertEquals("sensitive_ecdh_private_key_material", LocalSecureVault.unsealString(sealed))

        // Legacy unsealed migration path
        assertEquals("legacy_plaintext", LocalSecureVault.unsealString("legacy_plaintext"))

        val record = LocalSecureVault.hashPin("4829")
        assertTrue(LocalSecureVault.verifyPin("4829", record.saltBase64, record.hashBase64))
        assertFalse(LocalSecureVault.verifyPin("4828", record.saltBase64, record.hashBase64))
    }

    @Test
    fun cryptoEngineHkdfAadAndSignedQrVerificationWorkAndDetectTampering() {
        val alice = CryptoEngine.generateKeyPair()
        val bob = CryptoEngine.generateKeyPair()
        val alicePub = CryptoEngine.exportPublicKeyBase64(alice.public)
        val alicePriv = CryptoEngine.exportPrivateKeyBase64(alice.private)
        val bobPub = CryptoEngine.exportPublicKeyBase64(bob.public)
        val bobPriv = CryptoEngine.exportPrivateKeyBase64(bob.private)

        val sharedA = CryptoEngine.deriveSharedSecretHkdf(
            myPrivateKey = alice.private,
            peerPublicKey = bob.public,
            info = "CareDoseTest".toByteArray(Charsets.UTF_8)
        )
        val sharedB = CryptoEngine.deriveSharedSecretHkdf(
            myPrivateKey = bob.private,
            peerPublicKey = alice.public,
            info = "CareDoseTest".toByteArray(Charsets.UTF_8)
        )
        assertEquals(
            CryptoEngine.exportSecretKeyBase64(sharedA),
            CryptoEngine.exportSecretKeyBase64(sharedB)
        )

        val encrypted = CryptoEngine.encryptPayloadWithAad(sharedA, "Missed Metformin", "pair_1")
        assertEquals(
            "Missed Metformin",
            CryptoEngine.decryptPayloadWithAad(sharedB, encrypted.ivBase64, encrypted.cipherBase64, "pair_1")
        )
        val wrongAadResult = runCatching {
            CryptoEngine.decryptPayloadWithAad(sharedB, encrypted.ivBase64, encrypted.cipherBase64, "pair_2")
        }
        assertTrue(wrongAadResult.isFailure)

        val profile = MyProfile(
            profileId = "signed-qr-test-id",
            role = UserRole.PATIENT,
            name = "Asha",
            age = 66
        )
        val signedPayload = ProfileQrCodec.encodeProfileQr(
            profile = profile,
            linkedPatient = null,
            medicines = emptyList(),
            sharePrefs = QrSharePreferences(),
            publicKeyBase64 = alicePub,
            sasCode = CryptoEngine.get6DigitVerificationCode(alicePub),
            privateKeyBase64 = alicePriv
        )
        val decoded = ProfileQrCodec.decodeJoinUrl(signedPayload.url)!!
        assertTrue(decoded.signatureVerified)
        assertFalse(decoded.isExpired)

        // Tamper profileId in JSON and verify signature fails
        val sig = CryptoEngine.signData(alicePriv, "payload-v1")
        assertTrue(CryptoEngine.verifySignature(alicePub, "payload-v1", sig))
        assertFalse(CryptoEngine.verifySignature(alicePub, "payload-tampered", sig))
    }
}


