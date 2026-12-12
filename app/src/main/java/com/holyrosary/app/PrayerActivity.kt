package com.holyrosary.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * Walks through the Rosary one prayer at a time, counting beads and decades.
 * Prayers advance with the Next button, or by voice when Listen is on.
 */
class PrayerActivity : AppCompatActivity(), VoiceListener.Callback {

    private lateinit var set: MysterySet
    private lateinit var lang: Lang
    private lateinit var ui: UiText
    private var hailMarysPerDecade = RosarySequence.STANDARD
    /** Sets already prayed in this sitting (so "another day's mysteries" offers the rest). */
    private lateinit var prayedSets: ArrayList<String>
    private lateinit var steps: List<RosaryStep>
    private var index = 0
    private var completed = false

    private lateinit var matcher: PrayerMatcher
    private lateinit var voice: PrayerListener
    /** The user turned listening on (kept while the app is paused). */
    private var voiceWanted = false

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
    private lateinit var micButton: Button
    private lateinit var heardText: TextView
    private lateinit var alertBanner: TextView
    private val hideBanner = Runnable { alertBanner.visibility = View.GONE }

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoice()
            } else {
                Toast.makeText(this, ui.micNeeded, Toast.LENGTH_LONG).show()
            }
        }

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
        lang = Lang.values().firstOrNull { it.name == intent.getStringExtra(EXTRA_LANG) } ?: Lang.EN
        ui = Ui.of(lang)
        hailMarysPerDecade = intent.getIntExtra(EXTRA_PER_DECADE, RosarySequence.STANDARD)
        prayedSets = intent.getStringArrayListExtra(EXTRA_PRAYED) ?: arrayListOf()
        steps = RosarySequence.build(
            set, lang, hailMarysPerDecade,
            includeOpening = !intent.getBooleanExtra(EXTRA_SKIP_OPENING, false),
        )
        index = (savedInstanceState?.getInt(KEY_INDEX) ?: 0).coerceIn(0, steps.lastIndex)
        voiceWanted = savedInstanceState?.getBoolean(KEY_VOICE) ?: false
        matcher = PrayerMatcher(steps)
        // English: Vosk, fully offline. Malayalam: the phone's speech recognition (Vosk has no Malayalam).
        voice = if (lang == Lang.ML) AndroidSpeechListener(this, lang.speechTag, this) else VoiceListener(this, this)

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
        micButton = findViewById(R.id.micButton)
        heardText = findViewById(R.id.heardText)
        alertBanner = findViewById(R.id.alertBanner)

        findViewById<Button>(R.id.closeButton).text = ui.end
        previousButton.text = ui.back

        addDots(findViewById(R.id.decadeRow), 5, 12, decadeDots)
        addDots(beadRow, 10, 20, beads)
        overallProgress.max = steps.size

        nextButton.setOnClickListener {
            matcher.skipHeard()
            advance()
        }
        previousButton.setOnClickListener {
            matcher.skipHeard()
            if (index > 0) {
                index--
                render()
            }
        }
        micButton.setOnClickListener { toggleVoice() }
        findViewById<Button>(R.id.closeButton).setOnClickListener { confirmExit() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmExit()
        })

        render()
        updateMicButton()
    }

    override fun onResume() {
        super.onResume()
        if (voiceWanted && !completed && hasMicPermission()) startVoice()
    }

    override fun onPause() {
        super.onPause()
        voice.stop() // never listen in the background; resumes in onResume
    }

    override fun onDestroy() {
        super.onDestroy()
        voice.stop()
        alertBanner.removeCallbacks(hideBanner)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_INDEX, index)
        outState.putBoolean(KEY_VOICE, voiceWanted)
    }

    // ---- Voice tracking ----

    private fun hasMicPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun toggleVoice() {
        if (voiceWanted) {
            voiceWanted = false
            voice.stop()
            heardText.visibility = View.GONE
            updateMicButton()
        } else if (hasMicPermission()) {
            startVoice()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoice() {
        voiceWanted = true
        heardText.visibility = View.VISIBLE
        if (!voice.isListening) heardText.text = ui.preparingVoice
        updateMicButton()
        voice.start()
    }

    private fun updateMicButton() {
        micButton.text = if (voiceWanted) ui.stopListening else ui.listen
    }

    override fun onListening() {
        heardText.text = ui.listening
    }

    override fun onHeard(text: String, isFinal: Boolean) {
        if (completed || text.isBlank()) return
        heardText.text = ui.heard + text.split(" ").takeLast(8).joinToString(" ")
        val prayersSaid = matcher.process(text, index, isFinal)
        repeat(prayersSaid) { if (!completed) advance() }
    }

    override fun onVoiceError(message: String) {
        voiceWanted = false
        updateMicButton()
        heardText.visibility = View.VISIBLE
        heardText.text = message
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
        when {
            finished.completesDecade -> onDecadeHailMarysDone(finished)
            // Akhanda Japamala: a short buzz at every 10 on the way to 50.
            finished.hailMaryTotal > RosarySequence.STANDARD && finished.hailMaryNumber % 10 == 0 -> tick()
        }
    }

    private fun render() {
        val step = steps[index]
        val d = step.decade
        val inDecade = d in 0..4

        stageText.text = when (d) {
            RosarySequence.OPENING -> ui.openingPrayers
            RosarySequence.CLOSING -> ui.closingPrayers
            else -> ui.decadeOf(d + 1)
        }
        if (inDecade) {
            val mystery = set.mysteries[d]
            mysteryTitle.text = mystery.title(lang)
            mysterySubtitle.text = "${set.mysteryLabel(d, lang)} · ${ui.fruit}: ${mystery.fruit(lang)}"
        } else {
            mysteryTitle.text = set.displayName(lang)
            mysterySubtitle.text = set.days(lang)
        }

        prayerName.text = step.prayerName
        prayerText.text = step.text
        prayerScroll.scrollTo(0, 0)

        // Decade dots: done = gold, current = blue ring, upcoming = grey ring
        decadeDots.forEachIndexed { i, dot ->
            val done = d == RosarySequence.CLOSING || (inDecade && i < d)
            styleDot(dot, filled = done, current = inDecade && i == d)
        }

        // Hail Mary beads for the current section. With 50 per mystery the 10 beads
        // show the current group of ten.
        val hailMaryTotal = when {
            d == RosarySequence.OPENING -> 3
            inDecade -> hailMarysPerDecade
            else -> 0
        }
        val beadTotal = minOf(hailMaryTotal, 10)
        val beadsSaid = steps.subList(0, index + 1).count { it.decade == d && it.hailMaryNumber > 0 }
        val (filledBeads, currentBead) = when {
            step.hailMaryNumber > 0 -> {
                val inGroup = (step.hailMaryNumber - 1) % 10 + 1
                inGroup to inGroup
            }
            beadsSaid >= hailMaryTotal -> beadTotal to 0 // all said (Glory Be, O My Jesus)
            else -> 0 to 0
        }
        beadRow.visibility = if (beadTotal > 0) View.VISIBLE else View.GONE
        beads.forEachIndexed { i, bead ->
            bead.visibility = if (i < beadTotal) View.VISIBLE else View.GONE
            styleDot(bead, filled = i < filledBeads, current = i + 1 == currentBead)
        }
        counterText.text = when {
            step.hailMaryNumber > 0 -> ui.hailMaryCount(step.hailMaryNumber, step.hailMaryTotal)
            hailMaryTotal > 0 -> ui.hailMarysSaid(beadsSaid, hailMaryTotal)
            else -> ""
        }
        counterText.visibility = if (counterText.text.isEmpty()) View.GONE else View.VISIBLE

        overallProgress.setProgressCompat(index + 1, true)
        previousButton.isEnabled = index > 0
        nextButton.text = if (index == steps.lastIndex) ui.finish else ui.next
    }

    /** All Hail Marys of a mystery done: buzz, chime and show a banner (no pop-up, so voice keeps going). */
    private fun onDecadeHailMarysDone(step: RosaryStep) {
        alert()
        alertBanner.text = ui.decadeDoneBanner(step.hailMaryTotal, set.mysteryLabel(step.decade, lang))
        alertBanner.visibility = View.VISIBLE
        alertBanner.removeCallbacks(hideBanner)
        alertBanner.postDelayed(hideBanner, BANNER_MS)
    }

    private fun onRosaryComplete() {
        completed = true
        voiceWanted = false
        voice.stop()
        updateMicButton()
        alert()
        val prayed = prayedSets + set.name
        val remaining = MysterySet.values().filter { it.name !in prayed }
        val blessing = ui.prayedBlessing(set.displayName(lang))
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(ui.rosaryComplete)
            .setCancelable(false)
        if (remaining.isEmpty()) {
            dialog.setMessage(blessing).setPositiveButton(ui.done) { _, _ -> finish() }
        } else {
            dialog.setMessage("$blessing\n\n${ui.anotherDay}")
                .setPositiveButton(ui.yes) { _, _ -> chooseNextSet(remaining, ArrayList(prayed)) }
                .setNegativeButton(ui.no) { _, _ -> finish() }
        }
        dialog.show()
    }

    /** Offer the sets not yet prayed; the chosen one starts straight at its first mystery. */
    private fun chooseNextSet(remaining: List<MysterySet>, prayed: ArrayList<String>) {
        MaterialAlertDialogBuilder(this)
            .setTitle(ui.chooseMysteries)
            .setCancelable(false)
            .setItems(remaining.map { it.displayName(lang) }.toTypedArray()) { _, which ->
                startActivity(
                    intent(
                        this, remaining[which], lang, hailMarysPerDecade,
                        skipOpening = true, prayed = prayed,
                    )
                )
                finish()
            }
            .setNegativeButton(ui.cancel) { _, _ -> finish() }
            .show()
    }

    private fun confirmExit() {
        if (index == 0) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(ui.endTitle)
            .setMessage(ui.endMessage)
            .setPositiveButton(ui.endConfirm) { _, _ -> finish() }
            .setNegativeButton(ui.keepPraying, null)
            .show()
    }

    /** A short single buzz (every 10 in Akhanda Japamala). */
    private fun tick() = vibrate(longArrayOf(0, 120))

    /** Vibrate and play the notification sound. */
    private fun alert() {
        vibrate(longArrayOf(0, 300, 150, 300))
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(applicationContext, uri)?.play()
        } catch (e: Exception) {
            // No sound available; the vibration and banner are enough.
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(pattern: LongArray) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                vibrator.vibrate(pattern, -1)
            }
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
        const val EXTRA_LANG = "lang"
        const val EXTRA_PER_DECADE = "hail_marys_per_decade"
        const val EXTRA_SKIP_OPENING = "skip_opening"
        const val EXTRA_PRAYED = "prayed_sets"

        fun intent(
            context: Context,
            set: MysterySet,
            lang: Lang,
            hailMarysPerDecade: Int = RosarySequence.STANDARD,
            skipOpening: Boolean = false,
            prayed: ArrayList<String> = arrayListOf(),
        ): Intent = Intent(context, PrayerActivity::class.java)
            .putExtra(EXTRA_SET, set.name)
            .putExtra(EXTRA_LANG, lang.name)
            .putExtra(EXTRA_PER_DECADE, hailMarysPerDecade)
            .putExtra(EXTRA_SKIP_OPENING, skipOpening)
            .putStringArrayListExtra(EXTRA_PRAYED, prayed)

        private const val KEY_INDEX = "step_index"
        private const val KEY_VOICE = "voice_on"
        private const val BANNER_MS = 6000L
    }
}
