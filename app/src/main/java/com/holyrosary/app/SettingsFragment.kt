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
