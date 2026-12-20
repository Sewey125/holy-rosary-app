package com.holyrosary.app

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Offline Malayalam speech recognizer powered by AI4Bharat's IndicConformer (INT8 ONNX)
 * running locally on-device via sherpa-onnx.
 *
 * Captures 16 kHz mono audio and runs sliding-utterance decoding on active speech so
 * [PrayerMatcher] can count Malayalam prayers bead-by-bead without cloud round-trips.
 */
class SherpaMalayalamListener(
    context: Context,
    private val callback: VoiceListener.Callback,
) : PrayerListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadExecutor = Executors.newSingleThreadExecutor()
    private val wanted = AtomicBoolean(false)
    private val active = AtomicBoolean(false)

    private var captureThread: Thread? = null
    private var decodeThread: Thread? = null
    private var audioRecord: AudioRecord? = null

    override val isListening: Boolean get() = active.get()

    override fun start() {
        if (wanted.getAndSet(true)) return
        loadExecutor.execute {
            if (!wanted.get()) return@execute
            try {
                val rec = RecognizerHolder.getOrLoad(appContext)
                if (!wanted.get()) return@execute
                startRecording(rec)
            } catch (t: Throwable) {
                wanted.set(false)
                mainHandler.post {
                    callback.onVoiceError("Offline Malayalam model error: ${t.message ?: "failed to load"}")
                }
            }
        }
    }

    override fun stop() {
        wanted.set(false)
        active.set(false)
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        captureThread?.interrupt()
        decodeThread?.interrupt()
        captureThread = null
        decodeThread = null
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(recognizer: OfflineRecognizer) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = maxOf(minBuf, SAMPLE_RATE * 2) // at least 1s buffer
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            wanted.set(false)
            mainHandler.post { callback.onVoiceError("Could not open microphone for Malayalam listening.") }
            return
        }

        audioRecord = record
        active.set(true)
        record.startRecording()
        mainHandler.post { if (wanted.get()) callback.onListening() }

        val lock = Object()
        val preRoll = FloatArray(PRE_ROLL_SAMPLES)
        var preRollCount = 0
        var preRollPos = 0

        val utterance = ArrayList<Float>(MAX_UTTERANCE_SAMPLES)
        val finalizedQueue = ArrayDeque<FloatArray>()
        var inSpeech = false
        var silenceSamples = 0
        var noiseFloor = 0.008f
        var dirtySamples = 0

        decodeThread = Thread({
            var lastDecodeMs = 0L
            while (active.get() && !Thread.currentThread().isInterrupted) {
                var finalChunk: FloatArray? = null
                var partialSnapshot: FloatArray? = null

                synchronized(lock) {
                    if (finalizedQueue.isNotEmpty()) {
                        finalChunk = finalizedQueue.removeFirst()
                    } else {
                        val now = System.currentTimeMillis()
                        if (inSpeech && dirtySamples >= MIN_PARTIAL_STEP_SAMPLES &&
                            utterance.size >= MIN_DECODE_SAMPLES &&
                            now - lastDecodeMs >= PARTIAL_INTERVAL_MS
                        ) {
                            partialSnapshot = utterance.toFloatArray()
                            dirtySamples = 0
                            lastDecodeMs = now
                        }
                    }
                    if (finalChunk == null && partialSnapshot == null) {
                        runCatching { lock.wait(250) }
                    }
                }

                finalChunk?.let { samples ->
                    decodeAndDispatch(recognizer, samples, isFinal = true)
                }
                partialSnapshot?.let { samples ->
                    decodeAndDispatch(recognizer, samples, isFinal = false)
                }
            }
        }, "SherpaMlDecode").apply { start() }

        captureThread = Thread({
            val shortBuf = ShortArray(FRAME_SAMPLES)
            while (active.get() && !Thread.currentThread().isInterrupted) {
                val read = record.read(shortBuf, 0, shortBuf.size)
                if (read <= 0) continue

                val floats = FloatArray(read)
                var sumSq = 0.0
                for (i in 0 until read) {
                    val v = shortBuf[i] / 32768.0f
                    floats[i] = v
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / read).toFloat()
                val threshold = maxOf(0.012f, noiseFloor * 2.4f)
                val isVoice = rms >= threshold
                if (!isVoice) {
                    noiseFloor = noiseFloor * 0.96f + rms * 0.04f
                }

                synchronized(lock) {
                    if (!inSpeech) {
                        // Store in pre-roll ring buffer
                        for (v in floats) {
                            preRoll[preRollPos] = v
                            preRollPos = (preRollPos + 1) % PRE_ROLL_SAMPLES
                            if (preRollCount < PRE_ROLL_SAMPLES) preRollCount++
                        }
                        if (isVoice) {
                            inSpeech = true
                            silenceSamples = 0
                            val startIdx = (preRollPos - preRollCount + PRE_ROLL_SAMPLES) % PRE_ROLL_SAMPLES
                            for (i in 0 until preRollCount) {
                                utterance.add(preRoll[(startIdx + i) % PRE_ROLL_SAMPLES])
                            }
                            preRollCount = 0
                            dirtySamples = utterance.size
                            lock.notifyAll()
                        }
                    } else {
                        for (v in floats) utterance.add(v)
                        dirtySamples += read
                        silenceSamples = if (isVoice) 0 else silenceSamples + read

                        val reachedMax = utterance.size >= MAX_UTTERANCE_SAMPLES
                        val silenceEnd = silenceSamples >= SILENCE_END_SAMPLES
                        if (reachedMax || silenceEnd) {
                            if (utterance.size >= MIN_DECODE_SAMPLES) {
                                finalizedQueue.addLast(utterance.toFloatArray())
                            }
                            utterance.clear()
                            inSpeech = false
                            silenceSamples = 0
                            dirtySamples = 0
                            lock.notifyAll()
                        } else if (dirtySamples >= MIN_PARTIAL_STEP_SAMPLES) {
                            lock.notifyAll()
                        }
                    }
                }
            }
        }, "SherpaMlCapture").apply { start() }
    }

    private fun decodeAndDispatch(recognizer: OfflineRecognizer, samples: FloatArray, isFinal: Boolean) {
        if (!active.get()) return
        val stream = recognizer.createStream()
        val text = try {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim().replace(Regex("\\s+"), " ")
        } finally {
            stream.release()
        }
        if (text.isNotBlank() && active.get()) {
            mainHandler.post {
                if (active.get()) callback.onHeard(text, isFinal = isFinal)
            }
        }
    }

    private object RecognizerHolder {
        @Volatile
        private var cached: OfflineRecognizer? = null

        @Synchronized
        fun getOrLoad(context: Context): OfflineRecognizer {
            cached?.let { return it }
            check(ModelManager.isMalayalamVoiceReady(context)) {
                "Malayalam offline model is not available."
            }
            val bundled = ModelManager.isMalayalamVoiceBundled(context)
            val modelPath = if (bundled) {
                "${ModelManager.ASSET_ML_DIR}/model.int8.onnx"
            } else {
                ModelManager.malayalamModelFile(context).absolutePath
            }
            val tokensPath = if (bundled) {
                "${ModelManager.ASSET_ML_DIR}/tokens.txt"
            } else {
                ModelManager.malayalamTokensFile(context).absolutePath
            }
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = OfflineModelConfig(
                    nemo = OfflineNemoEncDecCtcModelConfig(model = modelPath),
                    tokens = tokensPath,
                    numThreads = 2,
                    debug = false,
                    provider = "cpu",
                ),
                decodingMethod = "greedy_search",
            )
            val assets = if (bundled) context.assets else null
            return OfflineRecognizer(assetManager = assets, config = config).also { cached = it }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val FRAME_SAMPLES = 640 // 40 ms
        private const val PRE_ROLL_SAMPLES = 4000 // 250 ms
        private const val MIN_DECODE_SAMPLES = 8000 // 0.5 s
        private const val MIN_PARTIAL_STEP_SAMPLES = 9600 // 0.6 s new audio
        private const val SILENCE_END_SAMPLES = 12000 // 750 ms pause
        private const val MAX_UTTERANCE_SAMPLES = SAMPLE_RATE * 12 // 12 s cap
        private const val PARTIAL_INTERVAL_MS = 1100L
    }
}
