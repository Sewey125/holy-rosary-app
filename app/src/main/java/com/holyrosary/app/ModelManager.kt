package com.holyrosary.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Downloads, verifies, and manages optional on-device AI/speech models in app-private storage.
 * Keeping large models out of the APK prevents 2x asset-unpack duplication and keeps total
 * storage well within ~270–335 MB even when every offline pack is installed.
 */
object ModelManager {

    const val ML_MODEL_URL =
        "https://huggingface.co/akm9191/sherpa-onnx-indicconformer-ml-int8/resolve/main/model.int8.onnx"
    const val ML_TOKENS_URL =
        "https://huggingface.co/akm9191/sherpa-onnx-indicconformer-ml-int8/resolve/main/tokens.txt"
    const val LLM_MODEL_URL =
        "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf"

    private const val MIN_ML_MODEL_BYTES = 80L * 1024L * 1024L
    private const val MIN_TOKENS_BYTES = 1024L
    private const val MIN_LLM_BYTES = 60L * 1024L * 1024L

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun modelsDir(context: Context): File =
        File(context.applicationContext.filesDir, "models").apply { mkdirs() }

    fun malayalamVoiceDir(context: Context): File =
        File(modelsDir(context), "indicconformer-ml-int8")

    fun malayalamModelFile(context: Context): File =
        File(malayalamVoiceDir(context), "model.int8.onnx")

    fun malayalamTokensFile(context: Context): File =
        File(malayalamVoiceDir(context), "tokens.txt")

    fun llmModelFile(context: Context): File =
        File(modelsDir(context), "SmolLM2-135M-Instruct-Q4_K_M.gguf")

    fun isMalayalamVoiceReady(context: Context): Boolean {
        val model = malayalamModelFile(context)
        val tokens = malayalamTokensFile(context)
        return model.isFile && model.length() >= MIN_ML_MODEL_BYTES &&
            tokens.isFile && tokens.length() >= MIN_TOKENS_BYTES
    }

    fun isLlmReady(context: Context): Boolean {
        val file = llmModelFile(context)
        return file.isFile && file.length() >= MIN_LLM_BYTES && hasGgufHeader(file)
    }

    fun malayalamVoiceBytes(context: Context): Long =
        if (isMalayalamVoiceReady(context)) {
            malayalamModelFile(context).length() + malayalamTokensFile(context).length()
        } else 0L

    fun llmBytes(context: Context): Long =
        if (isLlmReady(context)) llmModelFile(context).length() else 0L

    fun deleteMalayalamVoice(context: Context) {
        malayalamVoiceDir(context).deleteRecursively()
    }

    fun deleteLlm(context: Context) {
        llmModelFile(context).delete()
    }

    fun formatMb(bytes: Long): String = "${(bytes / (1024.0 * 1024.0)).toInt()} MB"

    /** Downloads the AI4Bharat Malayalam IndicConformer model (~131 MB) and tokens.txt. */
    fun downloadMalayalamVoice(
        context: Context,
        cancelFlag: AtomicBoolean = AtomicBoolean(false),
        onProgress: (percent: Int) -> Unit,
        onComplete: (Result<Unit>) -> Unit,
    ) {
        val app = context.applicationContext
        executor.execute {
            val result = runCatching {
                val dir = malayalamVoiceDir(app).apply { mkdirs() }
                val tokensDest = File(dir, "tokens.txt")
                val modelDest = File(dir, "model.int8.onnx")

                if (!tokensDest.isFile || tokensDest.length() < MIN_TOKENS_BYTES) {
                    downloadToFile(ML_TOKENS_URL, tokensDest, cancelFlag) { _ -> }
                    if (tokensDest.length() < MIN_TOKENS_BYTES) {
                        tokensDest.delete()
                        throw IOException("Downloaded tokens.txt is incomplete")
                    }
                }
                downloadToFile(ML_MODEL_URL, modelDest, cancelFlag) { pct ->
                    mainHandler.post { onProgress(pct) }
                }
                if (modelDest.length() < MIN_ML_MODEL_BYTES) {
                    modelDest.delete()
                    throw IOException("Downloaded Malayalam model is incomplete")
                }
            }
            mainHandler.post { onComplete(result) }
        }
    }

    /** Downloads SmolLM2-135M-Instruct Q4_K_M (~101 MB). */
    fun downloadLlm(
        context: Context,
        cancelFlag: AtomicBoolean = AtomicBoolean(false),
        onProgress: (percent: Int) -> Unit,
        onComplete: (Result<Unit>) -> Unit,
    ) {
        val app = context.applicationContext
        executor.execute {
            val result = runCatching {
                val dest = llmModelFile(app)
                dest.parentFile?.mkdirs()
                downloadToFile(LLM_MODEL_URL, dest, cancelFlag) { pct ->
                    mainHandler.post { onProgress(pct) }
                }
                if (dest.length() < MIN_LLM_BYTES || !hasGgufHeader(dest)) {
                    dest.delete()
                    throw IOException("Downloaded model is not a valid GGUF file")
                }
            }
            mainHandler.post { onComplete(result) }
        }
    }

    private fun hasGgufHeader(file: File): Boolean = runCatching {
        FileInputStream(file).use { input ->
            val magic = ByteArray(4)
            input.read(magic) == 4 &&
                magic[0] == 'G'.code.toByte() &&
                magic[1] == 'G'.code.toByte() &&
                magic[2] == 'U'.code.toByte() &&
                magic[3] == 'F'.code.toByte()
        }
    }.getOrDefault(false)

    private fun downloadToFile(
        urlString: String,
        dest: File,
        cancelFlag: AtomicBoolean,
        onProgress: (Int) -> Unit,
    ) {
        val part = File(dest.parentFile, "${dest.name}.part")
        if (part.exists()) part.delete()
        val conn = openFollowingRedirects(urlString)
        try {
            val total = conn.contentLengthLong
            var downloaded = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelFlag.get()) throw IOException("Download cancelled")
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        if (total > 0) {
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) {
                throw IOException("Could not save ${dest.name}")
            }
        } catch (t: Throwable) {
            part.delete()
            throw t
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "HolyRosaryAndroid/1.0")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IOException("Empty redirect location")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IOException("HTTP $code downloading model")
            }
        }
        throw IOException("Too many redirects")
    }
}
