package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CareDoseDao {
    // Patients
    @Query("SELECT * FROM patients ORDER BY createdAt ASC")
    fun observePatients(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients ORDER BY createdAt ASC")
    suspend fun getAllPatients(): List<PatientEntity>

    @Query("SELECT * FROM patients WHERE id = :id LIMIT 1")
    suspend fun getPatient(id: String): PatientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatient(patient: PatientEntity)

    @Query("DELETE FROM patients WHERE id = :id")
    suspend fun deletePatient(id: String)

    // My Profile (current device owner: Patient or Guardian)
    @Query("SELECT * FROM my_profile WHERE id = 'my_profile_primary' LIMIT 1")
    fun observeMyProfile(): Flow<MyProfileEntity?>

    @Query("SELECT * FROM my_profile WHERE id = 'my_profile_primary' LIMIT 1")
    suspend fun getMyProfile(): MyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMyProfile(profile: MyProfileEntity)

    // Guardians
    @Query("SELECT * FROM guardians ORDER BY pairedAt DESC")
    fun observeGuardians(): Flow<List<GuardianEntity>>

    @Query("SELECT * FROM guardians")
    suspend fun getAllGuardians(): List<GuardianEntity>

    @Query("SELECT * FROM guardians WHERE id = :id LIMIT 1")
    suspend fun getGuardian(id: String): GuardianEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGuardian(guardian: GuardianEntity)

    @Query("DELETE FROM guardians WHERE id = :id")
    suspend fun deleteGuardian(id: String)

    // Medicines
    @Query("SELECT * FROM medicines WHERE isActive = 1")
    fun observeActiveMedicines(): Flow<List<MedicineEntity>>

    @Query("SELECT * FROM medicines")
    suspend fun getAllMedicines(): List<MedicineEntity>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getMedicine(id: String): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedicine(medicine: MedicineEntity)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteMedicine(id: String)

    @Query("DELETE FROM medicines WHERE patientId = :patientId")
    suspend fun deleteMedicinesForPatient(patientId: String)

    // Doses
    @Query("SELECT * FROM doses ORDER BY scheduledTime ASC")
    fun observeAllDoses(): Flow<List<DoseEventEntity>>

    @Query("SELECT * FROM doses")
    suspend fun getAllDoses(): List<DoseEventEntity>

    @Query("SELECT * FROM doses WHERE id = :id LIMIT 1")
    suspend fun getDose(id: String): DoseEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDose(dose: DoseEventEntity)

    @Query("DELETE FROM doses WHERE id = :id")
    suspend fun deleteDose(id: String)

    @Query("DELETE FROM doses WHERE patientId = :patientId")
    suspend fun deleteDosesForPatient(patientId: String)

    // Alerts
    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    fun observeAlerts(): Flow<List<AlertLogEntity>>

    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    suspend fun getAllAlerts(): List<AlertLogEntity>

    @Query("SELECT * FROM alerts WHERE id = :id LIMIT 1")
    suspend fun getAlert(id: String): AlertLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: AlertLogEntity)

    // E2EE Pairings (Room v3)
    @Query("SELECT * FROM pairings ORDER BY updatedAt DESC")
    fun observePairings(): Flow<List<PairingEntity>>

    @Query("SELECT * FROM pairings ORDER BY updatedAt DESC")
    suspend fun getAllPairings(): List<PairingEntity>

    @Query("SELECT * FROM pairings WHERE pairingId = :pairingId LIMIT 1")
    suspend fun getPairing(pairingId: String): PairingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairing(pairing: PairingEntity)

    @Query("DELETE FROM pairings WHERE pairingId = :pairingId")
    suspend fun deletePairing(pairingId: String)

    // Voice Assistant Actions (Room v4)
    @Query("SELECT * FROM voice_actions ORDER BY timestamp DESC")
    fun observeVoiceActions(): Flow<List<VoiceActionEntity>>

    @Query("SELECT * FROM voice_actions ORDER BY timestamp DESC")
    suspend fun getAllVoiceActions(): List<VoiceActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoiceAction(action: VoiceActionEntity)

    // One-Time Timed Reminders (Room v5)
    @Query("SELECT * FROM timed_reminders ORDER BY triggerAtMs ASC")
    fun observeTimedReminders(): Flow<List<TimedReminderEntity>>

    @Query("SELECT * FROM timed_reminders ORDER BY triggerAtMs ASC")
    suspend fun getAllTimedReminders(): List<TimedReminderEntity>

    @Query("SELECT * FROM timed_reminders WHERE id = :id LIMIT 1")
    suspend fun getTimedReminder(id: String): TimedReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimedReminder(reminder: TimedReminderEntity)

    @Query("DELETE FROM timed_reminders WHERE id = :id")
    suspend fun deleteTimedReminder(id: String)

    @Query("DELETE FROM timed_reminders WHERE patientId = :patientId")
    suspend fun deleteTimedRemindersForPatient(patientId: String)

    // Explicit user-confirmed full erase only
    @Query("DELETE FROM my_profile")
    suspend fun clearMyProfile()

    @Query("DELETE FROM patients")
    suspend fun clearAllPatients()

    @Query("DELETE FROM guardians")
    suspend fun clearAllGuardians()

    @Query("DELETE FROM medicines")
    suspend fun clearAllMedicines()

    @Query("DELETE FROM doses")
    suspend fun clearAllDoses()

    @Query("DELETE FROM alerts")
    suspend fun clearAllAlerts()

    @Query("DELETE FROM pairings")
    suspend fun clearAllPairings()

    @Query("DELETE FROM voice_actions")
    suspend fun clearAllVoiceActions()

    @Query("DELETE FROM timed_reminders")
    suspend fun clearAllTimedReminders()
}
