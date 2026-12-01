package com.example.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.Medicine
import com.example.data.model.TimedReminder
import com.example.data.model.TimedReminderStatus

object ReminderAlarmScheduler {

    const val EXTRA_DOSE_ID = "extra_dose_id"
    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_MEDICINE_NAME = "extra_medicine_name"
    const val EXTRA_DOSAGE = "extra_dosage"
    const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
    const val EXTRA_REMINDER_KEY = "extra_reminder_key"
    const val EXTRA_EARLY_MINUTES = "extra_early_minutes"
    const val EXTRA_VOICE_NOTE_PATH = "extra_voice_note_path"
    const val EXTRA_IS_TIMED_REMINDER = "extra_is_timed_reminder"
    const val EXTRA_TIMED_REMINDER_ID = "extra_timed_reminder_id"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    fun scheduleAllUpcomingAlarms(
        context: Context,
        medicines: List<Medicine>,
        doses: List<DoseEvent>,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val medMap = medicines.associateBy { it.id }
        for (dose in doses) {
            if (dose.status != DoseStatus.PENDING) continue
            val med = medMap[dose.medicineId] ?: continue
            if (!med.isActive) continue
            scheduleDoseAlarms(context, med, dose, nowMs)
        }
    }

    fun scheduleAllTimedReminders(
        context: Context,
        reminders: List<TimedReminder>,
        nowMs: Long = System.currentTimeMillis()
    ) {
        for (reminder in reminders) {
            if (reminder.status == TimedReminderStatus.PENDING || reminder.status == TimedReminderStatus.SNOOZED) {
                if (reminder.triggerAtMs > nowMs - 60_000L) {
                    scheduleTimedReminderAlarm(context, reminder, nowMs)
                }
            }
        }
    }

    fun scheduleTimedReminderAlarm(
        context: Context,
        reminder: TimedReminder,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (reminder.status != TimedReminderStatus.PENDING && reminder.status != TimedReminderStatus.SNOOZED) {
            return
        }
        val triggerAt = maxOf(reminder.triggerAtMs, nowMs + 1_000L)
        val reminderKey = "timed_${reminder.id}"
        scheduleBroadcastAlarm(
            context = context,
            triggerAtMs = triggerAt,
            requestCode = reminderKey.hashCode(),
            doseId = "",
            medId = reminder.medicineId.orEmpty(),
            medName = reminder.medicineName,
            dosage = reminder.dosage,
            type = DoseReminderType.DUE,
            reminderKey = reminderKey,
            earlyMinutes = 0,
            voiceNotePath = reminder.voiceNotePath,
            isTimedReminder = true,
            timedReminderId = reminder.id
        )
    }

    fun cancelTimedReminderAlarm(context: Context, reminderId: String) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val reminderKey = "timed_$reminderId"
            val intent = Intent(context, ReminderAlarmReceiver::class.java)
            val flags = PendingIntent.FLAG_NO_CREATE or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            val pi = PendingIntent.getBroadcast(context, reminderKey.hashCode(), intent, flags)
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun scheduleSnoozeAlarm(
        context: Context,
        doseId: String,
        medId: String,
        medName: String,
        dosage: String,
        voiceNotePath: String?,
        isTimedReminder: Boolean,
        timedReminderId: String,
        delayMs: Long = 5L * 60_000L
    ) {
        val triggerAt = System.currentTimeMillis() + delayMs
        val key = if (isTimedReminder && timedReminderId.isNotBlank()) {
            "snooze_timed_$timedReminderId"
        } else {
            "snooze_dose_${doseId.ifBlank { medName }}"
        }
        scheduleBroadcastAlarm(
            context = context,
            triggerAtMs = triggerAt,
            requestCode = key.hashCode(),
            doseId = doseId,
            medId = medId,
            medName = medName,
            dosage = dosage,
            type = DoseReminderType.DUE,
            reminderKey = "", // Allow snooze alarms to re-fire even if DUE fired before
            earlyMinutes = 0,
            voiceNotePath = voiceNotePath,
            isTimedReminder = isTimedReminder,
            timedReminderId = timedReminderId
        )
    }

    fun scheduleDoseAlarms(
        context: Context,
        med: Medicine,
        dose: DoseEvent,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val earlyMinutes = (med.reminderMinutesBefore ?: 0).coerceAtLeast(0)
        if (earlyMinutes > 0) {
            val earlyAt = dose.scheduledTime - earlyMinutes.toLong() * 60_000L
            if (earlyAt > nowMs) {
                scheduleSingleAlarm(
                    context = context,
                    triggerAtMs = earlyAt,
                    med = med,
                    dose = dose,
                    type = DoseReminderType.EARLY,
                    earlyMinutes = earlyMinutes
                )
            }
        }

        val oneMinAt = dose.scheduledTime - EarlyReminderScheduler.ONE_MIN_BEFORE_MS
        if (oneMinAt > nowMs) {
            scheduleSingleAlarm(
                context = context,
                triggerAtMs = oneMinAt,
                med = med,
                dose = dose,
                type = DoseReminderType.ONE_MIN,
                earlyMinutes = 1
            )
        }

        if (dose.scheduledTime > nowMs) {
            scheduleSingleAlarm(
                context = context,
                triggerAtMs = dose.scheduledTime,
                med = med,
                dose = dose,
                type = DoseReminderType.DUE,
                earlyMinutes = 0
            )
        }
    }

    private fun scheduleSingleAlarm(
        context: Context,
        triggerAtMs: Long,
        med: Medicine,
        dose: DoseEvent,
        type: DoseReminderType,
        earlyMinutes: Int
    ) {
        val reminderKey = EarlyReminderScheduler.buildReminderKey(med.id, dose.scheduledTime, type)
        scheduleBroadcastAlarm(
            context = context,
            triggerAtMs = triggerAtMs,
            requestCode = reminderKey.hashCode(),
            doseId = dose.id,
            medId = med.id,
            medName = med.name,
            dosage = med.dosage,
            type = type,
            reminderKey = reminderKey,
            earlyMinutes = earlyMinutes,
            voiceNotePath = med.voiceNotePath,
            isTimedReminder = false,
            timedReminderId = ""
        )
    }

    private fun scheduleBroadcastAlarm(
        context: Context,
        triggerAtMs: Long,
        requestCode: Int,
        doseId: String,
        medId: String,
        medName: String,
        dosage: String,
        type: DoseReminderType,
        reminderKey: String,
        earlyMinutes: Int,
        voiceNotePath: String?,
        isTimedReminder: Boolean,
        timedReminderId: String
    ) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                putExtra(EXTRA_DOSE_ID, doseId)
                putExtra(EXTRA_MEDICINE_ID, medId)
                putExtra(EXTRA_MEDICINE_NAME, medName)
                putExtra(EXTRA_DOSAGE, dosage)
                putExtra(EXTRA_REMINDER_TYPE, type.name)
                putExtra(EXTRA_REMINDER_KEY, reminderKey)
                putExtra(EXTRA_EARLY_MINUTES, earlyMinutes)
                putExtra(EXTRA_VOICE_NOTE_PATH, voiceNotePath.orEmpty())
                putExtra(EXTRA_IS_TIMED_REMINDER, isTimedReminder)
                putExtra(EXTRA_TIMED_REMINDER_ID, timedReminderId)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            val pi = PendingIntent.getBroadcast(context, requestCode, intent, flags)

            val canExact = runCatching { AlarmManagerCompat.canScheduleExactAlarms(am) }.getOrDefault(false)
            if (canExact) {
                try {
                    AlarmManagerCompat.setExactAndAllowWhileIdle(am, AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                    return
                } catch (_: SecurityException) {
                    // Fall through to inexact allow-while-idle
                }
            }
            AlarmManagerCompat.setAndAllowWhileIdle(am, AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } catch (_: Throwable) {
            // Do not crash if alarm limit or platform restriction occurs
        }
    }
}
