package com.holyrosary.app

import android.content.Context
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.IOException

/**
 * Listens through the microphone with Vosk (fully offline) and reports what it hears.
 * All callbacks arrive on the main thread.
 */
class VoiceListener(context: Context, private val callback: Callback) : PrayerListener, RecognitionListener {

    interface Callback {
        fun onListening()
        fun onHeard(text: String, isFinal: Boolean)
        fun onVoiceError(message: String)
    }

    private val appContext = context.applicationContext
    private var recognizer: Recognizer? = null
    private var service: SpeechService? = null
    private var wanted = false

    override val isListening: Boolean get() = service != null

    override fun start() {
        if (wanted) return
        wanted = true
        ModelHolder.load(appContext,
            onReady = { model ->
                if (!wanted || service != null) return@load
                try {
                    val rec = Recognizer(model, SAMPLE_RATE, RosarySequence.voiceGrammar())
                    recognizer = rec
                    service = SpeechService(rec, SAMPLE_RATE).also { it.startListening(this) }
                    callback.onListening()
                } catch (e: IOException) {
                    stop()
                    callback.onVoiceError("Could not start the microphone: ${e.message}")
                }
            },
            onError = { e ->
                wanted = false
                callback.onVoiceError("Voice model could not be loaded: ${e.message}")
            },
        )
    }

    override fun stop() {
        wanted = false
        service?.let {
            it.stop()
            it.shutdown()
        }
        service = null
        recognizer?.close()
        recognizer = null
    }

    override fun onPartialResult(hypothesis: String?) {
        callback.onHeard(parse(hypothesis, "partial"), isFinal = false)
    }

    override fun onResult(hypothesis: String?) {
        callback.onHeard(parse(hypothesis, "text"), isFinal = true)
    }

    override fun onFinalResult(hypothesis: String?) {
        callback.onHeard(parse(hypothesis, "text"), isFinal = true)
    }

    override fun onError(exception: Exception?) {
        stop()
        callback.onVoiceError("Listening stopped: ${exception?.message ?: "unknown error"}")
    }

    override fun onTimeout() {
        // Not used: we listen without a timeout.
    }

    private fun parse(hypothesis: String?, key: String): String =
        try {
            JSONObject(hypothesis ?: "{}").optString(key)
        } catch (e: Exception) {
            ""
        }

    /** Unpacks the model from the APK once, then keeps it loaded for the app's lifetime. */
    private object ModelHolder {
        private var model: Model? = null
        private var loading = false
        private val waiting = mutableListOf<Pair<(Model) -> Unit, (IOException) -> Unit>>()

        fun load(context: Context, onReady: (Model) -> Unit, onError: (IOException) -> Unit) {
            model?.let { onReady(it); return }
            waiting += onReady to onError
            if (loading) return
            loading = true
            LibVosk.setLogLevel(LogLevel.WARNINGS)
            StorageService.unpack(context, MODEL_ASSET_DIR, "model",
                { loaded: Model ->
                    model = loaded
                    loading = false
                    waiting.toList().also { waiting.clear() }.forEach { it.first(loaded) }
                },
                { e: IOException ->
                    loading = false
                    waiting.toList().also { waiting.clear() }.forEach { it.second(e) }
                },
            )
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16000f
        private const val MODEL_ASSET_DIR = "model-en-us"
    }
}
