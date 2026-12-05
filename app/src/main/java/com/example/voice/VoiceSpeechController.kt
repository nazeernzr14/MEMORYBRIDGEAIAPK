package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SpeechUiStatus(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val speechError: String? = null,
    val isTtsReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isSpeechRecognitionAvailable: Boolean = true
)

/**
 * Manages real Android SpeechRecognizer (STT) and TextToSpeech (TTS) lifecycle
 * with a calm, unhurried speech rate designed for people living with Alzheimer's disease.
 */
class VoiceSpeechController(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val _status = MutableStateFlow(
        SpeechUiStatus(
            isSpeechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val status: StateFlow<SpeechUiStatus> = _status.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isReleased = false

    init {
        textToSpeech = TextToSpeech(context.applicationContext) { initStatus ->
            if (isReleased) return@TextToSpeech
            if (initStatus == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.getDefault()
                textToSpeech?.setSpeechRate(0.92f)
                textToSpeech?.setPitch(1.0f)
                _status.value = _status.value.copy(isTtsReady = true)
            }
        }
    }

    fun startListening() {
        if (isReleased) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _status.value = _status.value.copy(
                isListening = false,
                isSpeechRecognitionAvailable = false,
                speechError = "Speech recognition service is unavailable on this device. You can type your request below."
            )
            return
        }

        stopSpeaking()
        runCatching {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _status.value = _status.value.copy(
                        isListening = true,
                        partialTranscript = "",
                        speechError = null
                    )
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _status.value = _status.value.copy(isListening = false)
                }

                override fun onError(error: Int) {
                    val friendly = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that clearly. Please try speaking again or type your request."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the microphone when you are ready."
                        SpeechRecognizer.ERROR_AUDIO -> "Could not read microphone audio. Please try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required to listen."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a network connection on this device. You can type your command below."
                        else -> "Voice listening paused. Please try again or type your request."
                    }
                    _status.value = _status.value.copy(
                        isListening = false,
                        partialTranscript = "",
                        speechError = friendly
                    )
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _status.value = _status.value.copy(
                        isListening = false,
                        partialTranscript = "",
                        speechError = null
                    )
                    if (text.isNotEmpty()) {
                        onFinalTranscript(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _status.value = _status.value.copy(partialTranscript = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        }.onFailure {
            _status.value = _status.value.copy(
                isListening = false,
                speechError = "Could not start voice listening. Please use text input below."
            )
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _status.value = _status.value.copy(isListening = false)
    }

    fun speak(text: String) {
        if (isReleased || text.isBlank()) return
        val tts = textToSpeech ?: return
        if (!_status.value.isTtsReady) return
        runCatching {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mb_assistant_${System.currentTimeMillis()}")
            _status.value = _status.value.copy(isSpeaking = true)
        }
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
        _status.value = _status.value.copy(isSpeaking = false)
    }

    fun clearError() {
        _status.value = _status.value.copy(speechError = null)
    }

    fun release() {
        isReleased = true
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }
}
