package com.holyrosary.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var selectedSet: MysterySet = MysterySet.forToday()

    private lateinit var dateText: TextView
    private lateinit var setLabel: TextView
    private lateinit var setName: TextView
    private lateinit var setDays: TextView
    private lateinit var mysteryList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        savedInstanceState?.getString(KEY_SET)?.let { name ->
            MysterySet.values().firstOrNull { it.name == name }?.let { selectedSet = it }
        }

        dateText = findViewById(R.id.dateText)
        setLabel = findViewById(R.id.setLabel)
        setName = findViewById(R.id.setName)
        setDays = findViewById(R.id.setDays)
        mysteryList = findViewById(R.id.mysteryList)

        findViewById<Button>(R.id.startButton).setOnClickListener {
            startActivity(
                Intent(this, PrayerActivity::class.java)
                    .putExtra(PrayerActivity.EXTRA_SET, selectedSet.name)
            )
        }
        findViewById<Button>(R.id.changeSetButton).setOnClickListener { chooseSet() }
    }

    override fun onResume() {
        super.onResume()
        // Refresh in case the app was left open past midnight.
        dateText.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SET, selectedSet.name)
    }

    private fun render() {
        val isToday = selectedSet == MysterySet.forToday()
        setLabel.text = if (isToday) "TODAY'S MYSTERIES" else "SELECTED MYSTERIES"
        setName.text = selectedSet.displayName
        setDays.text = selectedSet.days

        mysteryList.removeAllViews()
        val inflater = LayoutInflater.from(this)
        selectedSet.mysteries.forEachIndexed { i, mystery ->
            val row = inflater.inflate(R.layout.item_mystery, mysteryList, false)
            row.findViewById<TextView>(R.id.mysteryNumber).text = (i + 1).toString()
            row.findViewById<TextView>(R.id.mysteryTitle).text = mystery.title
            row.findViewById<TextView>(R.id.mysteryFruit).text = "Fruit: ${mystery.fruit}"
            mysteryList.addView(row)
        }
    }

    private fun chooseSet() {
        val sets = MysterySet.values()
        val today = MysterySet.forToday()
        val names = sets.map { if (it == today) "${it.displayName} (today)" else it.displayName }
            .toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Choose mysteries")
            .setSingleChoiceItems(names, sets.indexOf(selectedSet)) { dialog, which ->
                selectedSet = sets[which]
                render()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        private const val KEY_SET = "selected_set"
    }
}
