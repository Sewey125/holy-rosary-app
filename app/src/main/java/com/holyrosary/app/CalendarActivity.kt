package com.holyrosary.app

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/** A month of the liturgical year, in the Syro-Malabar or the Latin calendar. */
class CalendarActivity : AppCompatActivity() {

    private lateinit var lang: Lang
    private lateinit var ui: UiText
    private val month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
    private var selected: Calendar = Calendar.getInstance()
    private var syro = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)
        SeasonTheme.today(this).apply(this, page = findViewById(R.id.calendarRoot))
        lang = Settings.lang(this)
        ui = Ui.of(lang)
        syro = Settings.syroMalabar(this)
        savedInstanceState?.getLong(KEY_SELECTED)?.takeIf { it > 0 }?.let {
            selected.timeInMillis = it
            month.timeInMillis = it
            month.set(Calendar.DAY_OF_MONTH, 1)
        }

        findViewById<TextView>(R.id.calendarTitle).text = ui.calendarTitle
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.riteSyro).text = ui.syroMalabar
        findViewById<Button>(R.id.riteLatin).text = ui.latinRite
        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.riteToggle)
        toggle.check(if (syro) R.id.riteSyro else R.id.riteLatin)
        toggle.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            syro = id == R.id.riteSyro
            Settings.setSyroMalabar(this, syro)
            render()
        }
        findViewById<Button>(R.id.prevMonth).setOnClickListener { month.add(Calendar.MONTH, -1); render() }
        findViewById<Button>(R.id.nextMonth).setOnClickListener { month.add(Calendar.MONTH, 1); render() }
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_SELECTED, selected.timeInMillis)
    }

    private fun render() {
        findViewById<TextView>(R.id.monthTitle).text = SimpleDateFormat("LLLL yyyy", lang.locale).format(month.time)
        renderGrid()
        renderDay()
        renderLegend()
    }

    /** The colour marking a day: its vestments (Latin) or its season (Syro-Malabar). */
    private fun marker(date: Date): Int? =
        if (syro) seasonColor(SyroMalabarCalendar.dayFor(date).season)
        else LiturgicalCalendar.dayFor(this, date)?.colorArgb?.toInt()

    private fun renderGrid() {
        val grid = findViewById<LinearLayout>(R.id.monthGrid)
        grid.removeAllViews()
        val today = Calendar.getInstance()

        val header = row()
        ui.weekdayInitials.forEach { initial ->
            header.addView(TextView(this).apply {
                text = initial
                gravity = Gravity.CENTER
                textSize = 12f
                setTextColor(getColor(R.color.rosary_gold_dark))
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, dp(28), 1f)
            })
        }
        grid.addView(header)

        val day = month.clone() as Calendar
        val leading = day.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val days = day.getActualMaximum(Calendar.DAY_OF_MONTH)
        var line = row()
        repeat(leading) { line.addView(emptyCell()) }
        for (d in 1..days) {
            day.set(Calendar.DAY_OF_MONTH, d)
            line.addView(dayCell(day.clone() as Calendar, sameDay(day, today), sameDay(day, selected)))
            if (line.childCount == 7) { grid.addView(line); line = row() }
        }
        if (line.childCount > 0) {
            while (line.childCount < 7) line.addView(emptyCell())
            grid.addView(line)
        }
    }

    private fun dayCell(date: Calendar, isToday: Boolean, isSelected: Boolean): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            if (isSelected) background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0x22C9A227)
                setStroke(dp(1), getColor(R.color.rosary_gold))
            }
            contentDescription = SimpleDateFormat("d MMMM", lang.locale).format(date.time)
            setOnClickListener { selected = date; render() }
        }
        cell.addView(TextView(this).apply {
            text = date.get(Calendar.DAY_OF_MONTH).toString()
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(getColor(if (isToday) R.color.rosary_gold_dark else R.color.text_primary))
            if (isToday || isSelected) setTypeface(typeface, Typeface.BOLD)
        })
        marker(date.time)?.let { color ->
            cell.addView(View(this).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(3).toFloat()
                    setColor(color)
                    setStroke(1, 0x33000000)
                }
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(5)).apply { topMargin = dp(3) }
            })
        }
        return cell
    }

    private fun renderDay() {
        val date = selected.time
        findViewById<TextView>(R.id.dayDate).text = SimpleDateFormat("EEEE, d MMMM yyyy", lang.locale).format(date)
        val name = findViewById<TextView>(R.id.dayName)
        val detail = findViewById<TextView>(R.id.dayDetail)
        if (syro) {
            val day = SyroMalabarCalendar.dayFor(date)
            val season = ui.seasonWeek(day.season.name(lang), day.week)
            name.text = day.feast(lang) ?: season
            detail.text = listOfNotNull(
                if (day.feast(lang) != null) season else null,
                "${day.season.name(lang)} · ${day.season.syriac}",
                day.fast(lang),
            ).distinct().joinToString("\n")
        } else {
            val day = LiturgicalCalendar.dayFor(this, date)
            name.text = day?.displayName ?: "—"
            detail.text = day?.let {
                listOf(
                    it.latin,
                    listOf(it.rankLabel, it.season).filter { s -> s.isNotBlank() }.joinToString(" · "),
                    "${ui.vestments}: ${ui.colorNames[it.color] ?: it.color.lowercase()}",
                ).filter { s -> s.isNotBlank() }.joinToString("\n")
            }.orEmpty()
        }
        findViewById<View>(R.id.dayColor).background = GradientDrawable().apply {
            cornerRadius = dp(3).toFloat()
            setColor(marker(date) ?: getColor(R.color.bead_empty))
        }
    }

    /** The seasons (Syro-Malabar) or vestment colours (Latin) that appear in this month. */
    private fun renderLegend() {
        val legend = findViewById<LinearLayout>(R.id.legend)
        legend.removeAllViews()
        findViewById<TextView>(R.id.legendTitle).text = if (syro) ui.monthLegend else ui.vestments
        val day = month.clone() as Calendar
        val entries = linkedMapOf<String, Int>()
        for (d in 1..day.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            day.set(Calendar.DAY_OF_MONTH, d)
            if (syro) {
                val season = SyroMalabarCalendar.dayFor(day.time).season
                entries[season.name(lang)] = seasonColor(season)
            } else {
                LiturgicalCalendar.dayFor(this, day.time)?.let {
                    entries[ui.colorNames[it.color] ?: it.color] = it.colorArgb.toInt()
                }
            }
        }
        entries.forEach { (label, color) ->
            legend.addView(TextView(this).apply {
                text = label
                textSize = 14f
                setTextColor(getColor(R.color.text_primary))
                compoundDrawablePadding = dp(10)
                setPadding(0, dp(6), 0, 0)
                val swatch = GradientDrawable().apply {
                    cornerRadius = dp(3).toFloat()
                    setColor(color)
                    setSize(dp(18), dp(8))
                    setStroke(1, 0x33000000)
                }
                setCompoundDrawablesRelativeWithIntrinsicBounds(swatch, null, null, null)
            })
        }
    }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun emptyCell() = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f) }

    private fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val KEY_SELECTED = "selected"

        /** A colour to tell the Syro-Malabar seasons apart on the calendar. */
        fun seasonColor(season: SyroSeason): Int = when (season) {
            SyroSeason.ANNUNCIATION -> 0xFF3B5BA9
            SyroSeason.NATIVITY -> 0xFFD4AF37
            SyroSeason.EPIPHANY -> 0xFFE08A2E
            SyroSeason.GREAT_FAST -> 0xFF5B2C83
            SyroSeason.RESURRECTION -> 0xFFF0C419
            SyroSeason.APOSTLES -> 0xFFA3283A
            SyroSeason.SUMMER -> 0xFF2E7D4F
            SyroSeason.ELIJAH_CROSS_MOSES -> 0xFF8B5A2B
            SyroSeason.DEDICATION -> 0xFF1F6F78
        }.toInt()
    }
}
