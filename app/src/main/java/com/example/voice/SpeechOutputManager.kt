package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "SpeechOutputManager"

class SpeechOutputManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false

    private val _speakingItemId = MutableStateFlow<String?>(null)
    val speakingItemId: StateFlow<String?> = _speakingItemId.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    try {
                        val result = tts?.setLanguage(Locale.getDefault())
                        isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                            result != TextToSpeech.LANG_NOT_SUPPORTED
                        tts?.setSpeechRate(1.06f)
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _speakingItemId.value = utteranceId
                            }

                            override fun onDone(utteranceId: String?) {
                                if (_speakingItemId.value == utteranceId) _speakingItemId.value = null
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (_speakingItemId.value == utteranceId) _speakingItemId.value = null
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                if (_speakingItemId.value == utteranceId) _speakingItemId.value = null
                            }
                        })
                    } catch (e: Exception) {
                        isReady = false
                        Log.w(TAG, "TextToSpeech setup failed; text chat remains available", e)
                    }
                } else {
                    isReady = false
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                }
            }
        } catch (e: Exception) {
            isReady = false
            tts = null
            Log.w(TAG, "TextToSpeech is unavailable; text chat remains available", e)
        }
    }

    fun toggleSpeak(itemId: String, text: String) {
        if (_speakingItemId.value == itemId) {
            stop()
        } else {
            speak(itemId, text)
        }
    }

    fun speak(itemId: String, text: String) {
        if (!isReady || text.isBlank()) return
        val cleanText = text.replace("**", "").replace("*", "").replace("`", "").trim()
        _speakingItemId.value = itemId
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, itemId)
    }

    fun stop() {
        tts?.stop()
        _speakingItemId.value = null
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _speakingItemId.value = null
    }
}
