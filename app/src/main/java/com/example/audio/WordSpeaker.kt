package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Lightweight, permission-free Android [TextToSpeech] wrapper tuned for English vocabulary words.
 * Degrades gracefully when no TTS engine or voice data is available on the device.
 */
class WordSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var isShutdown = false

    private val _isAvailable = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (isShutdown) return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val localeResult = engine.setLanguage(Locale.US)
                    val supported = localeResult != TextToSpeech.LANG_MISSING_DATA &&
                        localeResult != TextToSpeech.LANG_NOT_SUPPORTED
                    if (!supported) {
                        engine.setLanguage(Locale.ENGLISH)
                    }
                    engine.setSpeechRate(0.92f)
                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _isSpeaking.value = true
                            }

                            override fun onDone(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                _isSpeaking.value = false
                            }
                        },
                    )
                    isInitialized = true
                    _isAvailable.value = true
                } else {
                    isInitialized = false
                    _isAvailable.value = false
                }
            }
        } catch (_: Throwable) {
            isInitialized = false
            _isAvailable.value = false
        }
    }

    /**
     * Speaks [word] aloud using [TextToSpeech.QUEUE_FLUSH].
     * Returns `true` if the speech request was dispatched, `false` if TTS is unavailable.
     */
    fun speak(word: String): Boolean {
        val cleanWord = word.trim()
        val engine = tts
        if (isShutdown || !isInitialized || engine == null || cleanWord.isEmpty()) {
            _isSpeaking.value = false
            return false
        }
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(cleanWord, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _isSpeaking.value = false
            return false
        }
        return true
    }

    fun stop() {
        _isSpeaking.value = false
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun shutdown() {
        isShutdown = true
        isInitialized = false
        _isAvailable.value = false
        _isSpeaking.value = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
    }
}
