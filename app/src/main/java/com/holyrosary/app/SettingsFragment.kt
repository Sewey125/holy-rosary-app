package com.holyrosary.app

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButtonToggleGroup

/** Settings tab: Google Cloud Backup, language, daily reminder, offline voice, and sources. */
class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var refreshAccountUi: (() -> Unit)? = null

    private val googleSignInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val context = context ?: return@registerForActivityResult
            val ui = Ui.of(Settings.lang(context))
            CloudSync.handleSignInResult(context, result.data) { res ->
                if (!isAdded) return@handleSignInResult
                if (res.isSuccess) {
                    Toast.makeText(context, ui.syncDone, Toast.LENGTH_SHORT).show()
                    refreshAccountUi?.invoke()
                } else {
                    Toast.makeText(context, ui.signInFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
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

        bindAccountCard(view, ui)
        bindModelsCard(view, ui)
    }

    private fun bindAccountCard(view: View, ui: UiText) {
        val context = requireContext()
        view.findViewById<TextView>(R.id.accountLabel).text = ui.accountSection
        val status = view.findViewById<TextView>(R.id.accountStatus)
        val subtext = view.findViewById<TextView>(R.id.accountSubtext)
        val primary = view.findViewById<Button>(R.id.accountPrimaryButton)
        val secondary = view.findViewById<Button>(R.id.accountSecondaryButton)

        fun render() {
            if (!isAdded) return
            val user = CloudSync.currentUser(context)
            if (user == null) {
                status.text = ui.signInGoogle
                subtext.text = ui.cloudBackupHint
                primary.text = ui.signInGoogle
                secondary.visibility = View.GONE
            } else {
                val label = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.orEmpty()
                status.text = "${ui.signedInAs} $label"
                subtext.text = user.email ?: ""
                primary.text = ui.syncNow
                secondary.visibility = View.VISIBLE
                secondary.text = ui.signOut
            }
        }

        primary.setOnClickListener {
            val user = CloudSync.currentUser(context)
            if (user == null) {
                runCatching {
                    googleSignInLauncher.launch(CloudSync.googleSignInClient(context).signInIntent)
                }.onFailure {
                    Toast.makeText(context, ui.signInFailed, Toast.LENGTH_LONG).show()
                }
            } else {
                primary.isEnabled = false
                CloudSync.sync(context) { res ->
                    if (!isAdded) return@sync
                    primary.isEnabled = true
                    Toast.makeText(
                        context,
                        if (res.isSuccess) ui.syncDone else ui.signInFailed,
                        Toast.LENGTH_SHORT,
                    ).show()
                    render()
                }
            }
        }

        secondary.setOnClickListener {
            CloudSync.signOut(context) {
                if (isAdded) render()
            }
        }

        refreshAccountUi = ::render
        render()
    }

    private fun bindModelsCard(view: View, ui: UiText) {
        val context = requireContext()
        view.findViewById<TextView>(R.id.modelsLabel).text = ui.modelsSection
        view.findViewById<TextView>(R.id.mlModelTitle).text = ui.mlVoiceTitle

        val mlStatus = view.findViewById<TextView>(R.id.mlModelStatus)
        val mlProgress = view.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.mlModelProgress)
        val mlButton = view.findViewById<android.widget.Button>(R.id.mlModelButton)

        fun refresh() {
            if (!isAdded) return
            val bundled = ModelManager.isMalayalamVoiceBundled(context)
            val ready = ModelManager.isMalayalamVoiceReady(context)
            when {
                bundled -> {
                    mlStatus.text = ui.bundledOffline
                    mlButton.visibility = View.GONE
                }
                ready -> {
                    mlStatus.text = "${ui.installed} (${ModelManager.formatMb(ModelManager.malayalamVoiceBytes(context))})"
                    mlButton.visibility = View.VISIBLE
                    mlButton.text = ui.remove
                }
                else -> {
                    mlStatus.text = ui.mlVoiceHint
                    mlButton.visibility = View.VISIBLE
                    mlButton.text = ui.download
                }
            }
        }

        mlButton.setOnClickListener {
            if (ModelManager.isMalayalamVoiceBundled(context)) return@setOnClickListener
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

        refresh()
    }
}
