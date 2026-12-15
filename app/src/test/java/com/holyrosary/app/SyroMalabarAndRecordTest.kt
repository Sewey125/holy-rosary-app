package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar

class SyroMalabarAndRecordTest {

    private fun date(y: Int, m: Int, d: Int): Date = GregorianCalendar(y, m - 1, d, 12, 0).time
    private fun syro(y: Int, m: Int, d: Int) = SyroMalabarCalendar.dayFor(date(y, m, d))

    @Test
    fun easterIsComputedCorrectly() {
        mapOf(2025 to "2025-04-20", 2026 to "2026-04-05", 2027 to "2027-03-28", 2030 to "2030-04-21")
            .forEach { (year, expected) ->
                assertEquals(expected, LiturgicalCalendar.key(SyroMalabarCalendar.easter(year).time))
            }
    }

    @Test
    fun seasonsBeginOnTheirDays() {
        // Annunciation: the Sunday between 27 Nov and 3 Dec (29 Nov 2026)
        assertEquals(SyroSeason.DEDICATION, syro(2026, 11, 28).season)
        assertEquals(SyroSeason.ANNUNCIATION, syro(2026, 11, 29).season)
        assertEquals(3, syro(2026, 12, 15).week)
        assertEquals(SyroSeason.NATIVITY, syro(2026, 12, 25).season)
        // Epiphany: 3 Jan 2027 is a Sunday
        assertEquals(SyroSeason.NATIVITY, syro(2027, 1, 2).season)
        assertEquals(SyroSeason.EPIPHANY, syro(2027, 1, 3).season)
        // Great Fast: the 7th Sunday before Easter (15 Feb 2026), Ash Monday the next day
        assertEquals(SyroSeason.EPIPHANY, syro(2026, 2, 14).season)
        assertEquals(SyroSeason.GREAT_FAST, syro(2026, 2, 15).season)
        assertEquals("Ash Monday", syro(2026, 2, 16).feastEn)
        assertEquals(SyroSeason.RESURRECTION, syro(2026, 4, 5).season)
        assertEquals(SyroSeason.APOSTLES, syro(2026, 5, 24).season) // Pentecost
        assertEquals(SyroSeason.SUMMER, syro(2026, 7, 12).season)
        assertEquals(SyroSeason.ELIJAH_CROSS_MOSES, syro(2026, 8, 30).season)
        // Dedication: the Sunday between 30 Oct and 5 Nov (1 Nov 2026)
        assertEquals(SyroSeason.ELIJAH_CROSS_MOSES, syro(2026, 10, 31).season)
        assertEquals(SyroSeason.DEDICATION, syro(2026, 11, 1).season)
    }

    @Test
    fun feastsAndFasts() {
        assertEquals("Dukrana of St. Thomas", syro(2026, 7, 3).feastEn)
        assertEquals("Pesaha Thursday", syro(2026, 4, 2).feastEn)
        assertEquals("25 Days' Lent", syro(2026, 12, 15).fastEn)
        assertEquals("8 Days' Lent", syro(2026, 9, 3).fastEn)
        assertEquals("Three Days' Lent (Rogation of the Ninevites)", syro(2026, 1, 26).fastEn)
        assertEquals("Great Lent", syro(2026, 3, 10).fastEn)
        assertNull(syro(2026, 6, 10).fastEn)
    }

    @Test
    fun everyDayOfFiveYearsHasASeason() {
        val c = GregorianCalendar(2026, Calendar.JANUARY, 1, 12, 0)
        var previous: SyroSeason? = null
        var changes = 0
        repeat(365 * 5) {
            val season = SyroMalabarCalendar.dayFor(c.time).season
            if (season != previous) changes++
            previous = season
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        assertEquals(1 + 9 * 5, changes) // every season once a year, in order
    }

    @Test
    fun prayerRecordCountsStreaksAndWeek() {
        val now = date(2026, 12, 15)
        fun on(d: Int) = PrayedRosary(LiturgicalCalendar.key(date(2026, 12, d)), "JOYFUL", 53)
        val entries = listOf(on(10), on(12), on(13), on(14), on(14))
        val stats = PrayerLog.stats(entries, now)
        assertEquals(5, stats.total)
        assertEquals(3, stats.streak) // 12, 13, 14; today not yet prayed
        assertEquals(5, stats.thisMonth)
        assertEquals(265, stats.hailMarys)
        assertEquals(listOf(false, true, false, true, true, true, false), stats.week) // 9th..15th
        assertEquals(Calendar.WEDNESDAY, stats.weekStartDayOfWeek) // 9 Dec 2026
        assertEquals(4, PrayerLog.stats(entries + on(15), now).streak)
        assertEquals(0, PrayerLog.stats(listOf(on(10)), now).streak)
        assertEquals(entries, PrayerLog.fromJson(PrayerLog.toJson(entries)))
    }

    @Test
    fun everyVestmentColourHasATheme() {
        listOf("WHITE", "GREEN", "PURPLE", "ROSE", "RED", "BLACK").forEach {
            assertEquals(it, SeasonTheme.forColor(it).color)
        }
        assertEquals("WHITE", SeasonTheme.forColor(null).color)
    }

    @Test
    fun saintOfTheDayIsChosenAndCleaned() {
        assertEquals("Saint John of the Cross",
            SaintOfTheDay.choose("Saint John of the Cross, Priest and Doctor", "St. Virginia Centurione Bracelli, Foundress (1587-1651)"))
        assertEquals("Our Lady of Guadalupe", SaintOfTheDay.choose("Our Lady of Guadalupe", "St. Juan Diego"))
        assertEquals("Saint Virginia Centurione Bracelli",
            SaintOfTheDay.choose("Tuesday of the 3rd week of Advent", "St. Virginia Centurione Bracelli, Foundress (1587-1651)\nSt. Mesmin"))
        assertEquals("Saint Mesmin", SaintOfTheDay.choose(null, "St. Mesmin, Abbot († 520)"))
        assertEquals("Saints Cyril and Methodius", SaintOfTheDay.choose(null, "Sts. Cyril and Methodius"))
        assertNull(SaintOfTheDay.choose("Wednesday of the 3rd week of Advent", ""))
    }

    @Test
    fun onlyMatchingFreePicturesAreUsed() {
        assertEquals(true, SaintOfTheDay.titleMatches("Saint John of the Cross", "John of the Cross"))
        assertEquals(true, SaintOfTheDay.titleMatches("Saint Mesmin", "Mesmin"))
        assertEquals(false, SaintOfTheDay.titleMatches("Saint Mesmin", "List of saints"))
        assertEquals(true, SaintOfTheDay.isCommonsImage("https://upload.wikimedia.org/wikipedia/commons/9/9f/Zurbaran.jpg"))
        assertEquals(false, SaintOfTheDay.isCommonsImage("https://upload.wikimedia.org/wikipedia/en/1/1a/Photo.jpg"))
        assertEquals(false, SaintOfTheDay.isCommonsImage("https://example.com/wikipedia/commons/x.jpg"))
    }

    @Test
    fun reminderRingsTodayOrTomorrow() {
        val morning = GregorianCalendar(2026, Calendar.DECEMBER, 15, 9, 30).time
        val night = GregorianCalendar(2026, Calendar.DECEMBER, 15, 21, 0).time
        assertEquals(GregorianCalendar(2026, Calendar.DECEMBER, 15, 19, 0).time, RosaryReminder.nextTrigger(morning, 19, 0))
        assertEquals(GregorianCalendar(2026, Calendar.DECEMBER, 16, 19, 0).time, RosaryReminder.nextTrigger(night, 19, 0))
        assertEquals(GregorianCalendar(2027, Calendar.JANUARY, 1, 6, 15).time,
            RosaryReminder.nextTrigger(GregorianCalendar(2026, Calendar.DECEMBER, 31, 23, 0).time, 6, 15))
    }
}
