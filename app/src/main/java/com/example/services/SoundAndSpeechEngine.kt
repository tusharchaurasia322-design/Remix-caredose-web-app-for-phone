package com.example.services

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

data class TtsVoiceOption(
    val id: String,
    val displayLabel: String,
    val languageTag: String,
    val isOffline: Boolean
)

data class CaptionState(
    val text: String = "",
    val heardText: String = "",
    val speakerLabel: String = "",
    val isSpeaking: Boolean = false,
    val isVisible: Boolean = false
)

class SoundAndSpeechEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _captionState = MutableStateFlow(CaptionState())
    val captionState: StateFlow<CaptionState> = _captionState.asStateFlow()

    private val _ttsSupported = MutableStateFlow(true)
    val ttsSupported: StateFlow<Boolean> = _ttsSupported.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var cachedVoices: List<Voice> = emptyList()
    private var pendingSpeech: PendingSpeechRequest? = null
    @Volatile
    private var activeTrack: AudioTrack? = null
    @Volatile
    private var isPlayingChime: Boolean = false
    @Volatile
    private var lastAudioStoppedAtMs: Long = 0L

    private data class PendingSpeechRequest(
        val text: String,
        val lang: String,
        val rate: Float,
        val voiceName: String,
        val heardText: String,
        val speakerLabel: String
    )

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    refreshAvailableVoices()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _captionState.value = _captionState.value.copy(isSpeaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            lastAudioStoppedAtMs = System.currentTimeMillis()
                            _captionState.value = _captionState.value.copy(isSpeaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            lastAudioStoppedAtMs = System.currentTimeMillis()
                            _captionState.value = _captionState.value.copy(isSpeaking = false)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            lastAudioStoppedAtMs = System.currentTimeMillis()
                            _captionState.value = _captionState.value.copy(isSpeaking = false)
                        }
                    })
                    pendingSpeech?.let { req ->
                        pendingSpeech = null
                        speak(
                            text = req.text,
                            enabled = true,
                            speechLangCode = req.lang,
                            rate = req.rate,
                            voiceName = req.voiceName,
                            heardText = req.heardText,
                            speakerLabel = req.speakerLabel
                        )
                    }
                }
            }
        }
    }

    fun refreshAvailableVoices() {
        try {
            val rawVoices = tts?.voices.orEmpty()
                .filter { v -> !v.name.isNullOrBlank() && v.locale != null }
                .sortedWith(compareBy<Voice> { it.locale.language }.thenBy { it.isNetworkConnectionRequired }.thenBy { it.name })
            cachedVoices = rawVoices
            _availableVoices.value = rawVoices.map { voice ->
                val langLabel = voice.locale.getDisplayName(Locale.getDefault())
                val networkTag = if (voice.isNetworkConnectionRequired) "Network" else "Offline"
                val shortCode = voice.name.substringAfterLast("#").substringAfterLast("-").take(14)
                TtsVoiceOption(
                    id = voice.name,
                    displayLabel = "$langLabel ($shortCode • $networkTag)",
                    languageTag = voice.locale.toLanguageTag(),
                    isOffline = !voice.isNetworkConnectionRequired
                )
            }
        } catch (_: Throwable) {
            cachedVoices = emptyList()
        }
    }

    fun playReminderChime() {
        scope.launch {
            playToneSequence(
                listOf(
                    ToneStep(523.25, 160, 0.35),
                    ToneStep(659.25, 220, 0.35)
                )
            )
        }
    }

    fun playAlertChime() {
        scope.launch {
            playToneSequence(
                listOf(
                    ToneStep(880.0, 150, 0.45),
                    ToneStep(0.0, 70, 0.0),
                    ToneStep(880.0, 150, 0.45),
                    ToneStep(0.0, 70, 0.0),
                    ToneStep(987.77, 240, 0.45)
                )
            )
        }
    }

    fun playSuccessChime() {
        scope.launch {
            playToneSequence(
                listOf(
                    ToneStep(523.25, 110, 0.3),
                    ToneStep(659.25, 110, 0.3),
                    ToneStep(783.99, 220, 0.35)
                )
            )
        }
    }

    fun vibrate(pattern: LongArray = longArrayOf(0, 220, 120, 220)) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Throwable) {
            // Vibrator hardware may be absent or restricted
        }
    }

    fun speak(
        text: String,
        enabled: Boolean = true,
        speechLangCode: String = "en-US",
        rate: Float = 0.85f,
        voiceName: String = "",
        heardText: String = "",
        speakerLabel: String = ""
    ) {
        val cleaned = cleanTextForSpeech(text)
        val cleanedHeard = cleanTextForSpeech(heardText)
        if (cleaned.isBlank() && cleanedHeard.isBlank()) return

        _captionState.value = CaptionState(
            text = cleaned,
            heardText = cleanedHeard,
            speakerLabel = speakerLabel.trim(),
            isSpeaking = true,
            isVisible = true
        )

        if (!enabled) {
            _captionState.value = _captionState.value.copy(isSpeaking = false)
            scope.launch {
                delay(5500)
                if (_captionState.value.text == cleaned) {
                    _captionState.value = _captionState.value.copy(isSpeaking = false, isVisible = false)
                }
            }
            return
        }

        if (!ttsReady || tts == null) {
            pendingSpeech = PendingSpeechRequest(cleaned, speechLangCode, rate, voiceName, cleanedHeard, speakerLabel)
            _captionState.value = _captionState.value.copy(isSpeaking = false)
            scope.launch {
                delay(5500)
                if (_captionState.value.text == cleaned) {
                    _captionState.value = _captionState.value.copy(isSpeaking = false, isVisible = false)
                }
            }
            return
        }

        var speakDispatched = false
        try {
            val chosenVoice = if (voiceName.isNotBlank()) {
                cachedVoices.firstOrNull { it.name == voiceName }
                    ?: tts?.voices?.firstOrNull { it.name == voiceName }
            } else null

            if (chosenVoice != null) {
                tts?.voice = chosenVoice
                _ttsSupported.value = true
            } else {
                val locale = Locale.forLanguageTag(speechLangCode)
                val langResult = tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                val supported = langResult != TextToSpeech.LANG_MISSING_DATA &&
                    langResult != TextToSpeech.LANG_NOT_SUPPORTED
                _ttsSupported.value = supported
                if (!supported) {
                    tts?.setLanguage(Locale.ENGLISH)
                }
            }
            tts?.setSpeechRate(rate.coerceIn(0.5f, 1.5f))
            val status = tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "cd_${System.currentTimeMillis()}")
            speakDispatched = (status == TextToSpeech.SUCCESS)
        } catch (_: Throwable) {
            speakDispatched = false
        } finally {
            if (!speakDispatched) {
                _captionState.value = _captionState.value.copy(isSpeaking = false)
            }
            scope.launch {
                delay(7500)
                if (_captionState.value.text == cleaned) {
                    _captionState.value = _captionState.value.copy(isSpeaking = false, isVisible = false)
                }
            }
        }
    }

    fun showCaptionOnly(heardText: String, replyText: String, speakerLabel: String = "") {
        val cleaned = cleanTextForSpeech(replyText)
        val cleanedHeard = cleanTextForSpeech(heardText)
        _captionState.value = CaptionState(
            text = cleaned,
            heardText = cleanedHeard,
            speakerLabel = speakerLabel.trim(),
            isSpeaking = false,
            isVisible = true
        )
        scope.launch {
            delay(6500)
            if (_captionState.value.text == cleaned && _captionState.value.heardText == cleanedHeard) {
                _captionState.value = _captionState.value.copy(isVisible = false)
            }
        }
    }

    fun isCurrentlySpeaking(): Boolean = _captionState.value.isSpeaking || isPlayingChime

    suspend fun awaitSpeechFinished(maxWaitMs: Long = 6500L) {
        val deadline = System.currentTimeMillis() + maxWaitMs
        delay(120L)
        while ((_captionState.value.isSpeaking || isPlayingChime || tts?.isSpeaking == true) &&
            System.currentTimeMillis() < deadline
        ) {
            delay(80L)
        }
        // Leave clean acoustic tail so device speaker echo does not feed into SpeechRecognizer
        val sinceStop = System.currentTimeMillis() - lastAudioStoppedAtMs
        if (sinceStop < 360L) {
            delay(360L - sinceStop.coerceAtLeast(0L))
        }
    }

    fun stopSpeech() {
        try {
            pendingSpeech = null
            tts?.stop()
        } catch (_: Throwable) {
        } finally {
            lastAudioStoppedAtMs = System.currentTimeMillis()
            _captionState.value = _captionState.value.copy(isSpeaking = false, isVisible = false)
        }
    }

    fun stopSpeechAndAudio() {
        stopSpeech()
        try {
            activeTrack?.let { tr ->
                runCatching { tr.pause() }
                runCatching { tr.flush() }
                runCatching { tr.stop() }
                runCatching { tr.release() }
            }
        } catch (_: Throwable) {
        } finally {
            activeTrack = null
            isPlayingChime = false
            lastAudioStoppedAtMs = System.currentTimeMillis()
        }
    }

    fun shutdown() {
        try {
            stopSpeechAndAudio()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
            ttsReady = false
            _captionState.value = _captionState.value.copy(isSpeaking = false, isVisible = false)
        }
    }

    private data class ToneStep(val freqHz: Double, val durationMs: Int, val amplitude: Double)

    private fun playToneSequence(steps: List<ToneStep>) {
        runCatching {
            val sampleRate = 22050
            val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
            if (totalSamples <= 0) return

            val buffer = ShortArray(totalSamples)
            var cursor = 0
            for (step in steps) {
                val count = (sampleRate * step.durationMs) / 1000
                if (step.freqHz <= 0.0 || step.amplitude <= 0.0) {
                    cursor += count
                    continue
                }
                val fadeSamples = minOf(count / 6, 180)
                for (i in 0 until count) {
                    val env = when {
                        fadeSamples > 0 && i < fadeSamples -> i.toDouble() / fadeSamples
                        fadeSamples > 0 && i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * step.freqHz * i / sampleRate
                    val sample = sin(angle) * step.amplitude * env * Short.MAX_VALUE
                    buffer[cursor + i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                cursor += count
            }

            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(buffer.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(maxOf(minBufBytes, buffer.size * 2))
                .build()

            isPlayingChime = true
            activeTrack = track
            track.write(buffer, 0, buffer.size)
            track.play()
            val totalMs = steps.sumOf { it.durationMs }.toLong()
            Thread.sleep(totalMs + 60)
            runCatching { track.stop() }
            runCatching { track.release() }
        }.also {
            activeTrack = null
            isPlayingChime = false
            lastAudioStoppedAtMs = System.currentTimeMillis()
        }
    }

    companion object {
        fun cleanTextForSpeech(raw: String): String {
            return raw
                .replace(Regex("[*_#`~]"), "")
                .replace("—", ", ")
                .replace("–", ", ")
                .replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
