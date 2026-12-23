package com.holyrosary.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Date

/** One completed Rosary. [day] is "yyyy-MM-dd" in local time. */
data class PrayedRosary(val day: String, val set: String, val hailMarys: Int)

/** Totals shown on the Prayer Record card. [week] is the last 7 days, oldest first, true where a Rosary was prayed. */
data class PrayerStats(
    val total: Int,
    val streak: Int,
    val thisMonth: Int,
    val hailMarys: Int,
    val week: List<Boolean>,
    val weekStartDayOfWeek: Int,
)

/** The record of completed Rosaries, kept on the phone in its own file so changing settings never erases it. */
object PrayerLog {
    private const val FILE = "prayer_log"
    private const val KEY = "entries"

    fun record(context: Context, set: MysterySet, hailMarys: Int, now: Date = Date()) {
        val entries = load(context) + PrayedRosary(LiturgicalCalendar.key(now), set.name, hailMarys)
        replaceAllWithoutSync(context, entries)
        CloudSync.pushIfSignedIn(context)
    }

    fun replaceAllWithoutSync(context: Context, entries: List<PrayedRosary>) {
        prefs(context).edit().putString(KEY, toJson(entries)).apply()
    }

    fun load(context: Context): List<PrayedRosary> = fromJson(prefs(context).getString(KEY, null))

    fun stats(context: Context, now: Date = Date()): PrayerStats = stats(load(context), now)

    fun clear(context: Context) = prefs(context).edit().clear().apply()

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun toJson(entries: List<PrayedRosary>): String = JSONArray().apply {
        entries.forEach { put(JSONObject().put("d", it.day).put("s", it.set).put("h", it.hailMarys)) }
    }.toString()

    fun fromJson(json: String?): List<PrayedRosary> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                PrayedRosary(o.getString("d"), o.optString("s"), o.optInt("h"))
            }
        }.getOrDefault(emptyList())
    }

    fun stats(entries: List<PrayedRosary>, now: Date): PrayerStats {
        val days = entries.map { it.day }.toSet()
        val cal = Calendar.getInstance().apply { time = now }
        fun keyOffset(daysBack: Int): String {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -daysBack)
            return LiturgicalCalendar.key(c.time)
        }

        // A streak still counts if today's Rosary is not prayed yet but yesterday's was.
        val start = if (keyOffset(0) in days) 0 else 1
        var streak = 0
        while (keyOffset(start + streak) in days) streak++

        val month = LiturgicalCalendar.key(now).substring(0, 7)
        val weekStart = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
        return PrayerStats(
            total = entries.size,
            streak = streak,
            thisMonth = entries.count { it.day.startsWith(month) },
            hailMarys = entries.sumOf { it.hailMarys },
            week = (6 downTo 0).map { keyOffset(it) in days },
            weekStartDayOfWeek = weekStart.get(Calendar.DAY_OF_WEEK),
        )
    }
}
