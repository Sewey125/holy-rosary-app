package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TodayDataTest {

    private val calendar by lazy {
        LiturgicalCalendar.parse(File("src/main/assets/liturgical_calendar.json").readText())
    }

    @Test
    fun calendarCoversFiveYears() {
        assertEquals(365 * 5 + 1, calendar.size) // 2026-2030, one leap year
        assertTrue("2026-01-01" in calendar && "2030-12-31" in calendar)
    }

    @Test
    fun calendarKnowsTheGreatFeasts() {
        assertEquals("Christmas", calendar.getValue("2026-12-25").name)
        assertEquals("SOLEMNITY", calendar.getValue("2026-12-25").rank)
        assertEquals("Easter Sunday", calendar.getValue("2027-03-28").name)
        assertEquals("ROSE", calendar.getValue("2026-12-13").color) // Gaudete Sunday
        assertEquals("Advent", calendar.getValue("2026-12-14").season)
    }

    @Test
    fun eachFeastGetsASuitablePainting() {
        assertEquals(R.drawable.mystery_nativity, calendar.getValue("2026-12-25").picture)
        assertEquals(R.drawable.mystery_resurrection, calendar.getValue("2027-03-28").picture)
        assertEquals(R.drawable.mystery_annunciation, calendar.getValue("2026-12-14").picture) // Advent
    }

    @Test
    fun feedHtmlBecomesPlainText() {
        val html = "When Jesus had come into the temple,<br />he said, &quot;I shall ask you one question.&quot;<br />" +
            "Where was John&#039;s baptism from?"
        assertEquals(
            "When Jesus had come into the temple,\nhe said, \"I shall ask you one question.\"\nWhere was John's baptism from?",
            Evangelizo.cleanText(html),
        )
        assertEquals("St. John of the Cross", Evangelizo.cleanText("<a href=\"/x\" target=\"_blank\">St. John of the Cross</a>"))
    }

    @Test
    fun gospelSourceIsShortened() {
        assertEquals(
            "Matthew 21:23-27",
            Evangelizo.formatSource("Holy Gospel of Jesus Christ according to Saint Matthew 21,23-27."),
        )
        assertEquals("Book of Isaiah 61:1-2a.10-11", Evangelizo.formatSource("Book of Isaiah 61,1-2a.10-11."))
    }

    @Test
    fun headlineIsTheFirstSentenceOrShortened() {
        assertEquals("Jesus wept.", Evangelizo.headline("Jesus wept. Then the Jews said, See how he loved him!"))
        val long = Evangelizo.headline("When Jesus had come into the temple area, the chief priests and the elders of the people approached him")
        assertTrue(long.endsWith("…") && long.length <= 71)
    }

    @Test
    fun readingsSurviveTheCache() {
        val r = DailyReadings("20261214", "Monday", "St. John", listOf(Reading("GSP", "Matthew 21:23-27", "Text\nmore")))
        assertEquals(r, DailyReadings.fromJson(r.toJson()))
    }

    @Test
    fun prayerBookIsComplete() {
        PrayerBook.ALL.forEach { p ->
            assertTrue(p.id, p.textEn.isNotBlank() && p.nameMl.isNotBlank())
        }
        PrayerBook.DAILY.forEach { PrayerBook.byId(it) }
        assertEquals(PrayerBook.ALL.size, PrayerBook.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun everyDayHasItsLatinTitle() {
        assertTrue(calendar.values.all { it.latin.isNotBlank() })
        assertEquals("Dominica III Adventus", calendar.getValue("2026-12-13").latin)
        assertEquals("Third Sunday of Advent", calendar.getValue("2026-12-13").displayName)
        assertEquals("Feria II hebdomadae III Adventus", calendar.getValue("2026-12-14").latin) // St John of the Cross
        assertEquals("In Nativitate Domini", calendar.getValue("2026-12-25").latin)
        assertEquals("Dominica XV per annum", calendar.getValue("2026-07-12").latin)
        assertEquals("Fifteenth Sunday of Ordinary Time", calendar.getValue("2026-07-12").displayName)
        assertEquals("Feria IV Cinerum", calendar.getValue("2026-02-18").latin)
        assertEquals("Die 18 decembris", calendar.getValue("2026-12-18").latin)
    }
}
