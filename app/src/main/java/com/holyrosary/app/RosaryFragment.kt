package com.holyrosary.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Date

/** Rosary tab: the day's mysteries, choosing others, Akhanda Japamala, and starting to pray. */
class RosaryFragment : Fragment(R.layout.fragment_rosary) {

    private var selectedSet: MysterySet = MysterySet.forToday()
    private lateinit var lang: Lang

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        savedInstanceState?.getString(KEY_SET)?.let { name ->
            MysterySet.values().firstOrNull { it.name == name }?.let { selectedSet = it }
        }
        val context = requireContext()
        lang = Settings.lang(context)

        val akhandaSwitch = view.findViewById<MaterialSwitch>(R.id.akhandaSwitch)
        akhandaSwitch.isChecked = Settings.akhanda(context)
        akhandaSwitch.setOnCheckedChangeListener { _, on -> Settings.setAkhanda(context, on) }

        view.findViewById<Button>(R.id.startButton).setOnClickListener {
            startActivity(
                PrayerActivity.intent(
                    context, selectedSet, lang,
                    hailMarysPerDecade = if (akhandaSwitch.isChecked) RosarySequence.AKHANDA else RosarySequence.STANDARD,
                )
            )
        }
        view.findViewById<Button>(R.id.changeSetButton).setOnClickListener { chooseSet() }
        render()
    }

    override fun onResume() {
        super.onResume()
        render() // refreshes the date if the app was left open past midnight
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SET, selectedSet.name)
    }

    private fun render() {
        val view = view ?: return
        val ui = Ui.of(lang)
        RosaryResumeCard.bind(view, lang)
        PrayerRecordCard.bind(view, lang)
        view.findViewById<TextView>(R.id.appTitle).text = ui.appName
        view.findViewById<TextView>(R.id.dateText).text = SimpleDateFormat("EEEE, MMMM d", lang.locale).format(Date())
        view.findViewById<TextView>(R.id.akhandaLabel).text = ui.akhanda
        view.findViewById<TextView>(R.id.akhandaHint).text = ui.akhandaHint
        view.findViewById<TextView>(R.id.fiveMysteriesLabel).text = ui.fiveMysteries
        view.findViewById<Button>(R.id.startButton).text = ui.begin
        view.findViewById<Button>(R.id.changeSetButton).text = ui.changeMysteries

        val isToday = selectedSet == MysterySet.forToday()
        view.findViewById<TextView>(R.id.setLabel).text = if (isToday) ui.todaysMysteries else ui.selectedMysteries
        view.findViewById<TextView>(R.id.setName).text = selectedSet.displayName(lang)
        view.findViewById<TextView>(R.id.setDays).text = selectedSet.days(lang)
        view.findViewById<ImageView>(R.id.setImage).setImageResource(selectedSet.picture(0))

        val list = view.findViewById<LinearLayout>(R.id.mysteryList)
        list.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        selectedSet.mysteries.forEachIndexed { i, mystery ->
            val row = inflater.inflate(R.layout.item_mystery, list, false)
            row.findViewById<TextView>(R.id.mysteryNumber).text = (i + 1).toString()
            row.findViewById<ImageView>(R.id.mysteryImage).setImageResource(selectedSet.picture(i))
            row.findViewById<TextView>(R.id.mysteryTitle).text = mystery.title(lang)
            row.findViewById<TextView>(R.id.mysteryFruit).text = "${ui.fruit}: ${mystery.fruit(lang)}"
            list.addView(row)
        }
    }

    private fun chooseSet() {
        val ui = Ui.of(lang)
        val sets = MysterySet.values()
        val today = MysterySet.forToday()
        val names = sets.map { if (it == today) "${it.displayName(lang)} (${ui.today})" else it.displayName(lang) }
            .toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(ui.chooseMysteries)
            .setSingleChoiceItems(names, sets.indexOf(selectedSet)) { dialog, which ->
                selectedSet = sets[which]
                render()
                dialog.dismiss()
            }
            .setNegativeButton(ui.cancel, null)
            .show()
    }

    companion object {
        private const val KEY_SET = "selected_set"
    }
}
