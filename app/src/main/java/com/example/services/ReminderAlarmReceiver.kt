package com.example.services

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AccessibilityPreferencesStore
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import com.example.data.model.DoseStatus
import com.example.data.model.TimedReminderStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val doseId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID).orEmpty()
        val medId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID).orEmpty()
        val medName = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME).orEmpty().ifBlank { "Medicine" }
        val dosage = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSAGE).orEmpty()
        val typeName = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_TYPE).orEmpty().ifBlank {
            DoseReminderType.DUE.name
        }
        val reminderKey = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_KEY).orEmpty()
        val earlyMinutes = intent.getIntExtra(ReminderAlarmScheduler.EXTRA_EARLY_MINUTES, 0)
        val voiceNotePathExtra = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH)
        val isTimedReminder = intent.getBooleanExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, false)
        val timedReminderId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID).orEmpty()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val prefs = AccessibilityPreferencesStore(appContext)
                if (reminderKey.isNotBlank() && reminderKey in prefs.getFiredReminderKeys()) {
                    return@launch
                }

                val repo = CareDoseRepository(CareDoseDatabase.getInstance(appContext).careDoseDao())
                var resolvedVoiceNotePath = voiceNotePathExtra

                if (isTimedReminder && timedReminderId.isNotBlank()) {
                    val reminder = repo.getTimedReminder(timedReminderId)
                    if (reminder != null) {
                        if (reminder.status != TimedReminderStatus.PENDING && reminder.status != TimedReminderStatus.SNOOZED) {
                            return@launch
                        }
                        if (resolvedVoiceNotePath.isNullOrBlank()) {
                            resolvedVoiceNotePath = reminder.voiceNotePath
                                ?: reminder.medicineId?.let { repo.getMedicine(it)?.voiceNotePath }
                        }
                    }
                } else if (doseId.isNotBlank()) {
                    val dose = repo.getDose(doseId)
                    if (dose != null && dose.status != DoseStatus.PENDING) {
                        return@launch
                    }
                    if (resolvedVoiceNotePath.isNullOrBlank() && medId.isNotBlank()) {
                        resolvedVoiceNotePath = repo.getMedicine(medId)?.voiceNotePath
                    }
                }

                if (reminderKey.isNotBlank()) {
                    prefs.markReminderKeysFired(listOf(reminderKey))
                }

                val isDueOrTimed = isTimedReminder || typeName == DoseReminderType.DUE.name
                if (isDueOrTimed) {
                    val startedFgs = runCatching {
                        val svcIntent = Intent(appContext, ReminderAlarmService::class.java).apply {
                            putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
                            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
                            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME, medName)
                            putExtra(ReminderAlarmScheduler.EXTRA_DOSAGE, dosage)
                            putExtra(ReminderAlarmScheduler.EXTRA_REMINDER_TYPE, typeName)
                            putExtra(ReminderAlarmScheduler.EXTRA_EARLY_MINUTES, earlyMinutes)
                            putExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH, resolvedVoiceNotePath.orEmpty())
                            putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimedReminder)
                            putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedReminderId)
                        }
                        ContextCompat.startForegroundService(appContext, svcIntent)
                        true
                    }.getOrDefault(false)

                    if (!startedFgs) {
                        postDoseNotificationWithActions(
                            context = appContext,
                            doseId = doseId,
                            medId = medId,
                            medName = medName,
                            dosage = dosage,
                            typeName = typeName,
                            earlyMinutes = earlyMinutes,
                            voiceNotePath = resolvedVoiceNotePath,
                            isTimedReminder = isTimedReminder,
                            timedReminderId = timedReminderId
                        )
                    }
                } else {
                    postDoseNotificationWithActions(
                        context = appContext,
                        doseId = doseId,
                        medId = medId,
                        medName = medName,
                        dosage = dosage,
                        typeName = typeName,
                        earlyMinutes = earlyMinutes,
                        voiceNotePath = resolvedVoiceNotePath,
                        isTimedReminder = false,
                        timedReminderId = ""
                    )
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postDoseNotificationWithActions(
        context: Context,
        doseId: String,
        medId: String,
        medName: String,
        dosage: String,
        typeName: String,
        earlyMinutes: Int,
        voiceNotePath: String?,
        isTimedReminder: Boolean,
        timedReminderId: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val alertManager = AlertManager(context)
        alertManager.createNotificationChannel()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return

        val title = if (isTimedReminder) {
            "Reminder: $medName"
        } else {
            when (typeName) {
                DoseReminderType.EARLY.name -> "Upcoming in $earlyMinutes min: $medName"
                DoseReminderType.ONE_MIN.name -> "1 minute left: $medName"
                else -> "Time to take $medName"
            }
        }
        val body = buildString {
            append(medName)
            if (dosage.isNotBlank()) append(" ($dosage)")
            append(" — Tap Taken, Not Taken, or Snooze.")
        }

        val notifId = ((doseId.ifBlank { timedReminderId.ifBlank { medName } }) + "_" + typeName).hashCode().let {
            if (it == 0) 9043 else it
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)

        fun actionPi(action: String, offset: Int): PendingIntent {
            val actionIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                this.action = action
                putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
                putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
                putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME, medName)
                putExtra(ReminderAlarmScheduler.EXTRA_DOSAGE, dosage)
                putExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH, voiceNotePath.orEmpty())
                putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimedReminder)
                putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedReminderId)
                putExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, notifId)
            }
            return PendingIntent.getBroadcast(context, notifId + offset, actionIntent, piFlags)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
            putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimedReminder)
            putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedReminderId)
        }
        val openPendingIntent = PendingIntent.getActivity(context, notifId + 11, openIntent, piFlags)

        val notification = NotificationCompat.Builder(context, AlertManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(0, 280, 140, 280))
            .setAutoCancel(true)
            .setOngoing(isTimedReminder || typeName == DoseReminderType.DUE.name)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Taken", actionPi(ReminderActionReceiver.ACTION_TAKEN, 1))
            .addAction(0, "Not Taken", actionPi(ReminderActionReceiver.ACTION_NOT_TAKEN, 2))
            .addAction(0, "Snooze", actionPi(ReminderActionReceiver.ACTION_SNOOZE, 3))
            .build()

        nm.notify(notifId, notification)
    }
}
