package com.holyrosary.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Walks through the Rosary one prayer at a time, counting beads and decades.
 * Prayers advance with the Next button, or by voice when Listen is on.
 */
class PrayerActivity : AppCompatActivity(), VoiceListener.Callback {

    private lateinit var set: MysterySet
    private lateinit var lang: Lang
    private lateinit var ui: UiText
    private var hailMarysPerDecade = RosarySequence.STANDARD
    private var skipOpening = false
    /** Sets already prayed in this sitting (so "another day's mysteries" offers the rest). */
    private lateinit var prayedSets: ArrayList<String>
    private lateinit var steps: List<RosaryStep>
    private var index = 0
    private var completed = false

    private lateinit var matcher: PrayerMatcher
    private lateinit var voice: PrayerListener
    /** The user turned listening on (kept while the app is paused). */
    private var voiceWanted = false
    private var mlFallbackChosen = false

    private lateinit var stageText: TextView
    private lateinit var mysteryTitle: TextView
    private lateinit var mysterySubtitle: TextView
    private lateinit var prayerName: TextView
    private lateinit var prayerText: TextView
    private lateinit var prayerScroll: ScrollView
    private lateinit var counterText: TextView
    private lateinit var mysteryImage: ImageView
    private lateinit var rosaryView: RosaryView
    private lateinit var loopLabel: TextView
    private lateinit var decadeDots: android.widget.LinearLayout
    private lateinit var mysterySetHeader: TextView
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
        skipOpening = intent.getBooleanExtra(EXTRA_SKIP_OPENING, false)
        prayedSets = intent.getStringArrayListExtra(EXTRA_PRAYED) ?: arrayListOf()
        steps = RosarySequence.build(
            set, lang, hailMarysPerDecade,
            includeOpening = !skipOpening,
        )
        val resumeIndex = intent.getIntExtra(EXTRA_RESUME_INDEX, -1)
        index = (savedInstanceState?.getInt(KEY_INDEX) ?: if (resumeIndex >= 0) resumeIndex else 0)
            .coerceIn(0, steps.lastIndex)
        voiceWanted = savedInstanceState?.getBoolean(KEY_VOICE) ?: false
        matcher = PrayerMatcher(steps)
        // English: Vosk, fully offline. Malayalam: AI4Bharat IndicConformer (sherpa-onnx) when downloaded, or Google SpeechRecognizer fallback.
        voice = createVoiceListener()

        stageText = findViewById(R.id.stageText)
        mysteryTitle = findViewById(R.id.mysteryTitle)
        mysterySubtitle = findViewById(R.id.mysterySubtitle)
        prayerName = findViewById(R.id.prayerName)
        prayerText = findViewById(R.id.prayerText)
        prayerScroll = findViewById(R.id.prayerScroll)
        counterText = findViewById(R.id.counterText)
        mysteryImage = findViewById(R.id.mysteryImage)
        rosaryView = findViewById(R.id.rosaryView)
        loopLabel = findViewById(R.id.loopLabel)
        decadeDots = findViewById(R.id.decadeDots)
        mysterySetHeader = findViewById(R.id.mysterySetHeader)
        mysterySetHeader.text = set.displayName(lang)
        previousButton = findViewById(R.id.previousButton)
        nextButton = findViewById(R.id.nextButton)
        micButton = findViewById(R.id.micButton)
        heardText = findViewById(R.id.heardText)
        alertBanner = findViewById(R.id.alertBanner)

        findViewById<Button>(R.id.closeButton).text = ui.end
        previousButton.text = ui.back


        nextButton.setOnClickListener {
            matcher.skipHeard()
            advance()
        }
        previousButton.setOnClickListener {
            matcher.skipHeard()
            if (index > 0) {
                index--
                autosave()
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
        autosave()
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

    private fun createVoiceListener(): PrayerListener = when {
        lang != Lang.ML -> VoiceListener(this, this)
        ModelManager.isMalayalamVoiceReady(this) -> SherpaMalayalamListener(this, this)
        else -> AndroidSpeechListener(this, lang.speechTag, this)
    }

    private fun toggleVoice() {
        if (voiceWanted) {
            voiceWanted = false
            voice.stop()
            heardText.visibility = View.GONE
            updateMicButton()
        } else if (hasMicPermission()) {
            beginVoiceOrPromptMl()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun beginVoiceOrPromptMl() {
        if (lang == Lang.ML && !ModelManager.isMalayalamVoiceReady(this) && !mlFallbackChosen) {
            MaterialAlertDialogBuilder(this)
                .setTitle(ui.mlVoicePromptTitle)
                .setMessage(ui.mlVoicePromptBody)
                .setPositiveButton(ui.downloadOffline) { _, _ -> downloadMlModelAndListen() }
                .setNeutralButton(ui.useGoogleVoice) { _, _ ->
                    mlFallbackChosen = true
                    startVoice()
                }
                .setNegativeButton(ui.cancel, null)
                .show()
            return
        }
        startVoice()
    }

    private fun downloadMlModelAndListen() {
        val cancelFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        val progressBar = com.google.android.material.progressindicator.LinearProgressIndicator(this).apply {
            isIndeterminate = true
            setPadding(48, 32, 48, 16)
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(ui.mlVoicePromptTitle)
            .setMessage(ui.downloading)
            .setView(progressBar)
            .setCancelable(false)
            .setNegativeButton(ui.cancel) { _, _ -> cancelFlag.set(true) }
            .show()

        ModelManager.downloadMalayalamVoice(
            context = this,
            cancelFlag = cancelFlag,
            onProgress = { pct ->
                if (!isFinishing && !isDestroyed) {
                    progressBar.isIndeterminate = false
                    progressBar.progress = pct
                    dialog.setMessage("${ui.downloading} $pct%")
                }
            },
            onComplete = { result ->
                if (isFinishing || isDestroyed) return@downloadMalayalamVoice
                dialog.dismiss()
                result.onSuccess {
                    voice.stop()
                    voice = createVoiceListener()
                    startVoice()
                }.onFailure {
                    if (!cancelFlag.get()) {
                        Toast.makeText(this, ui.downloadFailed, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    private fun startVoice() {
        if (lang == Lang.ML && ModelManager.isMalayalamVoiceReady(this) && voice is AndroidSpeechListener) {
            voice.stop()
            voice = SherpaMalayalamListener(this, this)
        }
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
        autosave()
        render()
        when {
            finished.completesDecade -> onDecadeHailMarysDone(finished)
            // Akhanda Japamala: a short buzz at every 10 on the way to 50.
            finished.hailMaryTotal > RosarySequence.STANDARD && finished.hailMaryNumber % 10 == 0 -> tick()
        }
    }

    private fun autosave() {
        if (completed) return
        RosaryProgress.save(
            this,
            SavedRosary(
                set = set,
                lang = lang,
                hailMarysPerDecade = hailMarysPerDecade,
                skipOpening = skipOpening,
                prayedSets = prayedSets.toList(),
                stepIndex = index,
                updatedAt = System.currentTimeMillis(),
            ),
        )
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
        // Opening prayers show the first mystery's picture, closing prayers the last one's.
        mysteryImage.setImageResource(set.picture(d.coerceIn(0, 4)))
        if (inDecade) {
            val mystery = set.mysteries[d]
            mysteryTitle.text = mystery.title(lang)
            mysterySubtitle.text = "${set.mysteryLabel(d, lang)} · ${ui.fruit}: ${mystery.fruit(lang)}"
        } else {
            mysteryTitle.text = set.displayName(lang)
            mysterySubtitle.text = set.days(lang)
        }

        prayerName.text = step.prayerName
        val splitIdx = step.text.indexOf("\n\n")
        if (splitIdx > 0 && step.kind == PrayerKind.HAIL_MARY) {
            val sp = android.text.SpannableString(step.text)
            sp.setSpan(
                android.text.style.StyleSpan(android.graphics.Typeface.ITALIC),
                splitIdx + 2,
                step.text.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            prayerText.text = sp
        } else {
            prayerText.text = step.text
        }
        prayerScroll.scrollTo(0, 0)

        loopLabel.text = step.prayerName
        rosaryView.show(step)

        val hailMaryTotal = when {
            d == RosarySequence.OPENING -> 3
            inDecade -> hailMarysPerDecade
            else -> 0
        }
        val beadsSaid = steps.subList(0, index + 1).count { it.decade == d && it.hailMaryNumber > 0 }
        counterText.text = when {
            step.hailMaryNumber > 0 -> ui.hailMaryCount(step.hailMaryNumber, step.hailMaryTotal)
            hailMaryTotal > 0 -> ui.hailMarysSaid(beadsSaid, hailMaryTotal)
            else -> ""
        }
        counterText.visibility = if (counterText.text.isEmpty()) View.GONE else View.VISIBLE

        renderDecadeDots(inDecade, hailMaryTotal, step.hailMaryNumber, beadsSaid)

        rosaryView.contentDescription = counterText.text.ifEmpty { step.prayerName }
        previousButton.isEnabled = index > 0
        nextButton.text = if (index == steps.lastIndex) ui.finish else ui.next
    }

    private fun renderDecadeDots(inDecade: Boolean, total: Int, currentNum: Int, beadsSaid: Int) {
        if (!inDecade || total != RosarySequence.STANDARD) {
            decadeDots.visibility = View.GONE
            return
        }
        decadeDots.visibility = View.VISIBLE
        decadeDots.removeAllViews()
        val density = resources.displayMetrics.density
        val dotPx = (6 * density).toInt()
        val activePx = (8 * density).toInt()
        val marginPx = (3 * density).toInt()
        for (i in 1..10) {
            val isCurrent = i == currentNum
            val isSaid = i < currentNum || (currentNum == 0 && i <= beadsSaid)
            val dot = View(this).apply {
                val size = if (isCurrent) activePx else dotPx
                layoutParams = android.widget.LinearLayout.LayoutParams(size, size).apply {
                    marginStart = marginPx
                    marginEnd = marginPx
                }
                setBackgroundResource(if (isCurrent || isSaid) R.drawable.bg_bead_prayed else R.drawable.bg_bead_unprayed)
                alpha = when {
                    isCurrent -> 1f
                    isSaid -> 0.55f
                    else -> 0.85f
                }
            }
            decadeDots.addView(dot)
        }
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
        RosaryProgress.clear(this)
        PrayerLog.record(this, set, steps.count { it.kind == PrayerKind.HAIL_MARY })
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
        if (index == 0 && !skipOpening) {
            RosaryProgress.clear(this)
            finish()
            return
        }
        autosave()
        MaterialAlertDialogBuilder(this)
            .setTitle(ui.endTitle)
            .setMessage(ui.endMessage)
            .setPositiveButton(ui.endConfirm) { _, _ -> finish() }
            .setNegativeButton(ui.keepPraying, null)
            .setNeutralButton(ui.discard) { _, _ ->
                RosaryProgress.clear(this)
                finish()
            }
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

    companion object {
        const val EXTRA_SET = "mystery_set"
        const val EXTRA_LANG = "lang"
        const val EXTRA_PER_DECADE = "hail_marys_per_decade"
        const val EXTRA_SKIP_OPENING = "skip_opening"
        const val EXTRA_PRAYED = "prayed_sets"
        const val EXTRA_RESUME_INDEX = "resume_index"

        fun intent(
            context: Context,
            set: MysterySet,
            lang: Lang,
            hailMarysPerDecade: Int = RosarySequence.STANDARD,
            skipOpening: Boolean = false,
            prayed: ArrayList<String> = arrayListOf(),
            resumeIndex: Int = -1,
        ): Intent = Intent(context, PrayerActivity::class.java)
            .putExtra(EXTRA_SET, set.name)
            .putExtra(EXTRA_LANG, lang.name)
            .putExtra(EXTRA_PER_DECADE, hailMarysPerDecade)
            .putExtra(EXTRA_SKIP_OPENING, skipOpening)
            .putStringArrayListExtra(EXTRA_PRAYED, prayed)
            .putExtra(EXTRA_RESUME_INDEX, resumeIndex)

        private const val KEY_INDEX = "step_index"
        private const val KEY_VOICE = "voice_on"
        private const val BANNER_MS = 6000L
    }
}
