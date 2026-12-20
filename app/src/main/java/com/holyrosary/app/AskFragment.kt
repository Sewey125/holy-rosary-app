package com.holyrosary.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Truthly-style offline Catholic Q&A tab.
 * Uses Android SQLite FTS4 ([CatholicKnowledgeDb]) for instant Catechism & Scripture
 * retrieval, optionally paired with on-device SmolLM2-135M ([CatholicAiEngine]).
 */
class AskFragment : Fragment(R.layout.fragment_ask) {

    private lateinit var ui: UiText
    private lateinit var kb: CatholicKnowledgeDb

    private lateinit var modeBadge: TextView
    private lateinit var aiHint: TextView
    private lateinit var aiProgress: LinearProgressIndicator
    private lateinit var downloadAiButton: Button
    private lateinit var askInput: TextInputEditText
    private lateinit var askButton: MaterialButton
    private lateinit var aiAnswerCard: View
    private lateinit var aiAnswerHeader: TextView
    private lateinit var aiAnswerText: TextView
    private lateinit var sourcesHeader: TextView
    private lateinit var emptyText: TextView
    private lateinit var sourcesList: LinearLayout

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val lang = Settings.lang(context)
        ui = Ui.of(lang)
        kb = CatholicKnowledgeDb(context)

        view.findViewById<TextView>(R.id.askTitle).text = ui.askTitle
        view.findViewById<TextView>(R.id.askSubtitle).text = ui.askSubtitle
        view.findViewById<TextInputLayout>(R.id.askInputLayout).hint = ui.askHint

        modeBadge = view.findViewById(R.id.askModeBadge)
        aiHint = view.findViewById(R.id.askAiHint)
        aiProgress = view.findViewById(R.id.askAiProgress)
        downloadAiButton = view.findViewById(R.id.askDownloadAiButton)
        askInput = view.findViewById(R.id.askInput)
        askButton = view.findViewById(R.id.askButton)
        aiAnswerCard = view.findViewById(R.id.aiAnswerCard)
        aiAnswerHeader = view.findViewById(R.id.aiAnswerHeader)
        aiAnswerText = view.findViewById(R.id.aiAnswerText)
        sourcesHeader = view.findViewById(R.id.sourcesHeader)
        emptyText = view.findViewById(R.id.askEmptyText)
        sourcesList = view.findViewById(R.id.sourcesList)

        aiAnswerHeader.text = ui.aiAnswerHeader
        sourcesHeader.text = ui.sourcesHeader
        emptyText.text = ui.noMatchFound

        populateSuggestions(view)
        refreshAiBanner()

        downloadAiButton.setOnClickListener {
            downloadAiButton.isEnabled = false
            aiProgress.visibility = View.VISIBLE
            aiProgress.isIndeterminate = true
            aiHint.text = ui.downloading
            ModelManager.downloadLlm(
                context = context,
                onProgress = { pct ->
                    if (!isAdded) return@downloadLlm
                    aiProgress.isIndeterminate = false
                    aiProgress.progress = pct
                    aiHint.text = "${ui.downloading} $pct%"
                },
                onComplete = { res ->
                    if (!isAdded) return@downloadLlm
                    aiProgress.visibility = View.GONE
                    downloadAiButton.isEnabled = true
                    if (res.isFailure) {
                        Toast.makeText(context, ui.downloadFailed, Toast.LENGTH_LONG).show()
                    }
                    refreshAiBanner()
                },
            )
        }

        askButton.setOnClickListener {
            if (CatholicAiEngine.isGenerating) {
                CatholicAiEngine.stop()
                updateAskButton(generating = false)
            } else {
                submitQuestion()
            }
        }

        askInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                submitQuestion()
                true
            } else {
                false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAiBanner()
    }

    override fun onPause() {
        super.onPause()
        CatholicAiEngine.stop()
        updateAskButton(generating = false)
    }

    override fun onDestroyView() {
        kb.close()
        super.onDestroyView()
    }

    private fun refreshAiBanner() {
        val context = context ?: return
        val ready = ModelManager.isLlmReady(context)
        modeBadge.text = if (ready) ui.aiReadyBadge else ui.instantSearchBadge
        aiHint.visibility = if (ready) View.GONE else View.VISIBLE
        if (!ready) aiHint.text = ui.downloadAiHint
        downloadAiButton.visibility = if (ready) View.GONE else View.VISIBLE
        downloadAiButton.text = "${ui.download} (~101 MB)"
        updateAskButton(generating = CatholicAiEngine.isGenerating)
    }

    private fun updateAskButton(generating: Boolean) {
        askButton.text = if (generating) ui.stopGenerating else ui.askButton
    }

    private fun populateSuggestions(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.askSuggestions)
        container.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        STARTER_QUESTIONS.forEach { question ->
            val chip = inflater.inflate(R.layout.item_prayer_chip, container, false)
            chip.findViewById<TextView>(R.id.chipText).text = question
            chip.setOnClickListener {
                askInput.setText(question)
                askInput.setSelection(question.length)
                submitQuestion()
            }
            container.addView(chip)
        }
    }

    private fun submitQuestion() {
        val context = context ?: return
        val query = askInput.text?.toString()?.trim().orEmpty()
        if (query.isBlank()) return

        hideKeyboard()
        val matches = kb.search(query, limit = 4)
        renderSources(matches)

        if (matches.isEmpty()) {
            aiAnswerCard.visibility = View.GONE
            emptyText.visibility = View.VISIBLE
            return
        }
        emptyText.visibility = View.GONE

        if (!ModelManager.isLlmReady(context)) {
            aiAnswerCard.visibility = View.GONE
            return
        }

        aiAnswerCard.visibility = View.VISIBLE
        aiAnswerText.text = ui.thinking
        updateAskButton(generating = true)

        CatholicAiEngine.ask(
            context = context,
            question = query,
            matches = matches,
            onToken = { partial ->
                if (!isAdded) return@ask
                if (partial.isNotBlank()) aiAnswerText.text = partial
            },
            onComplete = { finalAnswer ->
                if (!isAdded) return@ask
                aiAnswerText.text = finalAnswer
                updateAskButton(generating = false)
            },
            onError = {
                if (!isAdded) return@ask
                aiAnswerCard.visibility = View.GONE
                updateAskButton(generating = false)
            },
        )
    }

    private fun renderSources(matches: List<KnowledgeMatch>) {
        sourcesList.removeAllViews()
        if (matches.isEmpty()) {
            sourcesHeader.visibility = View.GONE
            return
        }
        sourcesHeader.visibility = View.VISIBLE
        val inflater = LayoutInflater.from(requireContext())
        matches.forEach { match ->
            val e = match.entry
            val card = inflater.inflate(R.layout.item_kb_source, sourcesList, false)
            card.findViewById<TextView>(R.id.sourceCategory).text = e.category
            card.findViewById<TextView>(R.id.sourceQuestion).text = e.question
            card.findViewById<TextView>(R.id.sourceAnswer).text = e.answer
            card.findViewById<TextView>(R.id.sourceRefs).text = e.references
            sourcesList.addView(card)
        }
    }

    private fun hideKeyboard() {
        val imm = context?.getSystemService(InputMethodManager::class.java) ?: return
        imm.hideSoftInputFromWindow(askInput.windowToken, 0)
    }

    companion object {
        private val STARTER_QUESTIONS = listOf(
            "Why do Catholics pray the Rosary?",
            "What is Transubstantiation?",
            "Why confess sins to a priest?",
            "Do Catholics worship Mary?",
            "What is Purgatory?",
            "What is the Syro-Malabar Church?",
        )
    }
}
