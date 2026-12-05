package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Decaying amplitude envelope matching src/lib/voice-envelope.ts, read by
 * AssistantOrb during listening and speaking.
 */
class SpeechEnvelope {
    @Volatile
    private var value: Float = 0f

    fun pulse(peak: Float = 0.88f) {
        value = max(value, min(1f, peak))
    }

    fun stepAndRead(deltaSec: Float): Float {
        value = max(0f, value - deltaSec * 2.4f)
        return value
    }

    fun current(): Float = value

    fun reset() {
        value = 0f
    }
}

class VoiceEngine(private val context: Context) {

    val envelope = SpeechEnvelope()

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeakCompleted: (() -> Unit)? = null
    private var basePrefix: String = ""
    private var finalBuffer: String = ""
    private var lastPartialBuffer: String = ""

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ttsReady = true
                tts?.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _speaking.value = true
                            envelope.pulse(0.9f)
                        }

                        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                            envelope.pulse(0.86f)
                        }

                        override fun onDone(utteranceId: String?) {
                            _speaking.value = false
                            envelope.reset()
                            val callback = onSpeakCompleted
                            if (callback != null) {
                                mainHandler.post { callback() }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _speaking.value = false
                            envelope.reset()
                        }
                    },
                )
            }
        }
    }

    fun startListening(initialText: String, onCompleted: (String) -> Unit) {
        if (_listening.value) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _error.value = "Voice input is not available on this device."
            return
        }

        _error.value = null
        basePrefix = initialText.trim()
        finalBuffer = ""
        lastPartialBuffer = ""
        onFinalTranscript = onCompleted
        _transcript.value = initialText

        val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        sr.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _listening.value = true
                }

                override fun onBeginningOfSpeech() {
                    envelope.pulse(0.85f)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.15f, 1f)
                    envelope.pulse(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _listening.value = false
                    envelope.reset()
                }

                override fun onError(error: Int) {
                    _listening.value = false
                    envelope.reset()
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            _error.value = "Microphone permission was denied."
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        -> {
                            if (lastPartialBuffer.isNotBlank()) {
                                val combined = listOf(basePrefix, lastPartialBuffer).filter { it.isNotBlank() }.joinToString(" ")
                                _transcript.value = combined
                                onFinalTranscript?.invoke(combined)
                            }
                        }
                        else -> _error.value = "Voice input stopped (code $error)."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _listening.value = false
                    envelope.reset()
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (best.isNotBlank()) {
                        finalBuffer = best
                    } else if (lastPartialBuffer.isNotBlank()) {
                        finalBuffer = lastPartialBuffer
                    }
                    val combined = listOf(basePrefix, finalBuffer).filter { it.isNotBlank() }.joinToString(" ")
                    _transcript.value = combined
                    onFinalTranscript?.invoke(combined)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        lastPartialBuffer = partial
                        val combined = listOf(basePrefix, partial).filter { it.isNotBlank() }.joinToString(" ")
                        _transcript.value = combined
                        envelope.pulse(0.88f)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        }
        try {
            sr.startListening(intent)
            _listening.value = true
        } catch (_: Exception) {
            _listening.value = false
            _error.value = "Voice input could not start."
        }
    }

    fun stopListeningAndSend() {
        if (!_listening.value) return
        recognizer?.stopListening()
        _listening.value = false
        envelope.reset()
    }

    fun cancelListening() {
        onFinalTranscript = null
        recognizer?.cancel()
        _listening.value = false
        envelope.reset()
    }

    fun speak(text: String, onDone: () -> Unit) {
        if (!ttsReady || text.isBlank()) {
            onDone()
            return
        }
        onSpeakCompleted = onDone
        tts?.stop()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        onSpeakCompleted = null
        tts?.stop()
        _speaking.value = false
        envelope.reset()
    }

    fun clearError() {
        _error.value = null
    }

    fun release() {
        cancelListening()
        stopSpeaking()
        recognizer?.destroy()
        recognizer = null
        tts?.shutdown()
        tts = null
    }
}
