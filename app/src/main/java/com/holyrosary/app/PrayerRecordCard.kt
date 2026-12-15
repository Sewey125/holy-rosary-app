package com.holyrosary.app

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.util.Calendar

/** Fills in the Prayer Record card (view_prayer_record.xml). */
object PrayerRecordCard {

    fun bind(root: View, lang: Lang) {
        val context = root.context
        val ui = Ui.of(lang)
        val stats = PrayerLog.stats(context)
        val numbers = NumberFormat.getIntegerInstance(lang.locale)

        root.findViewById<TextView>(R.id.recordTotal).text = numbers.format(stats.total)
        root.findViewById<TextView>(R.id.recordTotalLabel).text = ui.rosariesPrayed
        root.findViewById<TextView>(R.id.recordStreak).text = numbers.format(stats.streak)
        root.findViewById<TextView>(R.id.recordStreakLabel).text = ui.dayStreak
        root.findViewById<TextView>(R.id.recordMonth).text = numbers.format(stats.thisMonth)
        root.findViewById<TextView>(R.id.recordMonthLabel).text = ui.thisMonth
        root.findViewById<TextView>(R.id.recordHailMarys).text = numbers.format(stats.hailMarys)
        root.findViewById<TextView>(R.id.recordHailMarysLabel).text = ui.hailMarysTotal
        root.findViewById<TextView>(R.id.recordHint).apply {
            visibility = if (stats.total == 0) View.VISIBLE else View.GONE
            text = ui.firstRosaryHint
        }

        val week = root.findViewById<LinearLayout>(R.id.recordWeek)
        week.removeAllViews()
        val density = context.resources.displayMetrics.density
        stats.week.forEachIndexed { i, prayed ->
            val dayOfWeek = (stats.weekStartDayOfWeek - 1 + i) % 7 // 0 = Sunday
            val isToday = i == stats.week.lastIndex
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val size = ((if (isToday) 26 else 20) * density).toInt()
            column.addView(View(context).apply {
                setBackgroundResource(if (prayed) R.drawable.bg_bead_prayed else R.drawable.bg_bead_unprayed)
                layoutParams = LinearLayout.LayoutParams(size, size)
            })
            column.addView(TextView(context).apply {
                text = ui.weekdayInitials[dayOfWeek]
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(context.getColor(if (isToday) R.color.rosary_gold_dark else R.color.text_secondary))
                if (isToday) setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = (4 * density).toInt() }
            })
            week.addView(column)
        }
        root.findViewById<View>(R.id.prayerRecordCard).contentDescription =
            "${ui.prayerRecord}: ${stats.total} ${ui.rosariesPrayed}, ${stats.streak} ${ui.dayStreak}"
    }
}
