package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

sealed interface VoiceDictationState {
    data object Idle : VoiceDictationState
    data class Listening(val partialText: String = "") : VoiceDictationState
    data class Error(val message: String) : VoiceDictationState
}

class VoiceDictationController(
    private val context: Context,
    private val onStateChanged: (VoiceDictationState) -> Unit,
    private val onFinalResult: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String = Locale.getDefault().toLanguageTag()) {
        if (!isAvailable()) {
            onStateChanged(
                VoiceDictationState.Error(
                    "El servicio de reconocimiento de voz no está disponible en este dispositivo."
                )
            )
            return
        }

        stopAndRelease()

        val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speechRecognizer

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onStateChanged(VoiceDictationState.Listening())
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Error de audio del micrófono."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Se requiere permiso de micrófono para dictar."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Error de red durante el dictado."
                    SpeechRecognizer.ERROR_NO_MATCH -> "No se reconoció voz clara. Intenta de nuevo."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tiempo de espera agotado sin detectar voz."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El reconocedor está ocupado. Reintenta en un momento."
                    else -> "No se pudo completar el dictado de voz."
                }
                onStateChanged(VoiceDictationState.Error(message))
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    onFinalResult(spoken)
                }
                onStateChanged(VoiceDictationState.Idle)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    onStateChanged(VoiceDictationState.Listening(partial))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        onStateChanged(VoiceDictationState.Listening())
        speechRecognizer.startListening(intent)
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
            // Safe cleanup
        }
        onStateChanged(VoiceDictationState.Idle)
    }

    fun stopAndRelease() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        }
        recognizer = null
    }
}
