package com.holyrosary.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reads text aloud with the phone's text-to-speech (used for the readings). */
class Speaker(context: Context, private val onStateChange: (speaking: Boolean) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var pending: String? = null
    var speaking = false
        private set

    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts.language = Locale.US
                tts.setSpeechRate(0.92f)
                pending?.let { speak(it) }
            }
            pending = null
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == LAST) main.post { setSpeaking(false) }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { setSpeaking(false) }
            }
        })
    }

    fun speak(text: String) {
        if (!ready) {
            pending = text
            setSpeaking(true)
            return
        }
        // Long texts are spoken paragraph by paragraph (TTS has a length limit).
        val parts = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        parts.forEachIndexed { i, part ->
            tts.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null,
                if (i == parts.lastIndex) LAST else "part$i")
        }
        setSpeaking(true)
    }

    fun stop() {
        pending = null
        if (ready) tts.stop()
        setSpeaking(false)
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }

    private fun setSpeaking(on: Boolean) {
        if (speaking == on) return
        speaking = on
        onStateChange(on)
    }

    private companion object {
        const val LAST = "last"
    }
}
