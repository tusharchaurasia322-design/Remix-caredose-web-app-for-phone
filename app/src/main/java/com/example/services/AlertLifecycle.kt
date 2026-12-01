package com.example.services

import com.example.data.local.CareDoseRepository
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.PatientProfile

object AlertLifecycle {
    private val activeStatuses = setOf(
        AlertDeliveryStatus.QUEUED,
        AlertDeliveryStatus.SENDING,
        AlertDeliveryStatus.DELIVERED
    )

    fun getActiveAlerts(
        alerts: List<AlertLogItem>,
        patients: List<PatientProfile>
    ): List<AlertLogItem> {
        val patientIds = patients.map { it.id }.toSet()
        return alerts
            .filter { alert ->
                alert.archivedAt == null &&
                    alert.status in activeStatuses &&
                    alert.patientId in patientIds
            }
            .sortedByDescending { it.timestamp }
    }

    fun countObsoleteAlerts(
        alerts: List<AlertLogItem>,
        patients: List<PatientProfile>
    ): Int {
        val patientIds = patients.map { it.id }.toSet()
        return alerts.count { alert ->
            alert.archivedAt == null && (alert.isDemo || alert.patientId !in patientIds)
        }
    }

    suspend fun archiveAlertsForPatient(
        repository: CareDoseRepository,
        patientId: String,
        reason: String = "PATIENT_DELETED"
    ): Int {
        val now = System.currentTimeMillis()
        var count = 0
        for (alert in repository.getAllAlerts()) {
            if (alert.patientId == patientId && alert.archivedAt == null) {
                repository.upsertAlert(
                    alert.copy(
                        archivedAt = now,
                        archivedReason = reason
                    )
                )
                count++
            }
        }
        return count
    }

    suspend fun archiveOrphanAlerts(repository: CareDoseRepository): Int {
        val patientIds = repository.getAllPatients().map { it.id }.toSet()
        val now = System.currentTimeMillis()
        var count = 0
        for (alert in repository.getAllAlerts()) {
            if (alert.archivedAt == null && alert.patientId !in patientIds) {
                repository.upsertAlert(
                    alert.copy(
                        archivedAt = now,
                        archivedReason = "ORPHAN_PATIENT"
                    )
                )
                count++
            }
        }
        return count
    }

    suspend fun archiveObsoleteAlerts(repository: CareDoseRepository): Int {
        val patientIds = repository.getAllPatients().map { it.id }.toSet()
        val now = System.currentTimeMillis()
        var count = 0
        for (alert in repository.getAllAlerts()) {
            if (alert.archivedAt == null && (alert.isDemo || alert.patientId !in patientIds)) {
                repository.upsertAlert(
                    alert.copy(
                        archivedAt = now,
                        archivedReason = if (alert.isDemo) "OBSOLETE_DEMO_CLEANUP" else "ORPHAN_PATIENT"
                    )
                )
                count++
            }
        }
        return count
    }
}
