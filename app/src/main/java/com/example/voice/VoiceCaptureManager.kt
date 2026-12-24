package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceCaptureManager"
private const val WAVEFORM_BAR_COUNT = 20

sealed interface VoiceState {
    data object Idle : VoiceState
    data class Listening(
        val partialText: String = "",
        val rmsLevel: Float = 0f,
        val waveformHistory: List<Float> = List(WAVEFORM_BAR_COUNT) { 0.12f }
    ) : VoiceState

    data class Error(val message: String) : VoiceState
}

class VoiceCaptureManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var latestPartialText: String = ""
    private var isStoppingManually: Boolean = false

    val isAvailable: Boolean
        get() = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }
            .onFailure { Log.e(TAG, "Speech recognition availability check failed", it) }
            .getOrDefault(false)

    private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    fun startListening() {
        if (!isAvailable) {
            _voiceState.value = VoiceState.Error(
                "Speech recognition service is not available on this device."
            )
            return
        }

        isStoppingManually = false
        latestPartialText = ""

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(recognitionListener)
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            }

            _voiceState.value = VoiceState.Listening()
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start speech recognizer", e)
            _voiceState.value = VoiceState.Error(
                e.localizedMessage ?: "Unable to start microphone."
            )
        }
    }

    fun stopAndSubmit() {
        val currentPartial = latestPartialText.trim()
        isStoppingManually = true
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping recognizer", e)
        }
        if (currentPartial.isNotEmpty()) {
            _voiceState.value = VoiceState.Idle
            latestPartialText = ""
            onFinalTranscript(currentPartial)
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    fun cancel() {
        isStoppingManually = true
        latestPartialText = ""
        try {
            speechRecognizer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling recognizer", e)
        }
        _voiceState.value = VoiceState.Idle
    }

    fun clearError() {
        if (_voiceState.value is VoiceState.Error) {
            _voiceState.value = VoiceState.Idle
        }
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying recognizer", e)
        }
        speechRecognizer = null
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (_voiceState.value !is VoiceState.Listening) {
                _voiceState.value = VoiceState.Listening()
            }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val current = _voiceState.value as? VoiceState.Listening ?: return
            // Typical SpeechRecognizer RMS ranges roughly from -2 dB to 10 dB
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
            val updatedBars = (current.waveformHistory.drop(1) + normalized)
            _voiceState.value = current.copy(
                rmsLevel = normalized,
                waveformHistory = updatedBars
            )
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            if (isStoppingManually) {
                _voiceState.value = VoiceState.Idle
                return
            }

            // If we already captured partial speech before a timeout/no-match, submit it!
            val fallbackPartial = latestPartialText.trim()
            if (fallbackPartial.isNotEmpty() &&
                (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)
            ) {
                latestPartialText = ""
                _voiceState.value = VoiceState.Idle
                onFinalTranscript(fallbackPartial)
                return
            }

            val errorMsg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue. Check your microphone."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech-to-text."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the mic and try again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap the mic and speak clearly."
                else -> "Couldn't recognize speech. Try again or type below."
            }
            Log.w(TAG, "SpeechRecognizer error code=$error ($errorMsg)")
            _voiceState.value = VoiceState.Error(errorMsg)
        }

        override fun onResults(results: Bundle?) {
            if (isStoppingManually) {
                _voiceState.value = VoiceState.Idle
                return
            }
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val transcript = matches?.firstOrNull()?.trim().orEmpty().ifEmpty { latestPartialText.trim() }
            latestPartialText = ""
            _voiceState.value = VoiceState.Idle
            if (transcript.isNotEmpty()) {
                onFinalTranscript(transcript)
            } else {
                _voiceState.value = VoiceState.Error("Didn't catch any words. Try again.")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                latestPartialText = partial
                val current = _voiceState.value as? VoiceState.Listening ?: VoiceState.Listening()
                _voiceState.value = current.copy(partialText = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
