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
    }
}
