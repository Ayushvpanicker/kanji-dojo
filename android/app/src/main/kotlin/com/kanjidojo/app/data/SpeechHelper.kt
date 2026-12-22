package com.kanjidojo.app.data

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class SpeechHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var pendingText: String? = null
    private var released = false
    private var speechRate: Float = 1.0f

    @Volatile
    var isReady: Boolean = false
        private set

    init {
        val appContext = context.applicationContext
        try {
            tts = TextToSpeech(appContext) { status ->
                if (released) return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val langResult = engine.setLanguage(Locale.JAPANESE)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        Log.w(TAG, "Japanese TTS language not supported or missing data: $langResult")
                        isReady = false
                    } else {
                        engine.setSpeechRate(speechRate)
                        isReady = true
                        pendingText?.let { queued ->
                            pendingText = null
                            speakInternal(engine, queued)
                        }
                    }
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                    isReady = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to initialize TextToSpeech", e)
            isReady = false
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 1.5f)
        speechRate = clamped
        if (isReady && !released) {
            try {
                tts?.setSpeechRate(clamped)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update TextToSpeech speech rate", e)
            }
        }
    }

    fun speak(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || released) return
        val engine = tts ?: return
        if (!isReady) {
            pendingText = trimmed
            return
        }
        speakInternal(engine, trimmed)
    }

    fun stop() {
        pendingText = null
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stop TextToSpeech", e)
        }
    }

    fun release() {
        released = true
        isReady = false
        pendingText = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to shut down TextToSpeech", e)
        } finally {
            tts = null
        }
    }

    private fun speakInternal(engine: TextToSpeech, text: String) {
        try {
            engine.setSpeechRate(speechRate)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kanji-dojo-${System.nanoTime()}")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to speak Japanese text", e)
        }
    }

    companion object {
        private const val TAG = "SpeechHelper"
    }
}
