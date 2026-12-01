package com.example.services

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class VoiceNotePlaybackState {
    IDLE,
    RECORDING,
    PLAYING
}

class VoiceNoteRecorderPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeRecordingFile: File? = null
    private var timerJob: Job? = null

    private val _state = MutableStateFlow(VoiceNotePlaybackState.IDLE)
    val state: StateFlow<VoiceNotePlaybackState> = _state.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun startRecording(medicineKey: String): File? {
        stopAll()
        _lastError.value = null
        return try {
            val dir = voiceNotesDir(appContext)
            if (!dir.exists()) dir.mkdirs()
            val safeKey = medicineKey.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "med" }
            val outFile = File(dir, "voice_${safeKey}_${System.currentTimeMillis()}.m4a")

            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setMaxDuration(30_000)
                setOutputFile(outFile.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stopRecording()
                    }
                }
                prepare()
                start()
            }
            recorder = rec
            activeRecordingFile = outFile
            _state.value = VoiceNotePlaybackState.RECORDING
            _elapsedSeconds.value = 0
            timerJob?.cancel()
            timerJob = scope.launch {
                while (_state.value == VoiceNotePlaybackState.RECORDING) {
                    delay(1000L)
                    _elapsedSeconds.value += 1
                }
            }
            outFile
        } catch (t: Throwable) {
            releaseRecorderSafely()
            runCatching { activeRecordingFile?.delete() }
            activeRecordingFile = null
            _state.value = VoiceNotePlaybackState.IDLE
            _lastError.value = t.localizedMessage ?: "Could not start recording on this device."
            null
        }
    }

    fun stopRecording(): String? {
        timerJob?.cancel()
        timerJob = null
        val file = activeRecordingFile
        var succeeded = false
        try {
            recorder?.stop()
            succeeded = file != null && file.exists() && file.length() > 0L
        } catch (t: Throwable) {
            _lastError.value = "Recording was too short or failed."
            runCatching { file?.delete() }
        } finally {
            releaseRecorderSafely()
            activeRecordingFile = null
            _state.value = VoiceNotePlaybackState.IDLE
        }
        return if (succeeded) file?.absolutePath else null
    }

    fun playFile(
        path: String?,
        useAlarmStream: Boolean = false,
        onComplete: () -> Unit = {},
        onFallbackNeeded: (String) -> Unit = {}
    ): Boolean {
        stopAll()
        _lastError.value = null
        if (path.isNullOrBlank()) {
            onFallbackNeeded("No voice note recorded")
            return false
        }
        if (!SecuritySanitizer.isSafeInternalFile(voiceNotesDir(appContext), path)) {
            _lastError.value = "Blocked unsafe voice file path; using spoken TTS instead."
            onFallbackNeeded("Unsafe voice file path")
            return false
        }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            _lastError.value = "Recorded voice file missing; using spoken TTS instead."
            onFallbackNeeded("Voice file missing")
            return false
        }

        return try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(
                            if (useAlarmStream) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA
                        )
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlaybackOnly()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlaybackOnly()
                    _lastError.value = "Could not play recorded clip; using spoken TTS instead."
                    onFallbackNeeded("Playback error")
                    true
                }
                prepare()
                start()
            }
            player = mp
            _state.value = VoiceNotePlaybackState.PLAYING
            true
        } catch (t: Throwable) {
            stopPlaybackOnly()
            _lastError.value = "Playback failed; using spoken TTS instead."
            onFallbackNeeded(t.localizedMessage ?: "Playback exception")
            false
        }
    }

    fun stopPlaybackOnly() {
        try {
            player?.let {
                if (runCatching { it.isPlaying }.getOrDefault(false)) {
                    it.stop()
                }
                it.release()
            }
        } catch (_: Throwable) {
        } finally {
            player = null
            if (_state.value == VoiceNotePlaybackState.PLAYING) {
                _state.value = VoiceNotePlaybackState.IDLE
            }
        }
    }

    fun stopAll() {
        timerJob?.cancel()
        timerJob = null
        releaseRecorderSafely()
        stopPlaybackOnly()
        _state.value = VoiceNotePlaybackState.IDLE
    }

    fun deleteVoiceNote(path: String?) {
        stopPlaybackOnly()
        deleteVoiceNoteFile(path)
    }

    private fun releaseRecorderSafely() {
        try {
            recorder?.reset()
        } catch (_: Throwable) {
        }
        try {
            recorder?.release()
        } catch (_: Throwable) {
        } finally {
            recorder = null
        }
    }

    companion object {
        fun voiceNotesDir(context: Context): File = File(context.applicationContext.filesDir, "voice_notes")

        fun isVoiceNoteAvailable(path: String?): Boolean {
            if (path.isNullOrBlank()) return false
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }

        fun deleteVoiceNoteFile(path: String?) {
            if (path.isNullOrBlank()) return
            runCatching {
                val f = File(path)
                val parent = f.canonicalFile.parentFile
                if (parent?.name == "voice_notes" && f.exists()) {
                    f.delete()
                }
            }
        }
    }
}
