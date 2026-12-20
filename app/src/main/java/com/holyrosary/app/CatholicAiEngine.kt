package com.holyrosary.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.nehuatl.llamacpp.LlamaAndroid
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-device Catholic Q&A synthesizer powered by SmolLM2-135M-Instruct (GGUF Q4_K_M)
 * via llama.cpp (`llamacpp-kotlin`).
 *
 * Always grounds the prompt in passages retrieved from [CatholicKnowledgeDb] so the
 * tiny 135M model stays faithful to Catechism & Scripture references.
 */
object CatholicAiEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val llama by lazy { LlamaAndroid().apply { setContextLimit(1) } }

    @Volatile
    private var contextId: Int? = null
    private var activeJob: Job? = null
    private val generating = AtomicBoolean(false)

    val isGenerating: Boolean get() = generating.get()

    fun ask(
        context: Context,
        question: String,
        matches: List<KnowledgeMatch>,
        onToken: (partialAnswer: String) -> Unit,
        onComplete: (finalAnswer: String) -> Unit,
        onError: (String) -> Unit,
    ) {
        val app = context.applicationContext
        if (!ModelManager.isLlmReady(app)) {
            onError("AI model is not downloaded.")
            return
        }
        stop()
        generating.set(true)
        val prompt = buildPrompt(question, matches)

        activeJob = scope.launch {
            var collectorJob: Job? = null
            var ctxId = -1
            try {
                ctxId = ensureLoaded(app)
                val sb = StringBuilder()
                val flow = llama.setEventCollector(ctxId, this)
                collectorJob = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                    flow.collect { (event, payload) ->
                        if (event == "token" && payload is String) {
                            sb.append(payload)
                            val clean = cleanOutput(sb.toString())
                            mainHandler.post {
                                if (generating.get()) onToken(clean)
                            }
                        }
                    }
                }

                val result = llama.launchCompletion(
                    ctxId,
                    mapOf(
                        "prompt" to prompt,
                        "n_predict" to 180,
                        "temperature" to 0.2,
                        "top_p" to 0.9,
                        "penalty_repeat" to 1.15,
                        "n_threads" to 4,
                        "stop" to listOf("<|im_end|>", "<|endoftext|>", "<|im_start|>"),
                        "emit_partial_completion" to true,
                    ),
                )
                val rawText = (result?.get("text") as? String) ?: sb.toString()
                val finalAnswer = cleanOutput(rawText)
                generating.set(false)
                mainHandler.post {
                    if (finalAnswer.isNotBlank()) {
                        onComplete(finalAnswer)
                    } else {
                        onError("No answer generated.")
                    }
                }
            } catch (t: Throwable) {
                generating.set(false)
                mainHandler.post {
                    onError(t.message ?: "Could not run local AI model.")
                }
            } finally {
                collectorJob?.cancel()
                if (ctxId >= 0) runCatching { llama.unsetEventCollector(ctxId) }
            }
        }
    }

    fun stop() {
        generating.set(false)
        val id = contextId
        activeJob?.cancel()
        activeJob = null
        if (id != null) {
            scope.launch { runCatching { llama.stopCompletion(id) } }
        }
    }

    fun release() {
        stop()
        val id = contextId
        contextId = null
        if (id != null) {
            scope.launch { runCatching { llama.releaseContext(id) } }
        }
    }

    private suspend fun ensureLoaded(context: Context): Int {
        contextId?.let { return it }
        val init = llama.initContext(
            mapOf(
                "model" to ModelManager.llmModelFile(context).absolutePath,
                "n_ctx" to 1024,
                "n_batch" to 256,
                "n_threads" to 4,
                "use_mmap" to true,
                "use_mlock" to false,
            ),
        ) ?: throw IllegalStateException("Failed to initialize SmolLM2 context")
        val id = init["contextId"] as? Int
            ?: throw IllegalStateException("Missing llama context ID")
        contextId = id
        return id
    }

    internal fun buildPrompt(question: String, matches: List<KnowledgeMatch>): String {
        val sourcesText = StringBuilder()
        var budget = 1100
        matches.take(3).forEachIndexed { i, match ->
            val e = match.entry
            val block = "${i + 1}. ${e.question}\n${e.answer} (Ref: ${e.references})\n\n"
            if (sourcesText.isEmpty() || block.length <= budget) {
                sourcesText.append(block.take(budget))
                budget -= block.length
            }
        }
        return "<|im_start|>system\n" +
            "You are a faithful Catholic assistant. Answer the question in 2 to 4 clear sentences using ONLY the Catholic sources provided. Cite the reference at the end.<|im_end|>\n" +
            "<|im_start|>user\n" +
            "Sources:\n$sourcesText" +
            "Question: ${question.trim()}<|im_end|>\n" +
            "<|im_start|>assistant\n"
    }

    internal fun cleanOutput(raw: String): String =
        raw.replace("<|im_end|>", "")
            .replace("<|endoftext|>", "")
            .replace("<|im_start|>assistant", "")
            .replace("<|im_start|>", "")
            .trim()
}
