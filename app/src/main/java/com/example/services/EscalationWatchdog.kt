package com.example.services

import com.example.data.local.CareDoseRepository
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.PatientProfile
import com.example.data.model.SilenceEvaluation
import kotlin.math.max
import kotlin.math.roundToInt

object EscalationWatchdog {
    const val SILENCE_THRESHOLD_MS: Long = 48L * 60L * 60L * 1000L

    fun evaluateSilence(
        lastQualifyingCheckIn: Long,
        nowMs: Long = System.currentTimeMillis()
    ): SilenceEvaluation {
        val elapsed = max(0L, nowMs - lastQualifyingCheckIn)
        val remainingMs = max(0L, SILENCE_THRESHOLD_MS - elapsed)
        val hoursRemaining = (remainingMs.toDouble() / (60.0 * 60.0 * 1000.0))
        val roundedHours = (hoursRemaining * 10.0).roundToInt() / 10.0
        val percentRemaining = ((remainingMs.toDouble() / SILENCE_THRESHOLD_MS.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        return SilenceEvaluation(
            isViolated = elapsed >= SILENCE_THRESHOLD_MS,
            elapsedMs = elapsed,
            hoursRemaining = roundedHours,
            percentRemaining = percentRemaining,
            lastCheckInTime = lastQualifyingCheckIn
        )
    }

    suspend fun recordQualifyingCheckIn(
        repository: CareDoseRepository,
        patientId: String,
        timestamp: Long = System.currentTimeMillis()
    ): PatientProfile? {
        val patient = repository.getPatient(patientId) ?: return null
        val updated = patient.copy(lastQualifyingCheckIn = timestamp)
        repository.upsertPatient(updated)
        return updated
    }

    suspend fun evaluateAllPatients(
        repository: CareDoseRepository,
        alertManager: AlertManager,
        nowMs: Long = System.currentTimeMillis()
    ): List<AlertLogItem> {
        val patients = repository.getAllPatients()
        val medicines = repository.getAllMedicines()
        val triggered = mutableListOf<AlertLogItem>()

        for (patient in patients) {
            val hasActiveMed = medicines.any { it.patientId == patient.id && it.isActive }
            if (!hasActiveMed) continue

            val eval = evaluateSilence(patient.lastQualifyingCheckIn, nowMs)
            if (eval.isViolated) {
                val elapsedHours = (eval.elapsedMs / (60L * 60L * 1000L)).toInt()
                val dedupeKey = "SILENCE_${patient.id}_${patient.lastQualifyingCheckIn}"
                val created = alertManager.dispatchAlert(
                    repository = repository,
                    patient = patient,
                    type = AlertType.SILENCE_48H_ESCALATION,
                    details = "${patient.name} has no conscious check-in for $elapsedHours+ hours (48h Silence Watchdog triggered).",
                    dedupeKey = dedupeKey
                )
                if (created != null) {
                    triggered.add(created)
                }
            }
        }
        return triggered
    }
}
