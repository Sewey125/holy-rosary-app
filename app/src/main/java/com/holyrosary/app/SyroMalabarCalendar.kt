package com.holyrosary.app

import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar

/** The nine seasons of the Syro-Malabar liturgical year, in order. */
enum class SyroSeason(val en: String, val ml: String, val syriac: String) {
    ANNUNCIATION("Annunciation", "മംഗളവാർത്താക്കാലം", "Subara"),
    NATIVITY("Nativity", "പിറവിക്കാലം", "Yalda"),
    EPIPHANY("Epiphany", "ദനഹാക്കാലം", "Denha"),
    GREAT_FAST("Great Fast", "നോമ്പുകാലം", "Sawma Rabba"),
    RESURRECTION("Resurrection", "ഉയിർപ്പുകാലം", "Qyamta"),
    APOSTLES("Apostles", "ശ്ലീഹാക്കാലം", "Slihe"),
    SUMMER("Summer", "കൈത്താക്കാലം", "Qaita"),
    ELIJAH_CROSS_MOSES("Elijah–Cross–Moses", "ഏലിയാ-സ്ലീവാ-മൂശാക്കാലം", "Elijah-Sliba-Muse"),
    DEDICATION("Dedication of the Church", "പള്ളിക്കൂദാശാക്കാലം", "Qudas Edta");

    fun name(lang: Lang) = if (lang == Lang.ML) ml else en
}

/** A day in the Syro-Malabar calendar: its season, the week of the season, and any feast or fast. */
data class SyroDay(
    val season: SyroSeason,
    val week: Int,
    val feastEn: String?,
    val feastMl: String?,
    val fastEn: String?,
    val fastMl: String?,
) {
    fun feast(lang: Lang) = if (lang == Lang.ML) feastMl else feastEn
    fun fast(lang: Lang) = if (lang == Lang.ML) fastMl else fastEn
}

/**
 * The Syro-Malabar liturgical calendar, worked out from the rules in the Church's calendar:
 * Annunciation begins on the Sunday between 27 Nov and 3 Dec; Nativity on 25 Dec; Epiphany on the
 * Sunday between 2 and 6 Jan (else 6 Jan); the Great Fast on the 7th Sunday before Easter;
 * Resurrection at Easter; Apostles at Pentecost; Summer 7 weeks later; Elijah–Cross–Moses on the
 * 14th Sunday after Pentecost; Dedication of the Church on the Sunday between 30 Oct and 5 Nov.
 */
object SyroMalabarCalendar {

    fun dayFor(date: Date): SyroDay {
        val day = midnight(date)
        val year = day.get(Calendar.YEAR)
        val (season, start) = seasonOf(day, year)
        val week = (daysBetween(start, day) / 7) + 1
        val feast = feast(day, year)
        val fast = fast(day, year)
        return SyroDay(season, week, feast?.first, feast?.second, fast?.first, fast?.second)
    }

    /** Easter Sunday (Gregorian computus, as kept by the Syro-Malabar Church). */
    fun easter(year: Int): Calendar {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val dayOfMonth = ((h + l - 7 * m + 114) % 31) + 1
        return GregorianCalendar(year, month - 1, dayOfMonth)
    }

    /** First day of each season that touches [year], in order, ending with next year's Annunciation. */
    private fun seasonStarts(year: Int): List<Pair<SyroSeason, Calendar>> {
        val easter = easter(year)
        val pentecost = plus(easter, 49)
        return listOf(
            SyroSeason.ANNUNCIATION to annunciation(year - 1),
            SyroSeason.NATIVITY to GregorianCalendar(year - 1, Calendar.DECEMBER, 25),
            SyroSeason.EPIPHANY to epiphany(year),
            SyroSeason.GREAT_FAST to plus(easter, -49),
            SyroSeason.RESURRECTION to easter,
            SyroSeason.APOSTLES to pentecost,
            SyroSeason.SUMMER to plus(pentecost, 49),
            SyroSeason.ELIJAH_CROSS_MOSES to plus(pentecost, 98),
            SyroSeason.DEDICATION to sundayBetween(year, Calendar.OCTOBER, 30),
            SyroSeason.ANNUNCIATION to annunciation(year),
            SyroSeason.NATIVITY to GregorianCalendar(year, Calendar.DECEMBER, 25),
        )
    }

    private fun seasonOf(day: Calendar, year: Int): Pair<SyroSeason, Calendar> =
        seasonStarts(year).last { !it.second.after(day) }

    /** The Sunday between 27 Nov and 3 Dec. */
    private fun annunciation(year: Int) = sundayBetween(year, Calendar.NOVEMBER, 27)

    /** The Sunday between 2 and 6 Jan, or 6 Jan itself if none of those days is a Sunday. */
    private fun epiphany(year: Int): Calendar {
        for (d in 2..6) {
            val c = GregorianCalendar(year, Calendar.JANUARY, d)
            if (c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) return c
        }
        return GregorianCalendar(year, Calendar.JANUARY, 6)
    }

    /** The Sunday in the seven days starting on [month]/[first] (the date may run into the next month). */
    private fun sundayBetween(year: Int, month: Int, first: Int): Calendar {
        val c = GregorianCalendar(year, month, first)
        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) c.add(Calendar.DAY_OF_YEAR, 1)
        return c
    }

    private fun feast(day: Calendar, year: Int): Pair<String, String>? {
        val m = day.get(Calendar.MONTH)
        val d = day.get(Calendar.DAY_OF_MONTH)
        fixedFeasts[m * 100 + d]?.let { return it }
        val fromEaster = daysBetween(easter(year), day)
        return movableFeasts[fromEaster]
    }

    private fun fast(day: Calendar, year: Int): Pair<String, String>? {
        val m = day.get(Calendar.MONTH)
        val d = day.get(Calendar.DAY_OF_MONTH)
        val fromEaster = daysBetween(easter(year), day)
        return when {
            m == Calendar.DECEMBER && d in 1..24 -> "25 Days' Lent" to "ഇരുപത്തഞ്ചു നോമ്പ്"
            m == Calendar.AUGUST && d in 1..14 -> "15 Days' Lent" to "പതിനഞ്ചു നോമ്പ്"
            m == Calendar.SEPTEMBER && d in 1..7 -> "8 Days' Lent" to "എട്ടുനോമ്പ്"
            fromEaster in -69..-67 -> "Three Days' Lent (Rogation of the Ninevites)" to "മൂന്നു നോമ്പ്"
            fromEaster in -48..-1 -> "Great Lent" to "വലിയ നോമ്പ്"
            else -> null
        }
    }

    private val fixedFeasts: Map<Int, Pair<String, String>> = mapOf(
        Calendar.JANUARY * 100 + 6 to ("Denha (Epiphany)" to "ദനഹാത്തിരുനാൾ"),
        Calendar.JUNE * 100 + 29 to ("Sts. Peter and Paul" to "പത്രോസ്, പൗലോസ് ശ്ലീഹന്മാരുടെ തിരുനാൾ"),
        Calendar.JULY * 100 + 3 to ("Dukrana of St. Thomas" to "മാർ തോമാശ്ലീഹായുടെ ദുക്റാന"),
        Calendar.AUGUST * 100 + 15 to ("Assumption of Our Lady" to "മാതാവിന്റെ സ്വർഗാരോപണം"),
        Calendar.SEPTEMBER * 100 + 8 to ("Nativity of Our Lady" to "മാതാവിന്റെ ജനനത്തിരുനാൾ"),
        Calendar.SEPTEMBER * 100 + 14 to ("Exaltation of the Holy Cross (Sliba)" to "സ്ലീവാ പുകഴ്ചയുടെ തിരുനാൾ"),
        Calendar.DECEMBER * 100 + 25 to ("Nativity of Our Lord (Christmas)" to "പിറവിത്തിരുനാൾ"),
    )

    private val movableFeasts: Map<Int, Pair<String, String>> = mapOf(
        -48 to ("Ash Monday" to "വിഭൂതി തിങ്കൾ"),
        -7 to ("Palm Sunday (Oshana)" to "ഓശാന ഞായർ"),
        -3 to ("Pesaha Thursday" to "പെസഹാ വ്യാഴം"),
        -2 to ("Good Friday" to "ദുഃഖവെള്ളി"),
        0 to ("Easter (Qyamta)" to "ഉയിർപ്പുതിരുനാൾ"),
        39 to ("Ascension of Our Lord" to "സ്വർഗാരോഹണത്തിരുനാൾ"),
        49 to ("Pentecost" to "പന്തക്കുസ്താ"),
    )

    private fun midnight(date: Date): Calendar {
        val c = Calendar.getInstance().apply { time = date }
        return GregorianCalendar(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }

    private fun plus(c: Calendar, days: Int): Calendar =
        (c.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) }

    /** Whole days from [from] to [to], ignoring clock changes. */
    private fun daysBetween(from: Calendar, to: Calendar): Int = dayNumber(to) - dayNumber(from)

    /** Julian day number of a calendar date. */
    private fun dayNumber(c: Calendar): Int {
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
    }
}
