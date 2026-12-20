package com.holyrosary.app

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButtonToggleGroup

/** Settings tab: language, and where the texts and pictures come from. */
class SettingsFragment : Fragment(R.layout.fragment_settings) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val lang = Settings.lang(context)
        val ui = Ui.of(lang)
        view.findViewById<TextView>(R.id.settingsTitle).text = ui.tabSettings
        view.findViewById<TextView>(R.id.languageLabel).text = ui.language
        view.findViewById<TextView>(R.id.aboutLabel).text = ui.about
        view.findViewById<TextView>(R.id.aboutText).text = ui.aboutText

        // Daily reminder
        view.findViewById<TextView>(R.id.reminderLabel).text = ui.reminderSection
        val reminder = view.findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.reminderSwitch)
        val time = view.findViewById<android.widget.Button>(R.id.reminderTime)
        fun showTime() {
            val c = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, RosaryReminder.hour(context))
                set(java.util.Calendar.MINUTE, RosaryReminder.minute(context))
            }
            time.text = ui.reminderTime + ":  " + android.text.format.DateFormat.getTimeFormat(context).format(c.time)
            time.isEnabled = reminder.isChecked
        }
        reminder.text = ui.reminderSwitch
        reminder.isChecked = RosaryReminder.enabled(context)
        reminder.setOnCheckedChangeListener { _, on ->
            RosaryReminder.setEnabled(context, on)
            if (on) (activity as? MainActivity)?.askForNotifications()
            showTime()
        }
        time.setOnClickListener {
            android.app.TimePickerDialog(context, { _, h, m ->
                RosaryReminder.setTime(context, h, m)
                showTime()
            }, RosaryReminder.hour(context), RosaryReminder.minute(context),
                android.text.format.DateFormat.is24HourFormat(context)).show()
        }
        showTime()
        view.findViewById<android.widget.Button>(R.id.playBell).apply {
            text = ui.playBell
            setOnClickListener {
                android.media.MediaPlayer.create(context, R.raw.rosary_bell)?.apply {
                    setOnCompletionListener { it.release() }
                    start()
                }
            }
        }

        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.languageToggle)
        toggle.check(if (lang == Lang.ML) R.id.langMalayalam else R.id.langEnglish)
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val chosen = if (checkedId == R.id.langMalayalam) Lang.ML else Lang.EN
            if (chosen == Settings.lang(context)) return@addOnButtonCheckedListener
            Settings.setLang(context, chosen)
            (activity as? MainActivity)?.languageChanged()
        }

        bindModelsCard(view, ui)
    }

    private fun bindModelsCard(view: View, ui: UiText) {
        val context = requireContext()
        view.findViewById<TextView>(R.id.modelsLabel).text = ui.modelsSection
        view.findViewById<TextView>(R.id.mlModelTitle).text = ui.mlVoiceTitle
        view.findViewById<TextView>(R.id.aiModelTitle).text = ui.catholicAiTitle

        val mlStatus = view.findViewById<TextView>(R.id.mlModelStatus)
        val mlProgress = view.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.mlModelProgress)
        val mlButton = view.findViewById<android.widget.Button>(R.id.mlModelButton)

        val aiStatus = view.findViewById<TextView>(R.id.aiModelStatus)
        val aiProgress = view.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.aiModelProgress)
        val aiButton = view.findViewById<android.widget.Button>(R.id.aiModelButton)

        fun refresh() {
            if (!isAdded) return
            val mlReady = ModelManager.isMalayalamVoiceReady(context)
            mlStatus.text = if (mlReady) {
                "${ui.installed} (${ModelManager.formatMb(ModelManager.malayalamVoiceBytes(context))})"
            } else {
                ui.mlVoiceHint
            }
            mlButton.text = if (mlReady) ui.remove else ui.download

            val aiReady = ModelManager.isLlmReady(context)
            aiStatus.text = if (aiReady) {
                "${ui.installed} (${ModelManager.formatMb(ModelManager.llmBytes(context))})"
            } else {
                ui.catholicAiHint
            }
            aiButton.text = if (aiReady) ui.remove else ui.download
        }

        mlButton.setOnClickListener {
            if (ModelManager.isMalayalamVoiceReady(context)) {
                ModelManager.deleteMalayalamVoice(context)
                refresh()
            } else {
                mlButton.isEnabled = false
                mlProgress.visibility = View.VISIBLE
                mlProgress.isIndeterminate = true
                mlStatus.text = ui.downloading
                ModelManager.downloadMalayalamVoice(
                    context = context,
                    onProgress = { pct ->
                        if (!isAdded) return@downloadMalayalamVoice
                        mlProgress.isIndeterminate = false
                        mlProgress.progress = pct
                        mlStatus.text = "${ui.downloading} $pct%"
                    },
                    onComplete = { res ->
                        if (!isAdded) return@downloadMalayalamVoice
                        mlProgress.visibility = View.GONE
                        mlButton.isEnabled = true
                        if (res.isFailure) {
                            android.widget.Toast.makeText(context, ui.downloadFailed, android.widget.Toast.LENGTH_LONG).show()
                        }
                        refresh()
                    },
                )
            }
        }

        aiButton.setOnClickListener {
            if (ModelManager.isLlmReady(context)) {
                CatholicAiEngine.release()
                ModelManager.deleteLlm(context)
                refresh()
            } else {
                aiButton.isEnabled = false
                aiProgress.visibility = View.VISIBLE
                aiProgress.isIndeterminate = true
                aiStatus.text = ui.downloading
                ModelManager.downloadLlm(
                    context = context,
                    onProgress = { pct ->
                        if (!isAdded) return@downloadLlm
                        aiProgress.isIndeterminate = false
                        aiProgress.progress = pct
                        aiStatus.text = "${ui.downloading} $pct%"
                    },
                    onComplete = { res ->
                        if (!isAdded) return@downloadLlm
                        aiProgress.visibility = View.GONE
                        aiButton.isEnabled = true
                        if (res.isFailure) {
                            android.widget.Toast.makeText(context, ui.downloadFailed, android.widget.Toast.LENGTH_LONG).show()
                        }
                        refresh()
                    },
                )
            }
        }

        refresh()
    }
}
