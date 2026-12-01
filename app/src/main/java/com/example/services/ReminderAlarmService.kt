package com.example.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.ReminderAlertActivity
import java.util.Locale

/**
 * Short-lived mediaPlayback Foreground Service for reliable medication alarm audio,
 * high-priority lock-screen full-screen intent notification, and optional WindowManager overlay.
 */
class ReminderAlarmService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var voicePlayer: VoiceNoteRecorderPlayer? = null
    private var soundEngine: SoundAndSpeechEngine? = null
    private var tts: TextToSpeech? = null
    private var overlayView: View? = null
    private var windowManager: WindowManager? = null
    private val autoStopRunnable = Runnable { detachAndStopSelf() }

    private fun detachAndStopSelf() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH) }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacks(autoStopRunnable)
        stopActiveAudio()
        removeOverlay()

        val doseId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID).orEmpty()
        val medId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID).orEmpty()
        val medName = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME).orEmpty().ifBlank { "Medicine" }
        val dosage = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSAGE).orEmpty()
        val voiceNotePath = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH)
        val isTimed = intent?.getBooleanExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, false) ?: false
        val timedId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID).orEmpty()
        val reminderType = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_TYPE).orEmpty()
        val earlyMinutes = intent?.getIntExtra(ReminderAlarmScheduler.EXTRA_EARLY_MINUTES, 0) ?: 0

        val notifId = ((doseId.ifBlank { timedId.ifBlank { medName } }) + "_ALARM").hashCode().let {
            if (it == 0) 9042 else it
        }

        ensureAlarmNotificationChannel(this)

        val notification = buildAlarmNotification(
            notifId = notifId,
            doseId = doseId,
            medId = medId,
            medName = medName,
            dosage = dosage,
            voiceNotePath = voiceNotePath,
            isTimedReminder = isTimed,
            timedReminderId = timedId,
            reminderType = reminderType,
            earlyMinutes = earlyMinutes
        )

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, notifId, notification, fgType)

        // Play custom voice recording if present & readable; otherwise fall back to TTS / chime
        playReminderAudio(medName, dosage, voiceNotePath)

        // Optional Display-Over-Other-Apps floating pop-up when user granted overlay permission
        if (runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)) {
            showOverlayPopup(
                notifId = notifId,
                doseId = doseId,
                medId = medId,
                medName = medName,
                dosage = dosage,
                voiceNotePath = voiceNotePath,
                isTimed = isTimed,
                timedId = timedId
            )
        }

        // Keep Foreground Service brief (max 25s) while leaving the notification visible until user acts
        handler.postDelayed(autoStopRunnable, 25_000L)
        return START_NOT_STICKY
    }

    private fun buildAlarmNotification(
        notifId: Int,
        doseId: String,
        medId: String,
        medName: String,
        dosage: String,
        voiceNotePath: String?,
        isTimedReminder: Boolean,
        timedReminderId: String,
        reminderType: String,
        earlyMinutes: Int
    ): Notification {
        val title = if (isTimedReminder) {
            "Reminder: $medName"
        } else {
            when (reminderType) {
                DoseReminderType.EARLY.name -> "Upcoming in $earlyMinutes min: $medName"
                DoseReminderType.ONE_MIN.name -> "1 minute left: $medName"
                else -> "Time to take $medName"
            }
        }
        val body = buildString {
            append(medName)
            if (dosage.isNotBlank()) append(" • $dosage")
            append(" — Tap Taken, Not Taken, or Snooze.")
        }

        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)

        fun actionPendingIntent(action: String, codeOffset: Int): PendingIntent {
            val actionIntent = Intent(this, ReminderActionReceiver::class.java).apply {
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
            return PendingIntent.getBroadcast(this, notifId + codeOffset, actionIntent, piFlags)
        }

        val alertActivityIntent = Intent(this, ReminderAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME, medName)
            putExtra(ReminderAlarmScheduler.EXTRA_DOSAGE, dosage)
            putExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH, voiceNotePath.orEmpty())
            putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimedReminder)
            putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedReminderId)
            putExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, notifId)
        }
        val fullScreenPi = PendingIntent.getActivity(this, notifId + 10, alertActivityIntent, piFlags)

        val mainOpenIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
            putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
            putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimedReminder)
            putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedReminderId)
        }
        val contentPi = PendingIntent.getActivity(this, notifId + 11, mainOpenIntent, piFlags)

        return NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(longArrayOf(0, 320, 160, 320))
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentPi)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, "Taken", actionPendingIntent(ReminderActionReceiver.ACTION_TAKEN, 1))
            .addAction(0, "Not Taken", actionPendingIntent(ReminderActionReceiver.ACTION_NOT_TAKEN, 2))
            .addAction(0, "Snooze", actionPendingIntent(ReminderActionReceiver.ACTION_SNOOZE, 3))
            .build()
    }

    private fun playReminderAudio(medName: String, dosage: String, voiceNotePath: String?) {
        val se = SoundAndSpeechEngine(this).also { soundEngine = it }
        se.vibrate()

        val player = VoiceNoteRecorderPlayer(this).also { voicePlayer = it }
        val startedVoiceNote = player.playFile(
            path = voiceNotePath,
            useAlarmStream = true,
            onComplete = {
                handler.postDelayed({ detachAndStopSelf() }, 2000L)
            },
            onFallbackNeeded = {
                speakAlarmTtsFallback(medName, dosage)
            }
        )
        if (!startedVoiceNote) {
            se.playReminderChime()
        }
    }

    private fun speakAlarmTtsFallback(medName: String, dosage: String) {
        val text = buildString {
            append("Time to take ")
            append(medName)
            if (dosage.isNotBlank()) {
                append(", ")
                append(dosage)
            }
            append(".")
        }
        runCatching {
            tts?.shutdown()
            tts = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        tts?.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        tts?.setLanguage(Locale.getDefault())
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) {
                                handler.postDelayed({ detachAndStopSelf() }, 1800L)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                handler.postDelayed({ detachAndStopSelf() }, 1200L)
                            }
                        })
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alarm_tts_${System.currentTimeMillis()}")
                    }
                } else {
                    handler.postDelayed({ detachAndStopSelf() }, 2000L)
                }
            }
        }
    }

    private fun showOverlayPopup(
        notifId: Int,
        doseId: String,
        medId: String,
        medName: String,
        dosage: String,
        voiceNotePath: String?,
        isTimed: Boolean,
        timedId: String
    ) {
        runCatching {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
            windowManager = wm
            val lpType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val density = resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#0F172A"))
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }

            val header = TextView(this).apply {
                text = "CAREDOSE REMINDER"
                setTextColor(Color.parseColor("#5EEAD4"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
            }
            val title = TextView(this).apply {
                text = if (dosage.isNotBlank()) "$medName • $dosage" else medName
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(4), 0, dp(10))
            }
            val buttonRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            fun dispatchOverlayAction(action: String) {
                val actionIntent = Intent(this, ReminderActionReceiver::class.java).apply {
                    this.action = action
                    putExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID, doseId)
                    putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID, medId)
                    putExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME, medName)
                    putExtra(ReminderAlarmScheduler.EXTRA_DOSAGE, dosage)
                    putExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH, voiceNotePath.orEmpty())
                    putExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, isTimed)
                    putExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID, timedId)
                    putExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, notifId)
                }
                sendBroadcast(actionIntent)
                removeOverlay()
            }

            val takenBtn = Button(this).apply {
                text = "Taken"
                setBackgroundColor(Color.parseColor("#047857"))
                setTextColor(Color.WHITE)
                minimumHeight = dp(48)
                setOnClickListener { dispatchOverlayAction(ReminderActionReceiver.ACTION_TAKEN) }
            }
            val notTakenBtn = Button(this).apply {
                text = "Not Taken"
                setBackgroundColor(Color.parseColor("#BE123C"))
                setTextColor(Color.WHITE)
                minimumHeight = dp(48)
                setOnClickListener { dispatchOverlayAction(ReminderActionReceiver.ACTION_NOT_TAKEN) }
            }
            val snoozeBtn = Button(this).apply {
                text = "Snooze"
                setBackgroundColor(Color.parseColor("#334155"))
                setTextColor(Color.WHITE)
                minimumHeight = dp(48)
                setOnClickListener { dispatchOverlayAction(ReminderActionReceiver.ACTION_SNOOZE) }
            }

            val btnParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
            buttonRow.addView(takenBtn, btnParams)
            buttonRow.addView(notTakenBtn, btnParams)
            buttonRow.addView(snoozeBtn, btnParams)

            container.addView(header)
            container.addView(title)
            container.addView(buttonRow)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                lpType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(42)
            }
            wm.addView(container, params)
            overlayView = container
        }
    }

    private fun removeOverlay() {
        runCatching {
            overlayView?.let { v -> windowManager?.removeViewImmediate(v) }
        }
        overlayView = null
    }

    private fun stopActiveAudio() {
        runCatching { voicePlayer?.stopAll() }
        voicePlayer = null
        runCatching { soundEngine?.shutdown() }
        soundEngine = null
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoStopRunnable)
        removeOverlay()
        stopActiveAudio()
        super.onDestroy()
    }

    companion object {
        const val ALARM_CHANNEL_ID = "caredose_alarm_channel"

        fun ensureAlarmNotificationChannel(context: Context) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                    val channel = NotificationChannel(
                        ALARM_CHANNEL_ID,
                        "CareDose Medication Alarms",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "High-priority lock-screen and foreground alarm notifications for due medications"
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                        enableVibration(true)
                        vibrationPattern = longArrayOf(0, 320, 160, 320)
                        setBypassDnd(true)
                        // Audio is played cleanly by ReminderAlarmService (custom voice note or TTS fallback)
                        setSound(
                            null,
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }
}
