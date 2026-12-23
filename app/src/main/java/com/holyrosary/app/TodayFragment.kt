package com.holyrosary.app

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/** Today: the liturgical day, the Mass readings, daily prayers and the Rosary. */
class TodayFragment : Fragment(R.layout.fragment_today) {

    private lateinit var lang: Lang
    private lateinit var ui: UiText
    private var speaker: Speaker? = null
    private var gospelText: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        lang = Settings.lang(context)
        ui = Ui.of(lang)
        val today = Date()

        view.findViewById<TextView>(R.id.todayDate).text =
            SimpleDateFormat("EEEE, d MMMM yyyy", lang.locale).format(today)

        // The Church's day: feast and season, in the liturgical colour
        val day = LiturgicalCalendar.dayFor(context, today)
        val pill = view.findViewById<TextView>(R.id.seasonPill)
        val feast = view.findViewById<TextView>(R.id.feastName)
        if (day != null) {
            view.findViewById<TextView>(R.id.todayTitle).text = day.latin.ifBlank { ui.todayTitle }
            // A memorial on a weekday: the weekday's Latin title, then the saint underneath
            feast.text = day.displayName + "." +
                (if (day.rankLabel.isNotBlank() && day.rank != "SOLEMNITY") "  ·  " + day.rankLabel else "")
            pill.text = day.season.ifBlank { day.color.lowercase() }
            val dot = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(day.colorArgb.toInt())
                setStroke(dp(1), 0x55000000)
                setSize(dp(10), dp(10))
            }
            pill.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null)
            pill.backgroundTintList = android.content.res.ColorStateList.valueOf(SeasonTheme.today(requireActivity()).pill)
            view.findViewById<ImageView>(R.id.readingsImage).setImageResource(day.picture)
        } else {
            view.findViewById<TextView>(R.id.todayTitle).text = ui.todayTitle
            pill.visibility = View.GONE
            feast.visibility = View.GONE
            view.findViewById<ImageView>(R.id.readingsImage).setImageResource(R.drawable.mystery_proclamation)
        }

        // The Syro-Malabar season, feast and fast
        val syro = SyroMalabarCalendar.dayFor(today)
        view.findViewById<TextView>(R.id.riteSeason).apply {
            visibility = View.VISIBLE
            text = listOfNotNull(
                ui.syroMalabar + ": " + ui.seasonWeek(syro.season.name(lang), syro.week),
                syro.feast(lang),
                syro.fast(lang),
            ).joinToString(" · ")
        }
        view.findViewById<View>(R.id.calendarButton).setOnClickListener {
            startActivity(Intent(context, CalendarActivity::class.java))
        }

        // Daily Mass readings
        view.findViewById<TextView>(R.id.readingsHeader).text = ui.dailyReadings
        view.findViewById<TextView>(R.id.viewPreviousReadings).apply {
            text = ui.viewPrevious
            setOnClickListener {
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time
                startActivity(ReadingsActivity.intent(context, yesterday))
            }
        }
        view.findViewById<View>(R.id.readingsCard).setOnClickListener {
            startActivity(ReadingsActivity.intent(context, today))
        }
        val play = view.findViewById<ImageButton>(R.id.playButton)
        speaker = Speaker(context) { speaking ->
            play.setImageResource(if (speaking) R.drawable.ic_stop else R.drawable.ic_play)
        }
        play.setOnClickListener {
            val s = speaker ?: return@setOnClickListener
            when {
                s.speaking -> s.stop()
                gospelText != null -> s.speak(gospelText!!)
                else -> loadReadings(view, today)
            }
        }
        loadReadings(view, today)

        // Daily prayers
        view.findViewById<TextView>(R.id.prayersHeader).text = ui.dailyPrayers
        view.findViewById<TextView>(R.id.viewAllPrayers).apply {
            text = ui.viewAll
            setOnClickListener { (activity as? MainActivity)?.selectTab(R.id.nav_prayers) }
        }
        val chips = view.findViewById<LinearLayout>(R.id.prayerChips)
        val inflater = LayoutInflater.from(context)
        PrayerBook.DAILY.map(PrayerBook::byId).forEach { prayer ->
            val chip = inflater.inflate(R.layout.item_prayer_chip, chips, false)
            chip.findViewById<TextView>(R.id.chipText).apply {
                text = prayer.name(lang)
                val icon = context.getDrawable(PrayerIcons.of(prayer.id))!!.mutate()
                val size = dp(20)
                icon.setBounds(0, 0, size, size)
                setCompoundDrawablesRelative(icon, null, null, null)
                compoundDrawablePadding = dp(8)
            }
            chip.setOnClickListener { startActivity(PrayerTextActivity.intent(context, prayer.id)) }
            chips.addView(chip)
        }

        // Daily Rosary: today's mysteries first
        view.findViewById<TextView>(R.id.rosaryHeader).text = ui.dailyRosary
        view.findViewById<TextView>(R.id.viewAllRosary).apply {
            text = ui.viewAll
            setOnClickListener { (activity as? MainActivity)?.selectTab(R.id.nav_rosary) }
        }
        val cards = view.findViewById<LinearLayout>(R.id.rosaryCards)
        val todaysSet = MysterySet.forToday()
        (listOf(todaysSet) + MysterySet.values().filter { it != todaysSet }).forEach { set ->
            val card = inflater.inflate(R.layout.item_rosary_card, cards, false)
            card.findViewById<ImageView>(R.id.cardImage).setImageResource(set.cover)
            card.findViewById<TextView>(R.id.cardTitle).text = set.displayName(lang)
            if (set == todaysSet) {
                card.findViewById<View>(R.id.cardTodayBar).visibility = View.VISIBLE
                card.findViewById<TextView>(R.id.cardTag).apply {
                    visibility = View.VISIBLE
                    text = ui.todayTag
                }
            }
            card.contentDescription = set.displayName(lang)
            card.setOnClickListener {
                val perDecade = if (Settings.akhanda(context)) RosarySequence.AKHANDA else RosarySequence.STANDARD
                startActivity(PrayerActivity.intent(context, set, lang, perDecade))
            }
            cards.addView(card)
        }

        view.findViewById<TextView>(R.id.recordHeader).text = ui.prayerRecord
        bindQuickCards(view)
        RosaryResumeCard.bind(view, lang)
        PrayerRecordCard.bind(view, lang)

        view.findViewById<TextView>(R.id.sourceNote).text =
            listOf(ui.readingsSource, ui.readingsInEnglish).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun loadReadings(view: View, date: Date) {
        val headline = view.findViewById<TextView>(R.id.readingsHeadline)
        val citation = view.findViewById<TextView>(R.id.readingsCitation)
        val status = view.findViewById<TextView>(R.id.readingsStatus)
        status.visibility = View.VISIBLE
        status.text = ui.loadingReadings
        ReadingsRepository(requireContext()).load(date) { readings ->
            if (!isAdded || this.view == null) return@load
            showSaint(view, date, readings?.saint)
            val gospel = readings?.gospel
            if (gospel == null) {
                status.text = ui.readingsOffline
                headline.text = ui.dailyReadings
                citation.text = ""
                return@load
            }
            status.visibility = View.GONE
            headline.text = Evangelizo.headline(gospel.text)
            citation.text = gospel.source
            gospelText = gospel.source + ".\n" + gospel.text
        }
    }

    private fun showSaint(view: View, date: Date, evangelizoSaint: String?) {
        SaintOfTheDay.load(requireContext(), date, evangelizoSaint) { saint ->
            if (!isAdded || this.view == null || saint == null) return@load
            view.findViewById<View>(R.id.saintSection).visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.saintHeader).text = ui.saintOfDay
            view.findViewById<TextView>(R.id.saintName).text = saint.name
            view.findViewById<TextView>(R.id.saintPray).text = ui.prayForUs
            val image = view.findViewById<ImageView>(R.id.saintImage)
            if (saint.picture != null) {
                image.setImageBitmap(saint.picture)
                image.scaleType = ImageView.ScaleType.CENTER_CROP
                view.findViewById<TextView>(R.id.saintCredit).text = ui.imageCredit
            } else {
                image.setImageResource(R.drawable.ic_crown)
                image.scaleType = ImageView.ScaleType.CENTER_INSIDE
                view.findViewById<TextView>(R.id.saintCredit).text = ""
            }
            view.findViewById<View>(R.id.saintCard).apply {
                contentDescription = "${ui.saintOfDay}: ${saint.name}"
                setOnClickListener { startActivity(ReadingsActivity.intent(requireContext(), date)) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        view?.let {
            bindQuickCards(it)
            RosaryResumeCard.bind(it, lang)
            PrayerRecordCard.bind(it, lang) // a Rosary may have just been finished
        }
    }

    private fun bindQuickCards(view: View) {
        val context = context ?: return
        val todaysSet = MysterySet.forToday()
        view.findViewById<TextView>(R.id.quickRosaryTitle).text = ui.prayTodaysRosary
        view.findViewById<TextView>(R.id.quickRosarySubtitle).text = todaysSet.displayName(lang)
        view.findViewById<View>(R.id.quickRosaryCard).setOnClickListener {
            val perDecade = if (Settings.akhanda(context)) RosarySequence.AKHANDA else RosarySequence.STANDARD
            startActivity(PrayerActivity.intent(context, todaysSet, lang, perDecade))
        }

        val savedBible = BibleProgress.load(context)
        view.findViewById<TextView>(R.id.quickBibleTitle).text = ui.holyBible
        view.findViewById<TextView>(R.id.quickBibleSubtitle).text = if (savedBible != null) {
            "${ui.continueReading} ${savedBible.book} ${savedBible.chapter}"
        } else {
            ui.bibleSubtitleDefault
        }
        view.findViewById<View>(R.id.quickBibleCard).setOnClickListener {
            if (savedBible != null) {
                startActivity(BibleReaderActivity.intent(context, savedBible.book, savedBible.chapter, savedBible.scrollY))
            } else {
                (activity as? MainActivity)?.selectTab(R.id.nav_bible)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        speaker?.stop()
    }

    override fun onDestroyView() {
        speaker?.shutdown()
        speaker = null
        super.onDestroyView()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
