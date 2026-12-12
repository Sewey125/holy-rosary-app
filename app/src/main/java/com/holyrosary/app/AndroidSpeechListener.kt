package com.holyrosary.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Listens with the phone's own speech recognition (Google), used for Malayalam because
 * Vosk has no Malayalam model. Android stops after each pause, so this restarts itself
 * until [stop] is called. Unless the phone has the offline speech pack for the language,
 * audio is sent to Google to be recognized.
 */
class AndroidSpeechListener(
    context: Context,
    private val languageTag: String,
    private val callback: VoiceListener.Callback,
) : PrayerListener, RecognitionListener {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wanted = false
    private var announced = false

    override val isListening: Boolean get() = recognizer != null

    override fun start() {
        if (wanted) return
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            callback.onVoiceError("Speech recognition isn't available on this phone. Install or update the Google app.")
            return
        }
        wanted = true
        announced = false
        recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also { it.setRecognitionListener(this) }
        listen()
    }

    override fun stop() {
        wanted = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    private fun listen() {
        if (!wanted) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Ask for longer pauses before it stops (not every phone honours these).
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            restartSoon()
        }
    }

    private fun restartSoon(delayMs: Long = 250) {
        if (!wanted) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listen() }, delayMs)
    }

    private fun firstResult(bundle: Bundle?): String =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    override fun onReadyForSpeech(params: Bundle?) {
        if (!announced) {
            announced = true
            callback.onListening()
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val text = firstResult(partialResults)
        if (text.isNotBlank()) callback.onHeard(text, isFinal = false)
    }

    override fun onResults(results: Bundle?) {
        val text = firstResult(results)
        if (text.isNotBlank()) callback.onHeard(text, isFinal = true)
        restartSoon()
    }

    override fun onError(error: Int) {
        when (error) {
            // Silence or nothing understood: just keep listening.
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_CLIENT -> restartSoon()
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restartSoon(800)
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail("Microphone permission is needed.")
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                fail("Malayalam listening needs an internet connection (or the offline Malayalam speech pack).")
            else -> {
                // Language not supported / not downloaded (codes 12, 13 on newer Android) or other errors.
                if (error == 12 || error == 13) {
                    fail("Malayalam speech recognition isn't available. In the Google app settings, add Malayalam under Voice → Languages.")
                } else {
                    restartSoon(1000)
                }
            }
        }
    }

    private fun fail(message: String) {
        stop()
        callback.onVoiceError(message)
    }

    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}

/** Something that listens for prayers: Vosk (English, offline) or Android speech (Malayalam). */
interface PrayerListener {
    val isListening: Boolean
    fun start()
    fun stop()
}
