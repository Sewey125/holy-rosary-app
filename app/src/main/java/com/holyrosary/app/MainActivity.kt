package com.holyrosary.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {

    private var selectedSet: MysterySet = MysterySet.forToday()
    private lateinit var lang: Lang

    private lateinit var appTitle: TextView
    private lateinit var dateText: TextView
    private lateinit var languageToggle: MaterialButtonToggleGroup
    private lateinit var akhandaLabel: TextView
    private lateinit var akhandaHint: TextView
    private lateinit var akhandaSwitch: MaterialSwitch
    private lateinit var setImage: ImageView
    private lateinit var setLabel: TextView
    private lateinit var setName: TextView
    private lateinit var setDays: TextView
    private lateinit var fiveMysteriesLabel: TextView
    private lateinit var mysteryList: LinearLayout
    private lateinit var startButton: Button
    private lateinit var changeSetButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        savedInstanceState?.getString(KEY_SET)?.let { name ->
            MysterySet.values().firstOrNull { it.name == name }?.let { selectedSet = it }
        }
        lang = Settings.lang(this)

        appTitle = findViewById(R.id.appTitle)
        dateText = findViewById(R.id.dateText)
        languageToggle = findViewById(R.id.languageToggle)
        akhandaLabel = findViewById(R.id.akhandaLabel)
        akhandaHint = findViewById(R.id.akhandaHint)
        akhandaSwitch = findViewById(R.id.akhandaSwitch)
        setImage = findViewById(R.id.setImage)
        setLabel = findViewById(R.id.setLabel)
        setName = findViewById(R.id.setName)
        setDays = findViewById(R.id.setDays)
        fiveMysteriesLabel = findViewById(R.id.fiveMysteriesLabel)
        mysteryList = findViewById(R.id.mysteryList)
        startButton = findViewById(R.id.startButton)
        changeSetButton = findViewById(R.id.changeSetButton)

        languageToggle.check(if (lang == Lang.ML) R.id.langMalayalam else R.id.langEnglish)
        languageToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            lang = if (checkedId == R.id.langMalayalam) Lang.ML else Lang.EN
            Settings.setLang(this, lang)
            render()
        }

        akhandaSwitch.isChecked = Settings.akhanda(this)
        akhandaSwitch.setOnCheckedChangeListener { _, on -> Settings.setAkhanda(this, on) }

        startButton.setOnClickListener {
            startActivity(
                PrayerActivity.intent(
                    this, selectedSet, lang,
                    hailMarysPerDecade = if (akhandaSwitch.isChecked) RosarySequence.AKHANDA else RosarySequence.STANDARD,
                )
            )
        }
        changeSetButton.setOnClickListener { chooseSet() }
    }

    override fun onResume() {
        super.onResume()
        render() // also refreshes the date if the app was left open past midnight
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SET, selectedSet.name)
    }

    private fun render() {
        val ui = Ui.of(lang)
        appTitle.text = ui.appName
        dateText.text = SimpleDateFormat("EEEE, MMMM d", lang.locale).format(Date())
        akhandaLabel.text = ui.akhanda
        akhandaHint.text = ui.akhandaHint
        fiveMysteriesLabel.text = ui.fiveMysteries
        startButton.text = ui.begin
        changeSetButton.text = ui.changeMysteries

        val isToday = selectedSet == MysterySet.forToday()
        setLabel.text = if (isToday) ui.todaysMysteries else ui.selectedMysteries
        setName.text = selectedSet.displayName(lang)
        setImage.setImageResource(selectedSet.picture(0))
        setDays.text = selectedSet.days(lang)

        mysteryList.removeAllViews()
        val inflater = LayoutInflater.from(this)
        selectedSet.mysteries.forEachIndexed { i, mystery ->
            val row = inflater.inflate(R.layout.item_mystery, mysteryList, false)
            row.findViewById<TextView>(R.id.mysteryNumber).text = (i + 1).toString()
            row.findViewById<ImageView>(R.id.mysteryImage).setImageResource(selectedSet.picture(i))
            row.findViewById<TextView>(R.id.mysteryTitle).text = mystery.title(lang)
            row.findViewById<TextView>(R.id.mysteryFruit).text = "${ui.fruit}: ${mystery.fruit(lang)}"
            mysteryList.addView(row)
        }
    }

    private fun chooseSet() {
        val ui = Ui.of(lang)
        val sets = MysterySet.values()
        val today = MysterySet.forToday()
        val names = sets.map { if (it == today) "${it.displayName(lang)} (${ui.today})" else it.displayName(lang) }
            .toTypedArray()
        MaterialAlertDialogBuilder(this)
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
