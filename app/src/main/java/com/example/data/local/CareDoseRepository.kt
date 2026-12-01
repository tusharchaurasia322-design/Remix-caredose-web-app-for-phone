package com.example.data.local

import com.example.data.model.AlertLogItem
import com.example.data.model.DoseEvent
import com.example.data.model.GuardianProfile
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PairingLink
import com.example.data.model.PatientProfile
import com.example.data.model.TimedReminder
import com.example.data.model.VoiceActionLog
import com.example.services.LocalSecureVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CareDoseRepository(private val dao: CareDoseDao) {
    val patientsFlow: Flow<List<PatientProfile>> =
        dao.observePatients().map { list -> list.map { it.toDomain() } }

    val myProfileFlow: Flow<MyProfile?> =
        dao.observeMyProfile().map { it?.toDomain() }

    val guardiansFlow: Flow<List<GuardianProfile>> =
        dao.observeGuardians().map { list -> list.map { it.toDomain().withUnsealedSecret() } }

    val activeMedicinesFlow: Flow<List<Medicine>> =
        dao.observeActiveMedicines().map { list -> list.map { it.toDomain() } }

    val dosesFlow: Flow<List<DoseEvent>> =
        dao.observeAllDoses().map { list -> list.map { it.toDomain() } }

    val alertsFlow: Flow<List<AlertLogItem>> =
        dao.observeAlerts().map { list -> list.map { it.toDomain() } }

    val pairingsFlow: Flow<List<PairingLink>> =
        dao.observePairings().map { list -> list.map { it.toDomain().withUnsealedSecret() } }

    val voiceActionsFlow: Flow<List<VoiceActionLog>> =
        dao.observeVoiceActions().map { list -> list.map { it.toDomain() } }

    val timedRemindersFlow: Flow<List<TimedReminder>> =
        dao.observeTimedReminders().map { list -> list.map { it.toDomain() } }

    suspend fun getAllPatients(): List<PatientProfile> = dao.getAllPatients().map { it.toDomain() }
    suspend fun getPatient(id: String): PatientProfile? = dao.getPatient(id)?.toDomain()
    suspend fun upsertPatient(patient: PatientProfile) = dao.upsertPatient(patient.toEntity())
    suspend fun deletePatientCascade(id: String) {
        dao.deleteTimedRemindersForPatient(id)
        dao.deleteDosesForPatient(id)
        dao.deleteMedicinesForPatient(id)
        dao.deletePatient(id)
    }

    suspend fun getMyProfile(): MyProfile? = dao.getMyProfile()?.toDomain()
    suspend fun upsertMyProfile(profile: MyProfile) = dao.upsertMyProfile(profile.toEntity())

    suspend fun getAllGuardians(): List<GuardianProfile> = dao.getAllGuardians().map { it.toDomain().withUnsealedSecret() }
    suspend fun getGuardian(id: String): GuardianProfile? = dao.getGuardian(id)?.toDomain()?.withUnsealedSecret()
    suspend fun upsertGuardian(guardian: GuardianProfile) = dao.upsertGuardian(guardian.withSealedSecret().toEntity())
    suspend fun deleteGuardian(id: String) = dao.deleteGuardian(id)

    suspend fun getAllMedicines(): List<Medicine> = dao.getAllMedicines().map { it.toDomain() }
    suspend fun getMedicine(id: String): Medicine? = dao.getMedicine(id)?.toDomain()
    suspend fun upsertMedicine(medicine: Medicine) = dao.upsertMedicine(medicine.toEntity())
    suspend fun deleteMedicine(id: String) = dao.deleteMedicine(id)

    suspend fun getAllDoses(): List<DoseEvent> = dao.getAllDoses().map { it.toDomain() }
    suspend fun getDose(id: String): DoseEvent? = dao.getDose(id)?.toDomain()
    suspend fun upsertDose(dose: DoseEvent) = dao.upsertDose(dose.toEntity())
    suspend fun deleteDose(id: String) = dao.deleteDose(id)

    suspend fun getAllAlerts(): List<AlertLogItem> = dao.getAllAlerts().map { it.toDomain() }
    suspend fun getAlert(id: String): AlertLogItem? = dao.getAlert(id)?.toDomain()
    suspend fun upsertAlert(alert: AlertLogItem) = dao.upsertAlert(alert.toEntity())

    suspend fun getAllPairings(): List<PairingLink> = dao.getAllPairings().map { it.toDomain().withUnsealedSecret() }
    suspend fun getPairing(pairingId: String): PairingLink? = dao.getPairing(pairingId)?.toDomain()?.withUnsealedSecret()
    suspend fun upsertPairing(pairing: PairingLink) = dao.upsertPairing(pairing.withSealedSecret().toEntity())
    suspend fun deletePairing(pairingId: String) = dao.deletePairing(pairingId)

    suspend fun getAllVoiceActions(): List<VoiceActionLog> = dao.getAllVoiceActions().map { it.toDomain() }
    suspend fun upsertVoiceAction(action: VoiceActionLog) = dao.upsertVoiceAction(action.toEntity())

    suspend fun getAllTimedReminders(): List<TimedReminder> = dao.getAllTimedReminders().map { it.toDomain() }
    suspend fun getTimedReminder(id: String): TimedReminder? = dao.getTimedReminder(id)?.toDomain()
    suspend fun upsertTimedReminder(reminder: TimedReminder) = dao.upsertTimedReminder(reminder.toEntity())
    suspend fun deleteTimedReminder(id: String) = dao.deleteTimedReminder(id)

    suspend fun eraseAllData() {
        dao.clearAllTimedReminders()
        dao.clearAllDoses()
        dao.clearAllMedicines()
        dao.clearAllAlerts()
        dao.clearAllVoiceActions()
        dao.clearAllPairings()
        dao.clearAllGuardians()
        dao.clearAllPatients()
        dao.clearMyProfile()
    }

    private fun GuardianProfile.withSealedSecret(): GuardianProfile =
        copy(sharedSecret = sharedSecret?.takeIf { it.isNotBlank() }?.let { LocalSecureVault.sealString(it) })

    private fun GuardianProfile.withUnsealedSecret(): GuardianProfile =
        copy(sharedSecret = sharedSecret?.takeIf { it.isNotBlank() }?.let { LocalSecureVault.unsealString(it) })

    private fun PairingLink.withSealedSecret(): PairingLink =
        copy(sharedSecretBase64 = sharedSecretBase64?.takeIf { it.isNotBlank() }?.let { LocalSecureVault.sealString(it) })

    private fun PairingLink.withUnsealedSecret(): PairingLink =
        copy(sharedSecretBase64 = sharedSecretBase64?.takeIf { it.isNotBlank() }?.let { LocalSecureVault.unsealString(it) })
}
