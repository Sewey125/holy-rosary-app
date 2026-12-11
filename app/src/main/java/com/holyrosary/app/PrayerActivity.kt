package com.holyrosary.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator

/** Walks through the Rosary one prayer at a time, counting beads and decades. */
class PrayerActivity : AppCompatActivity() {

    private lateinit var set: MysterySet
    private lateinit var steps: List<RosaryStep>
    private var index = 0

    private lateinit var stageText: TextView
    private lateinit var mysteryTitle: TextView
    private lateinit var mysterySubtitle: TextView
    private lateinit var prayerName: TextView
    private lateinit var prayerText: TextView
    private lateinit var prayerScroll: ScrollView
    private lateinit var counterText: TextView
    private lateinit var beadRow: LinearLayout
    private lateinit var overallProgress: LinearProgressIndicator
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button

    private val decadeDots = mutableListOf<View>()
    private val beads = mutableListOf<View>()

    private val gold by lazy { ContextCompat.getColor(this, R.color.rosary_gold) }
    private val blue by lazy { ContextCompat.getColor(this, R.color.rosary_blue) }
    private val empty by lazy { ContextCompat.getColor(this, R.color.bead_empty) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prayer)
        // Don't let the screen sleep in the middle of a decade.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        set = intent.getStringExtra(EXTRA_SET)
            ?.let { name -> MysterySet.values().firstOrNull { it.name == name } }
            ?: MysterySet.forToday()
        steps = RosarySequence.build(set)
        index = (savedInstanceState?.getInt(KEY_INDEX) ?: 0).coerceIn(0, steps.lastIndex)

        stageText = findViewById(R.id.stageText)
        mysteryTitle = findViewById(R.id.mysteryTitle)
        mysterySubtitle = findViewById(R.id.mysterySubtitle)
        prayerName = findViewById(R.id.prayerName)
        prayerText = findViewById(R.id.prayerText)
        prayerScroll = findViewById(R.id.prayerScroll)
        counterText = findViewById(R.id.counterText)
        beadRow = findViewById(R.id.beadRow)
        overallProgress = findViewById(R.id.overallProgress)
        previousButton = findViewById(R.id.previousButton)
        nextButton = findViewById(R.id.nextButton)

        addDots(findViewById(R.id.decadeRow), 5, 12, decadeDots)
        addDots(beadRow, 10, 20, beads)
        overallProgress.max = steps.size

        nextButton.setOnClickListener { advance() }
        previousButton.setOnClickListener {
            if (index > 0) {
                index--
                render()
            }
        }
        findViewById<Button>(R.id.closeButton).setOnClickListener { confirmExit() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmExit()
        })

        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_INDEX, index)
    }

    /** Called when the current prayer has been said. */
    private fun advance() {
        val finished = steps[index]
        if (index == steps.lastIndex) {
            onRosaryComplete()
            return
        }
        index++
        render()
        if (finished.endsDecade) onDecadeComplete(finished.decade)
    }

    private fun render() {
        val step = steps[index]
        val d = step.decade
        val inDecade = d in 0..4

        stageText.text = when (d) {
            RosarySequence.OPENING -> "OPENING PRAYERS"
            RosarySequence.CLOSING -> "CLOSING PRAYERS"
            else -> "DECADE ${d + 1} OF 5"
        }
        if (inDecade) {
            val mystery = set.mysteries[d]
            mysteryTitle.text = mystery.title
            mysterySubtitle.text = "${MysterySet.ordinal(d)} ${set.singular} Mystery · Fruit: ${mystery.fruit}"
        } else {
            mysteryTitle.text = set.displayName
            mysterySubtitle.text = set.days
        }

        prayerName.text = step.prayerName
        prayerText.text = step.text
        prayerScroll.scrollTo(0, 0)

        // Decade dots: done = gold, current = blue ring, upcoming = grey ring
        decadeDots.forEachIndexed { i, dot ->
            val done = d == RosarySequence.CLOSING || (inDecade && i < d)
            styleDot(dot, filled = done, current = inDecade && i == d)
        }

        // Hail Mary beads for the current section
        val beadTotal = when {
            d == RosarySequence.OPENING -> 3
            inDecade -> 10
            else -> 0
        }
        val beadsSaid = steps.subList(0, index + 1).count { it.decade == d && it.hailMaryNumber > 0 }
        beadRow.visibility = if (beadTotal > 0) View.VISIBLE else View.GONE
        beads.forEachIndexed { i, bead ->
            bead.visibility = if (i < beadTotal) View.VISIBLE else View.GONE
            styleDot(bead, filled = i < beadsSaid, current = i + 1 == step.hailMaryNumber)
        }
        counterText.text = when {
            step.hailMaryNumber > 0 -> "Hail Mary ${step.hailMaryNumber} of ${step.hailMaryTotal}"
            beadTotal > 0 -> "$beadsSaid of $beadTotal Hail Marys"
            else -> ""
        }
        counterText.visibility = if (counterText.text.isEmpty()) View.GONE else View.VISIBLE

        overallProgress.setProgressCompat(index + 1, true)
        previousButton.isEnabled = index > 0
        nextButton.text = if (index == steps.lastIndex) "Finish" else getString(R.string.next)
    }

    private fun onDecadeComplete(decade: Int) {
        alert()
        val mystery = set.mysteries[decade]
        val next = if (decade < 4) {
            "Next: the ${MysterySet.ordinal(decade + 1).lowercase()} mystery, ${set.mysteries[decade + 1].title}."
        } else {
            "All five mysteries are prayed. Continue with the closing prayers."
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("${MysterySet.ordinal(decade)} ${set.singular} Mystery complete")
            .setMessage("${mystery.title}\n\n$next")
            .setPositiveButton("Continue", null)
            .show()
    }

    private fun onRosaryComplete() {
        alert()
        MaterialAlertDialogBuilder(this)
            .setTitle("Rosary complete")
            .setMessage("You have prayed ${set.displayName.replaceFirstChar { it.lowercase() }}. May God bless you.")
            .setCancelable(false)
            .setPositiveButton("Done") { _, _ -> finish() }
            .show()
    }

    private fun confirmExit() {
        if (index == 0) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("End the Rosary?")
            .setMessage("Your place will not be saved.")
            .setPositiveButton("End") { _, _ -> finish() }
            .setNegativeButton("Keep praying", null)
            .show()
    }

    /** Vibrate and play the notification sound. */
    @Suppress("DEPRECATION")
    private fun alert() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val pattern = longArrayOf(0, 300, 150, 300)
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                vibrator.vibrate(pattern, -1)
            }
        }
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(applicationContext, uri)?.play()
        } catch (e: Exception) {
            // No sound available; the vibration and dialog are enough.
        }
    }

    private fun addDots(row: LinearLayout, count: Int, sizeDp: Int, into: MutableList<View>) {
        val size = dp(sizeDp)
        val margin = dp(if (sizeDp > 14) 4 else 6)
        repeat(count) {
            val dot = View(this)
            dot.layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = margin
                marginEnd = margin
            }
            row.addView(dot)
            into += dot
        }
    }

    private fun styleDot(dot: View, filled: Boolean, current: Boolean) {
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (filled) gold else Color.TRANSPARENT)
            setStroke(dp(2), if (current) blue else if (filled) gold else empty)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_SET = "mystery_set"
        private const val KEY_INDEX = "step_index"
    }
}
