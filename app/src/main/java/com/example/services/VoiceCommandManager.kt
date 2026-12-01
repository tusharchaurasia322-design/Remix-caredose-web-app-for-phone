package com.example.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

enum class VoiceListenStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    MATCHED,
    UNRECOGNIZED,
    UNAVAILABLE,
    PERMISSION_DENIED,
    ERROR
}

data class VoiceMatchResult(
    val matched: Boolean,
    val normalized: String
)

/**
 * Tap-to-talk SpeechRecognizer controller.
 * - Strictly single-shot on user tap (no background/continuous wake-word loop).
 * - Guards every callback with a monotonic session ID so stale binder callbacks never leak or overlap.
 * - Releases SpeechRecognizer cleanly on main thread before starting a new session.
 */
class VoiceCommandManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionSeq = AtomicLong(0L)

    private var recognizer: SpeechRecognizer? = null
    private var launchDelayRunnable: Runnable? = null
    private var commandTimeoutRunnable: Runnable? = null
    private var endOfSpeechGuardRunnable: Runnable? = null
    private var sessionActive = false
    private var activeSessionId = 0L
    private var activeLangCode: String = "en-US"
    private var activeFinalCallback: ((List<String>) -> Unit)? = null
    private var activeTimeoutCallback: (() -> Unit)? = null
    private var activeErrorCallback: ((Int, String) -> Unit)? = null

    private val _status = MutableStateFlow(VoiceListenStatus.IDLE)
    val status: StateFlow<VoiceListenStatus> = _status.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isAvailable(): Boolean {
        val inlineAvailable = try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Throwable) {
            false
        }
        return inlineAvailable || hasVoiceActivityFallback()
    }

    fun isInlineRecognizerAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    } catch (_: Throwable) {
        false
    }

    fun hasVoiceActivityFallback(): Boolean = try {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        @Suppress("DEPRECATION")
        appContext.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty() ||
            @Suppress("DEPRECATION")
            appContext.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    } catch (_: Throwable) {
        false
    }

    fun buildRecognizerIntent(speechLangCode: String = activeLangCode): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLangCode)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your CareDose command")
        }
    }

    fun startListening(
        speechLangCode: String,
        caregiverName: String = "",
        onTimeout: (() -> Unit)? = null,
        onError: ((Int, String) -> Unit)? = null,
        onConfirmed: (String) -> Unit
    ) {
        startAssistantListening(
            speechLangCode = speechLangCode,
            durationMs = COMMAND_TIMEOUT_MS,
            continuous = false,
            onTimeout = onTimeout,
            onError = onError
        ) { candidates ->
            val matchedText = candidates.firstOrNull {
                matchConfirmationPhrase(it, caregiverName).matched
            }
            if (matchedText != null) {
                _status.value = VoiceListenStatus.MATCHED
                onConfirmed(matchedText)
            } else {
                _status.value = VoiceListenStatus.UNRECOGNIZED
                _errorMessage.value = "Did not recognize dose confirmation."
            }
        }
    }

    fun startAssistantListening(
        speechLangCode: String,
        durationMs: Long = COMMAND_TIMEOUT_MS,
        @Suppress("UNUSED_PARAMETER") continuous: Boolean = false,
        onTimeout: (() -> Unit)? = null,
        onError: ((Int, String) -> Unit)? = null,
        onUtterances: (List<String>) -> Unit
    ) {
        try {
            if (!isInlineRecognizerAvailable()) {
                _status.value = VoiceListenStatus.UNAVAILABLE
                _errorMessage.value = "Inline speech recognizer unavailable on this device."
                onError?.invoke(SpeechRecognizer.ERROR_CLIENT, "Inline speech recognizer unavailable on this device.")
                return
            }

            val hadPrevious = recognizer != null || sessionActive
            stopListeningInternal()

            val mySessionId = sessionSeq.incrementAndGet()
            activeSessionId = mySessionId
            sessionActive = true
            activeLangCode = speechLangCode
            activeTimeoutCallback = onTimeout
            activeErrorCallback = onError
            _transcript.value = ""
            _errorMessage.value = null
            _status.value = VoiceListenStatus.LISTENING

            activeFinalCallback = { candidates ->
                if (activeSessionId == mySessionId) {
                    try {
                        _status.value = VoiceListenStatus.PROCESSING
                        sessionActive = false
                        onUtterances(candidates)
                    } catch (t: Throwable) {
                        sessionActive = false
                        _errorMessage.value = t.localizedMessage ?: "Voice processing failed."
                        _status.value = VoiceListenStatus.ERROR
                    } finally {
                        if (_status.value == VoiceListenStatus.PROCESSING) {
                            _status.value = VoiceListenStatus.IDLE
                        }
                    }
                }
            }

            // Brief delay when tearing down an existing recognizer avoids Android ERROR_RECOGNIZER_BUSY
            val startDelay = if (hadPrevious) 160L else 0L
            launchRecognizerOnce(mySessionId, delayMs = startDelay, timeoutMs = durationMs.coerceIn(6_000L, 15_000L))
        } catch (_: Throwable) {
            sessionActive = false
            _status.value = VoiceListenStatus.ERROR
            _errorMessage.value = "Could not start voice listener."
        }
    }

    private fun armCommandTimeout(sessionId: Long, timeoutMs: Long = COMMAND_TIMEOUT_MS) {
        cancelCommandTimeout()
        val r = Runnable {
            try {
                if (!sessionActive || activeSessionId != sessionId) return@Runnable
                val cb = activeTimeoutCallback
                stopListeningInternal()
                _errorMessage.value = "No speech detected. Tap Retry to speak again."
                _status.value = VoiceListenStatus.ERROR
                cb?.invoke()
            } catch (_: Throwable) {
                sessionActive = false
                _status.value = VoiceListenStatus.IDLE
            }
        }
        commandTimeoutRunnable = r
        mainHandler.postDelayed(r, timeoutMs)
    }

    private fun cancelCommandTimeout() {
        commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        commandTimeoutRunnable = null
        endOfSpeechGuardRunnable?.let { mainHandler.removeCallbacks(it) }
        endOfSpeechGuardRunnable = null
    }

    private fun launchRecognizerOnce(sessionId: Long, delayMs: Long = 0L, timeoutMs: Long = COMMAND_TIMEOUT_MS) {
        if (!sessionActive || activeSessionId != sessionId) return
        launchDelayRunnable?.let { mainHandler.removeCallbacks(it) }

        val startBlock = Runnable {
            if (!sessionActive || activeSessionId != sessionId) return@Runnable
            try {
                destroyRecognizerImmediate()

                recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            if (activeSessionId != sessionId || !sessionActive) return
                            _errorMessage.value = null
                            _status.value = VoiceListenStatus.LISTENING
                            armCommandTimeout(sessionId, timeoutMs)
                        }

                        override fun onBeginningOfSpeech() {
                            if (activeSessionId != sessionId || !sessionActive) return
                            armCommandTimeout(sessionId, timeoutMs)
                        }

                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            if (activeSessionId != sessionId || !sessionActive) return
                            _status.value = VoiceListenStatus.PROCESSING
                            endOfSpeechGuardRunnable?.let { mainHandler.removeCallbacks(it) }
                            val guard = Runnable {
                                if (activeSessionId == sessionId &&
                                    (_status.value == VoiceListenStatus.PROCESSING || _status.value == VoiceListenStatus.LISTENING)
                                ) {
                                    cancelCommandTimeout()
                                    val cb = activeTimeoutCallback
                                    stopListeningInternal()
                                    _errorMessage.value = "Speech processing timed out. Please try again."
                                    _status.value = VoiceListenStatus.ERROR
                                    cb?.invoke()
                                }
                            }
                            endOfSpeechGuardRunnable = guard
                            mainHandler.postDelayed(guard, 4500L)
                        }

                        override fun onError(error: Int) {
                            if (activeSessionId != sessionId) return
                            cancelCommandTimeout()
                            val capturedPartial = _transcript.value.trim()
                            sessionActive = false
                            destroyRecognizerImmediate()
                            if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                                capturedPartial.isNotBlank()
                            ) {
                                activeFinalCallback?.invoke(listOf(capturedPartial))
                                return
                            }
                            val msg = humanReadableSpeechError(error)
                            _errorMessage.value = msg
                            when (error) {
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                    _status.value = VoiceListenStatus.PERMISSION_DENIED
                                    activeErrorCallback?.invoke(error, msg)
                                }
                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                    _status.value = VoiceListenStatus.ERROR
                                    activeErrorCallback?.invoke(error, msg)
                                }
                                else -> {
                                    _status.value = VoiceListenStatus.ERROR
                                    activeErrorCallback?.invoke(error, msg)
                                }
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            if (activeSessionId != sessionId) return
                            cancelCommandTimeout()
                            try {
                                val matches = results
                                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                    .orEmpty()
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                sessionActive = false
                                destroyRecognizerImmediate()
                                if (matches.isNotEmpty()) {
                                    _transcript.value = matches.first()
                                    activeFinalCallback?.invoke(matches)
                                } else {
                                    _errorMessage.value = "No speech matched. Tap Retry and speak clearly."
                                    _status.value = VoiceListenStatus.ERROR
                                    activeErrorCallback?.invoke(
                                        SpeechRecognizer.ERROR_NO_MATCH,
                                        "No speech matched. Please speak clearly."
                                    )
                                }
                            } catch (_: Throwable) {
                                sessionActive = false
                                destroyRecognizerImmediate()
                                _status.value = VoiceListenStatus.ERROR
                                _errorMessage.value = "Could not process speech results."
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            if (activeSessionId != sessionId || !sessionActive) return
                            try {
                                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                                val candidate = matches.firstOrNull().orEmpty()
                                if (candidate.isNotBlank()) {
                                    _transcript.value = candidate
                                }
                            } catch (_: Throwable) {
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = buildRecognizerIntent(activeLangCode)
                _status.value = VoiceListenStatus.LISTENING
                armCommandTimeout(sessionId, timeoutMs)
                recognizer?.startListening(intent)
            } catch (_: Throwable) {
                cancelCommandTimeout()
                sessionActive = false
                destroyRecognizerImmediate()
                _status.value = VoiceListenStatus.UNAVAILABLE
                _errorMessage.value = "Could not start speech recognizer."
                activeErrorCallback?.invoke(SpeechRecognizer.ERROR_CLIENT, "Could not start speech recognizer.")
            }
        }

        launchDelayRunnable = startBlock
        if (delayMs > 0L) {
            mainHandler.postDelayed(startBlock, delayMs)
        } else if (Looper.myLooper() == Looper.getMainLooper()) {
            startBlock.run()
        } else {
            mainHandler.post(startBlock)
        }
    }

    fun simulatePhrase(
        phrase: String = "CareDose, I took my medicine",
        caregiverName: String = "",
        onConfirmed: (String) -> Unit
    ) {
        try {
            _transcript.value = phrase
            val result = matchConfirmationPhrase(phrase, caregiverName)
            if (result.matched) {
                _status.value = VoiceListenStatus.MATCHED
                onConfirmed(phrase)
            } else {
                _status.value = VoiceListenStatus.UNRECOGNIZED
            }
        } catch (_: Throwable) {
            _status.value = VoiceListenStatus.IDLE
        }
    }

    private fun destroyRecognizerImmediate() {
        try {
            recognizer?.setRecognitionListener(null)
        } catch (_: Throwable) {
        }
        try {
            recognizer?.cancel()
        } catch (_: Throwable) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        } finally {
            recognizer = null
        }
    }

    private fun stopListeningInternal() {
        sessionSeq.incrementAndGet()
        sessionActive = false
        cancelCommandTimeout()
        launchDelayRunnable?.let { mainHandler.removeCallbacks(it) }
        launchDelayRunnable = null
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyRecognizerImmediate()
        } else {
            mainHandler.post { destroyRecognizerImmediate() }
        }
    }

    fun stopListening() {
        try {
            stopListeningInternal()
        } finally {
            if (_status.value == VoiceListenStatus.LISTENING || _status.value == VoiceListenStatus.PROCESSING) {
                _status.value = VoiceListenStatus.IDLE
            }
        }
    }

    fun clearErrorAndIdle() {
        _errorMessage.value = null
        if (_status.value == VoiceListenStatus.ERROR || _status.value == VoiceListenStatus.UNRECOGNIZED) {
            _status.value = VoiceListenStatus.IDLE
        }
    }

    fun reset() {
        try {
            stopListeningInternal()
        } finally {
            _transcript.value = ""
            _errorMessage.value = null
            _status.value = VoiceListenStatus.IDLE
        }
    }

    companion object {
        const val COMMAND_TIMEOUT_MS = 10_000L

        fun humanReadableSpeechError(errorCode: Int): String = when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check that mic is not muted, or type your command below."
            SpeechRecognizer.ERROR_CLIENT -> "Speech service could not connect on this device. Type your command below."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network speech check timed out. Try Retry or type your command below."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected from microphone. Tap Retry to speak, or type your command below."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer was busy. Tap Retry or type your command below."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error. Tap Retry or type your command below."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard within 10 seconds. Tap Retry or type below."
            else -> "Voice recognition unavailable (code $errorCode). Type your command below."
        }

        fun matchConfirmationPhrase(rawText: String, caregiverName: String = ""): VoiceMatchResult {
            val parsed = CaregiverAssistantEngine.parseUtterance(
                rawText = rawText,
                caregiverName = caregiverName,
                hasPendingDisambiguation = false
            )
            val matched = parsed.intent == com.example.data.model.AssistantIntent.CONFIRM_TAKEN
            return VoiceMatchResult(matched = matched, normalized = parsed.normalized)
        }
    }
}
