package com.example

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.services.ReminderActionReceiver
import com.example.services.ReminderAlarmScheduler
import com.example.services.SoundAndSpeechEngine
import com.example.services.VoiceNoteRecorderPlayer
import com.example.ui.theme.CareDoseTheme

class ReminderAlertActivity : ComponentActivity() {

    private var soundEngine: SoundAndSpeechEngine? = null
    private var voicePlayer: VoiceNoteRecorderPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val doseId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID).orEmpty()
        val medId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_ID).orEmpty()
        val medName = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_MEDICINE_NAME).orEmpty().ifBlank { "Medicine" }
        val dosage = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSAGE).orEmpty()
        val voiceNotePath = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_VOICE_NOTE_PATH)
        val isTimed = intent?.getBooleanExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, false) ?: false
        val timedId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID).orEmpty()
        val notifId = intent?.getIntExtra(ReminderAlarmScheduler.EXTRA_NOTIFICATION_ID, 0) ?: 0

        soundEngine = SoundAndSpeechEngine(this)
        voicePlayer = VoiceNoteRecorderPlayer(this)

        fun dispatchAction(action: String) {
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
            finish()
        }

        fun replayAudio() {
            val spoken = if (dosage.isNotBlank()) "Time to take $medName, $dosage." else "Time to take $medName."
            val player = voicePlayer
            if (player == null) {
                soundEngine?.speak(spoken, enabled = true)
            } else {
                player.playFile(
                    path = voiceNotePath,
                    useAlarmStream = true,
                    onFallbackNeeded = {
                        soundEngine?.speak(spoken, enabled = true)
                    }
                )
            }
        }

        setContent {
            CareDoseTheme {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp)
                                .testTag("lockscreen_reminder_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isTimed) "CAREDOSE REMINDER" else "TIME FOR MEDICINE",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.Filled.Medication,
                                    contentDescription = medName,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )

                                Text(
                                    text = medName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (dosage.isNotBlank()) {
                                    Text(
                                        text = dosage,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Button(
                                    onClick = { dispatchAction(ReminderActionReceiver.ACTION_TAKEN) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .testTag("lockscreen_taken_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Taken", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { dispatchAction(ReminderActionReceiver.ACTION_NOT_TAKEN) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("lockscreen_not_taken_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Not Taken", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { replayAudio() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("lockscreen_replay_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Replay")
                                    }
                                    OutlinedButton(
                                        onClick = { dispatchAction(ReminderActionReceiver.ACTION_SNOOZE) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("lockscreen_snooze_button")
                                    ) {
                                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Snooze 5m")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { voicePlayer?.stopAll() }
        runCatching { soundEngine?.shutdown() }
        super.onDestroy()
    }
}
