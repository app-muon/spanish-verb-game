package com.example.spanishconjugation.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.random.Random

class TtsManager(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context, this)
    private val _isReady = MutableStateFlow(false)
    private var spanishVoices: List<Voice> = emptyList()
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale("es", "ES"))
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setPitch(1.0f)
                tts.setSpeechRate(0.85f)
                spanishVoices = tts.voices
                    ?.filter { voice ->
                        voice.locale?.language == "es" && !voice.isNetworkConnectionRequired
                    }
                    ?.toList()
                    .orEmpty()
                _isReady.value = true
            }
        }
    }

    fun speak(text: String) {
        if (_isReady.value) {
            if (spanishVoices.isNotEmpty()) {
                tts.voice = spanishVoices.random(Random)
            }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_utterance")
        }
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
