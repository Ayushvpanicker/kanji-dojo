package com.kanjidojo.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class SpeechHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var pendingText: String? = null
    private var pendingOnDone: (() -> Unit)? = null
    private var released = false
    private var speechRate: Float = 1.0f
    private val mainHandler = Handler(Looper.getMainLooper())
    private val utteranceCallbacks = ConcurrentHashMap<String, () -> Unit>()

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
                        pendingOnDone?.let { callback ->
                            pendingOnDone = null
                            mainHandler.post(callback)
                        }
                    } else {
                        engine.setSpeechRate(speechRate)
                        engine.setOnUtteranceProgressListener(
                            object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}

                                override fun onDone(utteranceId: String?) {
                                    notifyUtteranceFinished(utteranceId)
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    notifyUtteranceFinished(utteranceId)
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    Log.w(TAG, "TextToSpeech utterance error $errorCode for $utteranceId")
                                    notifyUtteranceFinished(utteranceId)
                                }
                            },
                        )
                        isReady = true
                        val queuedText = pendingText
                        val queuedCallback = pendingOnDone
                        pendingText = null
                        pendingOnDone = null
                        if (queuedText != null) {
                            speakInternal(engine, queuedText, queuedCallback)
                        }
                    }
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                    isReady = false
                    pendingOnDone?.let { callback ->
                        pendingOnDone = null
                        mainHandler.post(callback)
                    }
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
        speak(text, onDone = null)
    }

    fun speak(text: String, onDone: (() -> Unit)?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || released) {
            onDone?.let { mainHandler.post(it) }
            return
        }
        val engine = tts
        if (engine == null) {
            onDone?.let { mainHandler.post(it) }
            return
        }
        if (!isReady) {
            pendingText = trimmed
            pendingOnDone = onDone
            return
        }
        speakInternal(engine, trimmed, onDone)
    }

    fun stop() {
        pendingText = null
        pendingOnDone = null
        utteranceCallbacks.clear()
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
        pendingOnDone = null
        utteranceCallbacks.clear()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to shut down TextToSpeech", e)
        } finally {
            tts = null
        }
    }

    private fun speakInternal(
        engine: TextToSpeech,
        text: String,
        onDone: (() -> Unit)?,
    ) {
        val utteranceId = "kanji-dojo-${System.nanoTime()}"
        if (onDone != null) {
            utteranceCallbacks[utteranceId] = onDone
        }
        try {
            engine.setSpeechRate(speechRate)
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                Log.w(TAG, "TextToSpeech.speak returned non-success code: $result")
                notifyUtteranceFinished(utteranceId)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to speak Japanese text", e)
            notifyUtteranceFinished(utteranceId)
        }
    }

    private fun notifyUtteranceFinished(utteranceId: String?) {
        if (utteranceId == null) return
        val callback = utteranceCallbacks.remove(utteranceId) ?: return
        mainHandler.post(callback)
    }

    companion object {
        private const val TAG = "SpeechHelper"
    }
}
