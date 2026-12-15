package com.holyrosary.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/** The full Mass readings for one day, with arrows to go to other days. */
class ReadingsActivity : AppCompatActivity() {

    private lateinit var lang: Lang
    private lateinit var ui: UiText
    private val day = Calendar.getInstance()
    private lateinit var repository: ReadingsRepository
    private lateinit var speaker: Speaker
    private var current: DailyReadings? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_readings)
        SeasonTheme.today(this).apply(this)
        lang = Settings.lang(this)
        ui = Ui.of(lang)
        repository = ReadingsRepository(this)
        day.timeInMillis = savedInstanceState?.getLong(EXTRA_DATE) ?: intent.getLongExtra(EXTRA_DATE, System.currentTimeMillis())

        val listen = findViewById<ImageButton>(R.id.listenButton)
        speaker = Speaker(this) { speaking ->
            listen.setImageResource(if (speaking) R.drawable.ic_stop else R.drawable.ic_play)
        }
        listen.setOnClickListener {
            if (speaker.speaking) speaker.stop() else current?.let { speaker.speak(spokenText(it)) }
        }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.prevDay).setOnClickListener { move(-1) }
        findViewById<Button>(R.id.nextDay).setOnClickListener { move(1) }
        findViewById<Button>(R.id.retryButton).apply {
            text = ui.retry
            setOnClickListener { show() }
        }
        findViewById<TextView>(R.id.readingsSource).text =
            listOf(ui.readingsSource, ui.readingsInEnglish).filter { it.isNotBlank() }.joinToString("\n")
        show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_DATE, day.timeInMillis)
    }

    override fun onPause() {
        super.onPause()
        speaker.stop()
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }

    private fun move(days: Int) {
        speaker.stop()
        day.add(Calendar.DAY_OF_YEAR, days)
        show()
    }

    private fun show() {
        val date: Date = day.time
        current = null
        findViewById<TextView>(R.id.dateText).text = SimpleDateFormat("EEE, d MMMM yyyy", lang.locale).format(date)
        val liturgical = LiturgicalCalendar.dayFor(this, date)
        findViewById<ImageView>(R.id.headerImage).setImageResource(liturgical?.picture ?: R.drawable.mystery_proclamation)
        findViewById<TextView>(R.id.dayTitle).text = liturgical?.displayName ?: ui.dailyReadings
        findViewById<TextView>(R.id.dayFeast).text = liturgical?.let {
            listOf(it.latin, it.rankLabel).filter { s -> s.isNotBlank() }.joinToString(" · ")
        }.orEmpty()

        val container = findViewById<LinearLayout>(R.id.readingsContainer)
        val message = findViewById<TextView>(R.id.readingsMessage)
        val retry = findViewById<View>(R.id.retryButton)
        container.removeAllViews()
        message.visibility = View.VISIBLE
        message.text = ui.loadingReadings
        retry.visibility = View.GONE
        val requested = Evangelizo.dateKey(date)

        repository.load(date) { readings ->
            if (isFinishing || Evangelizo.dateKey(day.time) != requested) return@load
            if (readings == null) {
                message.text = ui.readingsOffline
                retry.visibility = View.VISIBLE
                return@load
            }
            current = readings
            message.visibility = if (readings.title.isNotBlank() || readings.saint.isNotBlank()) View.VISIBLE else View.GONE
            message.text = listOf(
                readings.title,
                readings.saint.takeIf { it.isNotBlank() }?.let { "${ui.saintOfDay}: $it" },
            ).filterNotNull().filter { it.isNotBlank() }.joinToString("\n")
            val inflater = LayoutInflater.from(this)
            readings.readings.forEach { r ->
                val item = inflater.inflate(R.layout.item_reading, container, false)
                item.findViewById<TextView>(R.id.readingKind).text = ui.readingKinds[r.kind] ?: r.kind
                item.findViewById<TextView>(R.id.readingSource).text = r.source
                item.findViewById<TextView>(R.id.readingText).text = r.text
                container.addView(item)
            }
            findViewById<ScrollView>(R.id.readingsScroll).scrollTo(0, 0)
        }
    }

    private fun spokenText(r: DailyReadings) = r.readings.joinToString("\n") { reading ->
        (Ui.EN.readingKinds[reading.kind] ?: "") + ". " + reading.source + ".\n" + reading.text
    }

    companion object {
        const val EXTRA_DATE = "date"

        fun intent(context: Context, date: Date): Intent =
            Intent(context, ReadingsActivity::class.java).putExtra(EXTRA_DATE, date.time)
    }
}
