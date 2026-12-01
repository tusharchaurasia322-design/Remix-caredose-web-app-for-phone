package com.example.services

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import com.example.data.model.AlertType
import com.example.data.model.DoseAlertStatus
import com.example.data.model.DoseStatus
import com.example.data.model.TimedReminderStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action.orEmpty()
        val appContext = context.applicationContext
        val doseId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID).orEmpty()
        val medId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID).orEmpty()
        val medName = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME).orEmpty().ifBlank { "Medicine" }
        val dosage = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSAGE).orEmpty()
        val voiceNotePath = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH)
        val isTimed = intent.getBooleanExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, false)
        val timedId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID).orEmpty()
        val notificationId = intent.getIntExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, 0)

        // Stop Foreground Service & notification immediately so audio stops on tap
        runCatching { appContext.stopService(Intent(appContext, ReminderAlarmService::class.java)) }
        if (notificationId != 0) {
            runCatching {
                val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(notificationId)
            }
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = CareDoseRepository(CareDoseDatabase.getInstance(appContext).careDoseDao())
                val alertManager = AlertManager(appContext)
                val now = System.currentTimeMillis()

                if (isTimed && timedId.isNotBlank()) {
                    val reminder = repo.getTimedReminder(timedId)
                    if (reminder != null) {
                        when (action) {
                            ACTION_TAKEN -> {
                                repo.upsertTimedReminder(reminder.copy(status = TimedReminderStatus.TAKEN))
                                reminder.medicineId?.let { linkedMedId ->
                                    repo.getMedicine(linkedMedId)?.let { med ->
                                        if (med.totalStock > 0) {
                                            repo.upsertMedicine(med.copy(totalStock = (med.totalStock - 1).coerceAtLeast(0)))
                                        }
                                    }
                                }
                                EscalationWatchdog.recordQualifyingCheckIn(repo, reminder.patientId, now)
                            }
                            ACTION_NOT_TAKEN -> {
                                repo.upsertTimedReminder(reminder.copy(status = TimedReminderStatus.NOT_TAKEN))
                            }
                            ACTION_SNOOZE -> {
                                val snoozedAt = now + 5L * 60_000L
                                val updated = reminder.copy(
                                    status = TimedReminderStatus.PENDING,
                                    triggerAtMs = snoozedAt
                                )
                                repo.upsertTimedReminder(updated)
                                ReminderAlarmScheduler.scheduleTimedReminderAlarm(appContext, updated, now)
                            }
                            ACTION_DISMISS -> {
                                repo.upsertTimedReminder(reminder.copy(status = TimedReminderStatus.DISMISSED))
                            }
                        }
                    }
                } else if (doseId.isNotBlank()) {
                    val dose = repo.getDose(doseId)
                    if (dose != null) {
                        when (action) {
                            ACTION_TAKEN -> {
                                val wasTaken = dose.status == DoseStatus.CONFIRMED_YES
                                repo.upsertDose(
                                    dose.copy(
                                        status = DoseStatus.CONFIRMED_YES,
                                        confirmedAt = now,
                                        alertStatus = DoseAlertStatus.NOT_APPLICABLE
                                    )
                                )
                                if (!wasTaken) {
                                    repo.getMedicine(dose.medicineId)?.let { med ->
                                        if (med.totalStock > 0) {
                                            repo.upsertMedicine(med.copy(totalStock = (med.totalStock - 1).coerceAtLeast(0)))
                                        }
                                    }
                                }
                                EscalationWatchdog.recordQualifyingCheckIn(repo, dose.patientId, now)
                                for (alert in repo.getAllAlerts()) {
                                    if (alert.doseEventId == dose.id && alert.archivedAt == null) {
                                        alertManager.acknowledgeAlert(repo, alert.id, "notification_taken")
                                    }
                                }
                            }
                            ACTION_NOT_TAKEN -> {
                                val updated = dose.copy(
                                    status = DoseStatus.CONFIRMED_NO,
                                    confirmedAt = now,
                                    alertStatus = DoseAlertStatus.QUEUED
                                )
                                repo.upsertDose(updated)
                                val patient = repo.getPatient(dose.patientId)
                                val med = repo.getMedicine(dose.medicineId)
                                if (patient != null) {
                                    alertManager.dispatchAlert(
                                        repository = repo,
                                        patient = patient,
                                        type = AlertType.DOSE_DECLINED,
                                        details = "${patient.name} tapped Not Taken for ${med?.name ?: medName} (${med?.dosage ?: dosage}).",
                                        doseEventId = updated.id
                                    )
                                }
                            }
                            ACTION_SNOOZE -> {
                                ReminderAlarmScheduler.scheduleSnoozeAlarm(
                                    context = appContext,
                                    doseId = doseId,
                                    medId = medId,
                                    medName = medName,
                                    dosage = dosage,
                                    voiceNotePath = voiceNotePath,
                                    isTimedReminder = false,
                                    timedReminderId = "",
                                    delayMs = 5L * 60_000L
                                )
                            }
                        }
                    } else if (action == ACTION_SNOOZE) {
                        ReminderAlarmScheduler.scheduleSnoozeAlarm(
                            context = appContext,
                            doseId = doseId,
                            medId = medId,
                            medName = medName,
                            dosage = dosage,
                            voiceNotePath = voiceNotePath,
                            isTimedReminder = isTimed,
                            timedReminderId = timedId,
                            delayMs = 5L * 60_000L
                        )
                    }
                }

                // Notify foreground UI (if open) that state changed
                appContext.sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(appContext.packageName))
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TAKEN = "com.example.ACTION_REMINDER_TAKEN"
        const val ACTION_NOT_TAKEN = "com.example.ACTION_REMINDER_NOT_TAKEN"
        const val ACTION_SNOOZE = "com.example.ACTION_REMINDER_SNOOZE"
        const val ACTION_DISMISS = "com.example.ACTION_REMINDER_DISMISS"
        const val ACTION_STATE_CHANGED = "com.example.CARE_DOSE_STATE_CHANGED"
    }
}
