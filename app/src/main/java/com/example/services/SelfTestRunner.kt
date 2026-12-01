package com.example.services

import android.content.Context
import androidx.room.Room
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.AssistantIntent
import com.example.data.model.ConnectionType
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.GuardianProfile
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PairingLink
import com.example.data.model.PairingStatus
import com.example.data.model.PatientProfile
import com.example.data.model.QrSharePreferences
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SelfTestCheckResult(
    val number: Int,
    val title: String,
    val passed: Boolean,
    val reason: String
)

data class SelfTestReport(
    val checks: List<SelfTestCheckResult>,
    val dbNameUsed: String,
    val dbDeletedAfterRun: Boolean,
    val durationMs: Long
) {
    val passedCount: Int get() = checks.count { it.passed }
    val totalCount: Int get() = checks.size
    val allPassed: Boolean get() = checks.isNotEmpty() && passedCount == totalCount
}

object SelfTestRunner {
    const val TEST_DB_NAME = "CareDose_TEST_DB"

    suspend fun runAllChecks(appContext: Context): SelfTestReport = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        appContext.deleteDatabase(TEST_DB_NAME)

        val testDb = Room.databaseBuilder(
            appContext,
            CareDoseDatabase::class.java,
            TEST_DB_NAME
        )
            .addMigrations(
                CareDoseDatabase.MIGRATION_1_2,
                CareDoseDatabase.MIGRATION_2_3,
                CareDoseDatabase.MIGRATION_3_4,
                CareDoseDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()

        val testRepo = CareDoseRepository(testDb.careDoseDao())
        val alertManager = AlertManager(appContext)
        val results = mutableListOf<SelfTestCheckResult>()

        try {
            // Check 1: Alerts dedupe & eligibility
            results.add(runCheck(1, "Alerts") {
                testRepo.eraseAllData()
                val now = 1_700_000_000_000L
                val patient = PatientProfile(
                    id = "st_p1",
                    name = "Test Patient",
                    lastQualifyingCheckIn = now - 50L * 3600_000L,
                    createdAt = now - 60L * 3600_000L
                )
                val med = Medicine(
                    id = "st_m1",
                    patientId = patient.id,
                    name = "TestMed",
                    dosage = "10mg",
                    isActive = true
                )
                val dose = DoseEvent(
                    id = "st_dose_1",
                    medicineId = med.id,
                    patientId = patient.id,
                    scheduledTime = now - 10L * 60_000L,
                    status = DoseStatus.MISSED
                )
                testRepo.upsertPatient(patient)
                testRepo.upsertMedicine(med)
                testRepo.upsertDose(dose)

                repeat(5) {
                    alertManager.dispatchAlert(
                        repository = testRepo,
                        patient = patient,
                        type = AlertType.MISSED_DOSE,
                        details = "Missed dose attempt",
                        doseEventId = dose.id
                    )
                }
                val missedCount = testRepo.getAllAlerts().count {
                    it.type == AlertType.MISSED_DOSE && it.doseEventId == dose.id
                }

                repeat(600) {
                    EscalationWatchdog.evaluateAllPatients(testRepo, alertManager, now)
                }
                val silenceCount = testRepo.getAllAlerts().count {
                    it.type == AlertType.SILENCE_48H_ESCALATION && it.patientId == patient.id
                }

                val missingPatient = PatientProfile(
                    id = "st_missing",
                    name = "Ghost",
                    lastQualifyingCheckIn = now - 60L * 3600_000L,
                    createdAt = now - 60L * 3600_000L
                )
                val ghostAlert = alertManager.dispatchAlert(
                    repository = testRepo,
                    patient = missingPatient,
                    type = AlertType.MISSED_DOSE,
                    details = "Should not exist",
                    doseEventId = "ghost_dose"
                )

                val noMedPatient = PatientProfile(
                    id = "st_nomed",
                    name = "No Meds",
                    lastQualifyingCheckIn = now - 60L * 3600_000L,
                    createdAt = now - 60L * 3600_000L
                )
                testRepo.upsertPatient(noMedPatient)
                EscalationWatchdog.evaluateAllPatients(testRepo, alertManager, now)
                val noMedAlerts = testRepo.getAllAlerts().count { it.patientId == noMedPatient.id }

                val ok = missedCount == 1 && silenceCount == 1 && ghostAlert == null && noMedAlerts == 0
                ok to "missed=$missedCount/1, silence600=$silenceCount/1, missingPatient=0, noMed=$noMedAlerts/0"
            })

            // Check 2: Delete patient archives only that patient's alerts & getActiveAlerts
            results.add(runCheck(2, "Delete patient") {
                testRepo.eraseAllData()
                val now = System.currentTimeMillis()
                val pA = PatientProfile(id = "st_pA", name = "Alice", lastQualifyingCheckIn = now, createdAt = now)
                val pB = PatientProfile(id = "st_pB", name = "Bob", lastQualifyingCheckIn = now, createdAt = now)
                testRepo.upsertPatient(pA)
                testRepo.upsertPatient(pB)
                testRepo.upsertAlert(AlertLogItem(id = "st_aA1", patientId = pA.id, type = AlertType.MISSED_DOSE, timestamp = now, details = "A1"))
                testRepo.upsertAlert(AlertLogItem(id = "st_aA2", patientId = pA.id, type = AlertType.DOSE_DECLINED, timestamp = now, details = "A2"))
                testRepo.upsertAlert(AlertLogItem(id = "st_aB1", patientId = pB.id, type = AlertType.MISSED_DOSE, timestamp = now, details = "B1"))

                AlertLifecycle.archiveAlertsForPatient(testRepo, pA.id, "PATIENT_DELETED")
                testRepo.deletePatientCascade(pA.id)

                val allAlerts = testRepo.getAllAlerts()
                val aArchived = allAlerts.filter { it.patientId == pA.id }.all { it.archivedAt != null }
                val bUnarchived = allAlerts.firstOrNull { it.id == "st_aB1" }?.archivedAt == null
                val active = AlertLifecycle.getActiveAlerts(allAlerts, testRepo.getAllPatients())
                val ok = aArchived && bUnarchived && active.size == 1 && active.first().id == "st_aB1"
                ok to "Alice archived=$aArchived, Bob active=${active.size}"
            })

            // Check 3: Startup cleanup archives orphan alerts, preserves live data
            results.add(runCheck(3, "Startup cleanup") {
                testRepo.eraseAllData()
                val now = System.currentTimeMillis()
                val liveP = PatientProfile(id = "st_live", name = "Live", lastQualifyingCheckIn = now, createdAt = now)
                val liveM = Medicine(id = "st_live_med", patientId = liveP.id, name = "Aspirin", dosage = "75mg")
                testRepo.upsertPatient(liveP)
                testRepo.upsertMedicine(liveM)
                testRepo.upsertAlert(AlertLogItem(id = "st_al_live", patientId = liveP.id, type = AlertType.MISSED_DOSE, timestamp = now, details = "Live"))
                testRepo.upsertAlert(AlertLogItem(id = "st_al_orp1", patientId = "deleted_p_99", type = AlertType.MISSED_DOSE, timestamp = now, details = "Orphan1"))
                testRepo.upsertAlert(AlertLogItem(id = "st_al_orp2", patientId = "deleted_p_100", type = AlertType.SILENCE_48H_ESCALATION, timestamp = now, details = "Orphan2"))

                val archivedCount = AlertLifecycle.archiveOrphanAlerts(testRepo)
                val allAlerts = testRepo.getAllAlerts()
                val liveKept = testRepo.getPatient(liveP.id) != null && testRepo.getMedicine(liveM.id) != null
                val liveAlertActive = allAlerts.firstOrNull { it.id == "st_al_live" }?.archivedAt == null
                val orphansArchived = allAlerts.filter { it.id.startsWith("st_al_orp") }.all { it.archivedAt != null }
                val ok = archivedCount == 2 && liveKept && liveAlertActive && orphansArchived
                ok to "Archived $archivedCount orphans; live patient, medicine & alert intact"
            })

            // Check 4: Crypto roundtrip & wrong-key rejection
            results.add(runCheck(4, "Crypto") {
                val kp1 = CryptoEngine.generateKeyPair()
                val kp2 = CryptoEngine.generateKeyPair()
                val kpWrong = CryptoEngine.generateKeyPair()
                val s1 = CryptoEngine.deriveSharedSecretBase64(
                    CryptoEngine.exportPrivateKeyBase64(kp1.private),
                    CryptoEngine.exportPublicKeyBase64(kp2.public)
                )
                val s2 = CryptoEngine.deriveSharedSecretBase64(
                    CryptoEngine.exportPrivateKeyBase64(kp2.private),
                    CryptoEngine.exportPublicKeyBase64(kp1.public)
                )
                val sWrong = CryptoEngine.deriveSharedSecretBase64(
                    CryptoEngine.exportPrivateKeyBase64(kpWrong.private),
                    CryptoEngine.exportPublicKeyBase64(kp1.public)
                )
                val key1 = CryptoEngine.importSecretKey(s1)
                val key2 = CryptoEngine.importSecretKey(s2)
                val wrongKey = CryptoEngine.importSecretKey(sWrong)
                val msg = "CareDose:DoseCheck|Aspirin|500mg"
                val enc = CryptoEngine.encryptPayload(key1, msg)
                val dec = CryptoEngine.decryptPayload(key2, enc.ivBase64, enc.cipherBase64)
                val wrongFailed = runCatching {
                    CryptoEngine.decryptPayload(wrongKey, enc.ivBase64, enc.cipherBase64)
                }.isFailure

                val ok = s1 == s2 && dec == msg && wrongFailed
                ok to "Same secret=${s1 == s2}, decrypted match=${dec == msg}, wrong key failed=$wrongFailed"
            })

            // Check 5: QR payload encode/decode, privacy toggles, oversize handling
            results.add(runCheck(5, "QR") {
                val prof = MyProfile(
                    profileId = "qr-test-id",
                    role = UserRole.PATIENT,
                    name = "Asha Devi",
                    age = 70,
                    phone = "+91 9876543210",
                    condition = "Diabetes",
                    disabilities = listOf("Visual impairment")
                )
                val meds = (1..22).map { i ->
                    Medicine(
                        id = "qrm_$i",
                        patientId = "p",
                        name = "MedicineNumber$i",
                        dosage = "10mg twice daily",
                        instructions = "Take after meal #$i",
                        scheduledTimes = listOf("08:00", "20:00")
                    )
                }
                val encodedFull = ProfileQrCodec.encodeProfileQr(
                    profile = prof,
                    linkedPatient = null,
                    medicines = meds.take(1),
                    sharePrefs = QrSharePreferences(),
                    publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
                    sasCode = "482910"
                )
                val decFull = ProfileQrCodec.decodeStrictJoinLink(encodedFull.url)

                val encodedHidden = ProfileQrCodec.encodeProfileQr(
                    profile = prof,
                    linkedPatient = null,
                    medicines = meds.take(1),
                    sharePrefs = QrSharePreferences(
                        includePhone = false,
                        includeCondition = false,
                        includeDisability = false,
                        includeMedicines = false
                    ),
                    publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
                    sasCode = "482910"
                )
                val decHidden = ProfileQrCodec.decodeStrictJoinLink(encodedHidden.url)

                val encodedOversize = ProfileQrCodec.encodeProfileQr(
                    profile = prof,
                    linkedPatient = null,
                    medicines = meds,
                    sharePrefs = QrSharePreferences(),
                    publicKeyBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
                    sasCode = "482910",
                    maxQrLength = 350
                )
                val decOversize = ProfileQrCodec.decodeStrictJoinLink(encodedOversize.url)

                val fullOk = decFull?.name == "Asha Devi" && decFull.medicines.size == 1 && decFull.phone == "+91 9876543210"
                val hiddenOk = decHidden != null && decHidden.phone == null && decHidden.condition == null && decHidden.medicines.isEmpty()
                val oversizeOk = encodedOversize.medicinesDropped && decOversize?.name == "Asha Devi"
                val ok = fullOk && hiddenOk && oversizeOk
                ok to "Roundtrip=$fullOk, toggles=$hiddenOk, oversizeDropped=${encodedOversize.medicinesDropped}"
            })

            // Check 6: Pairing SAS identical on both sides; revoked guardian gets no messages
            results.add(runCheck(6, "Pairing") {
                testRepo.eraseAllData()
                val kpPatient = CryptoEngine.generateKeyPair()
                val kpGuardian = CryptoEngine.generateKeyPair()
                val pubP = CryptoEngine.exportPublicKeyBase64(kpPatient.public)
                val pubG = CryptoEngine.exportPublicKeyBase64(kpGuardian.public)
                val sasP = CryptoEngine.get6DigitVerificationCode(pubP, pubG)
                val sasG = CryptoEngine.get6DigitVerificationCode(pubG, pubP)

                val pairing = PairingLink(
                    pairingId = "pair_st_1",
                    peerRole = UserRole.GUARDIAN,
                    peerName = "Elena",
                    peerPublicKey = pubG,
                    sharedSecretBase64 = "secret_b64",
                    status = PairingStatus.PAIRED,
                    sasCode = sasP
                )
                testRepo.upsertPairing(pairing)
                testRepo.upsertGuardian(
                    GuardianProfile(
                        id = "guardian_e2ee_pair_st_1",
                        name = "Elena",
                        pairingPublicKey = pubG,
                        sharedSecret = "secret_b64",
                        connectionType = ConnectionType.REMOTE,
                        pairingStatus = PairingStatus.PAIRED
                    )
                )
                // Revoke guardian
                testRepo.upsertPairing(pairing.copy(status = PairingStatus.REVOKED, sharedSecretBase64 = null))
                testRepo.deleteGuardian("guardian_e2ee_pair_st_1")

                val activeTargetPairings = testRepo.getAllPairings().filter {
                    it.status == PairingStatus.PAIRED && !it.sharedSecretBase64.isNullOrBlank()
                }
                val revokedGuardianCount = testRepo.getAllGuardians().size
                val ok = sasP.length == 6 && sasP == sasG && activeTargetPairings.isEmpty() && revokedGuardianCount == 0
                ok to "SAS=$sasP==$sasG, activeChannelsAfterRevoke=${activeTargetPairings.size}"
            })

            // Check 7: Alert status progression QUEUED -> DELIVERED -> ACKNOWLEDGED
            results.add(runCheck(7, "Alert status") {
                testRepo.eraseAllData()
                val now = System.currentTimeMillis()
                val patient = PatientProfile(id = "st_p7", name = "Pat", lastQualifyingCheckIn = now, createdAt = now)
                testRepo.upsertPatient(patient)
                val alert = AlertLogItem(
                    id = "st_alert_status_1",
                    patientId = patient.id,
                    type = AlertType.MISSED_DOSE,
                    timestamp = now,
                    status = AlertDeliveryStatus.QUEUED,
                    details = "Alert lifecycle check"
                )
                testRepo.upsertAlert(alert)
                val step1Queued = testRepo.getAlert(alert.id)?.status == AlertDeliveryStatus.QUEUED

                alertManager.markAlertDeliveredOnReceipt(testRepo, alert.id, "Elena")
                val step2Delivered = testRepo.getAlert(alert.id)?.status == AlertDeliveryStatus.DELIVERED

                alertManager.acknowledgeAlert(testRepo, alert.id, "guardian_elena")
                val step3Acknowledged = testRepo.getAlert(alert.id)?.status == AlertDeliveryStatus.ACKNOWLEDGED

                val ok = step1Queued && step2Delivered && step3Acknowledged
                ok to "QUEUED($step1Queued) -> DELIVERED($step2Delivered) -> ACKNOWLEDGED($step3Acknowledged)"
            })

            // Check 8: Voice parser
            results.add(runCheck(8, "Voice parser") {
                val yes = CaregiverAssistantEngine.parseUtterance("Jack, I took my medicine", "Jack").intent
                val no = CaregiverAssistantEngine.parseUtterance("Jack, I did not take it yet", "Jack").intent
                val unclear = CaregiverAssistantEngine.parseUtterance("Jack, maybe later", "Jack").intent
                val wrong = CaregiverAssistantEngine.parseUtterance("Bob, I took my medicine", "Jack").intent
                val hindiYes = CaregiverAssistantEngine.parseUtterance("जैक, मैंने दवाई ले ली", "Jack").intent
                val hindiNo = CaregiverAssistantEngine.parseUtterance("जैक, मैंने दवाई नहीं ली", "Jack").intent

                val ok = yes == AssistantIntent.CONFIRM_TAKEN &&
                    no == AssistantIntent.DECLINE_NOT_TAKEN &&
                    unclear == AssistantIntent.UNCLEAR &&
                    wrong == AssistantIntent.IGNORED &&
                    hindiYes == AssistantIntent.CONFIRM_TAKEN &&
                    hindiNo == AssistantIntent.DECLINE_NOT_TAKEN
                ok to "yes=$yes, no=$no, unclear=$unclear, wrong=$wrong, hi=$hindiYes/$hindiNo"
            })

            // Check 9: Onboarding patient and guardian wizard data persisted accurately
            results.add(runCheck(9, "Onboarding") {
                testRepo.eraseAllData()
                val now = System.currentTimeMillis()
                val pProfile = MyProfile(
                    id = "my_profile_primary",
                    profileId = "wiz-patient-uuid",
                    role = UserRole.PATIENT,
                    name = "Ramesh Patel",
                    age = 72,
                    dob = "1954-03-10",
                    phone = "+91 9876543210",
                    condition = "Diabetes",
                    disabilities = listOf("Blindness / Low vision"),
                    preferredLanguage = "hi",
                    updatedAt = now
                )
                val pRecord = PatientProfile(
                    id = "wiz_p_1",
                    name = "Ramesh Patel",
                    age = 72,
                    dob = "1954-03-10",
                    phone = "+91 9876543210",
                    condition = "Diabetes",
                    disabilities = listOf("Blindness / Low vision"),
                    preferredLanguage = "hi",
                    lastQualifyingCheckIn = now,
                    createdAt = now
                )
                testRepo.upsertMyProfile(pProfile)
                testRepo.upsertPatient(pRecord)

                val savedP = testRepo.getPatient(pRecord.id)
                val savedProfP = testRepo.getMyProfile()
                val patientOk = savedP?.name == "Ramesh Patel" && savedP.age == 72 &&
                    savedP.condition == "Diabetes" && savedProfP?.role == UserRole.PATIENT &&
                    savedProfP.preferredLanguage == "hi"

                val gProfile = MyProfile(
                    id = "my_profile_primary",
                    profileId = "wiz-guardian-uuid",
                    role = UserRole.GUARDIAN,
                    name = "Meera Patel",
                    phone = "+91 9123456780",
                    relationship = "Daughter",
                    preferredLanguage = "en",
                    updatedAt = now + 100
                )
                testRepo.upsertMyProfile(gProfile)
                val savedProfG = testRepo.getMyProfile()
                val guardianOk = savedProfG?.role == UserRole.GUARDIAN &&
                    savedProfG.name == "Meera Patel" &&
                    savedProfG.relationship == "Daughter"

                val ok = patientOk && guardianOk
                ok to "patientWizardOk=$patientOk, guardianWizardOk=$guardianOk"
            })

            // Check 10: Reminder fires once at chosen minutes before
            results.add(runCheck(10, "Reminder") {
                val scheduledTime = 1_700_003_600_000L
                val med = Medicine(
                    id = "st_rem_med",
                    patientId = "st_p1",
                    name = "Metformin",
                    dosage = "500mg",
                    reminderMinutesBefore = 15
                )
                val dose = DoseEvent(
                    id = "st_rem_dose",
                    medicineId = med.id,
                    patientId = "st_p1",
                    scheduledTime = scheduledTime,
                    status = DoseStatus.PENDING
                )
                val firedSet = mutableSetOf<String>()
                var fireCount = 0

                if (EarlyReminderScheduler.shouldFireEarlyReminder(dose, med, scheduledTime - 20L * 60_000L, firedSet)) fireCount++
                val beforeWindowZero = fireCount == 0
                if (EarlyReminderScheduler.shouldFireEarlyReminder(dose, med, scheduledTime - 15L * 60_000L, firedSet)) fireCount++
                if (EarlyReminderScheduler.shouldFireEarlyReminder(dose, med, scheduledTime - 10L * 60_000L, firedSet)) fireCount++
                if (EarlyReminderScheduler.shouldFireEarlyReminder(dose, med, scheduledTime + 1_000L, firedSet)) fireCount++

                val ok = beforeWindowZero && fireCount == 1
                ok to "BeforeWindow0=$beforeWindowZero, totalFiresAt15mBefore=$fireCount/1"
            })
        } finally {
            runCatching { testDb.close() }
        }

        val deleted = runCatching { appContext.deleteDatabase(TEST_DB_NAME) }.getOrDefault(false)
        SelfTestReport(
            checks = results,
            dbNameUsed = TEST_DB_NAME,
            dbDeletedAfterRun = deleted,
            durationMs = System.currentTimeMillis() - startedAt
        )
    }

    private suspend fun runCheck(
        number: Int,
        title: String,
        block: suspend () -> Pair<Boolean, String>
    ): SelfTestCheckResult {
        return runCatching {
            val (passed, reason) = block()
            SelfTestCheckResult(number = number, title = title, passed = passed, reason = reason)
        }.getOrElse { err ->
            SelfTestCheckResult(
                number = number,
                title = title,
                passed = false,
                reason = "Exception: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }
}
